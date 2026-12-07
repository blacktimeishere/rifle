package app.rifle.daily;

import android.app.Activity;
import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/* 外壳：一个全屏 WebView 装着那份 index.html，再把提醒交给系统闹钟 */
public class MainActivity extends Activity {

    private WebView web;
    private ValueCallback<Uri[]> fileCb;
    private String pendingTaskId = null;
    /* 底部安全区（CSS px）。WebView 不认 env(safe-area-inset-bottom)，
       所以由原生量出来传给页面，底部导航才不会被手势条压住 */
    private int safeBottomDp = 0;
    private static final int REQ_FILE = 1001;
    private static final int REQ_NOTIFY = 1002;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        /* 统一贴边行为：新系统本来就强制贴边，旧系统却会把内容排到系统栏之间，
           两套布局让底部距离忽近忽远。关掉 fitsSystemWindows，交给下面的 insets 接管 */
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        Reminders.ensureChannel(this);
        pendingTaskId = getIntent().getStringExtra("taskId");

        /* 只有调试构建才允许远程调试，正式包保持关闭 */
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setSupportZoom(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        web.setBackgroundColor(Color.WHITE);
        web.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        /* 输入框的长按选择/粘贴菜单依赖这个开关，别让它被容器吃掉 */
        web.setLongClickable(true);
        web.setHapticFeedbackEnabled(true);
        web.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(
                        "window.RifleNative && window.RifleNative.consume && window.RifleNative.consume()", null);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                } catch (Exception e) {
                    fileCb = null;
                    return false;
                }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "AndroidRifle");

        /* 新版系统强制贴边，这里把状态栏和导航栏的高度补成内边距，别让内容被盖住 */
        web.setOnApplyWindowInsetsListener((v, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                /* 只补系统栏。键盘的高度不能再加一遍——activity 是 adjustResize，
                   窗口已经随键盘缩小了，这里再补一次会把整页顶上去、底栏悬空 */
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            /* 顶部由原生补；底部交给页面，用 --safe-bottom 精确控制间距，
               否则 WebView 里 env() 恒为 0，dock 会直接贴到手势条下面 */
            v.setPadding(0, top, 0, 0);
            float d = getResources().getDisplayMetrics().density;
            int bottomDp = Math.round(bottom / d);
            if (bottomDp != safeBottomDp) {
                safeBottomDp = bottomDp;
                if (web != null) {
                    web.evaluateJavascript(
                            "document.documentElement.style.setProperty('--safe-bottom','"
                                    + bottomDp + "px')", null);
                }
            }
            return insets;
        });

        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");

        askNotifyPermission();
        openExactAlarmSettingsIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        /* WebView 的 visibilitychange 在部分机型不可靠，回前台时直接叫页面取队列 */
        if (web != null) {
            web.evaluateJavascript(
                    "window.RifleNative && window.RifleNative.consume && window.RifleNative.consume()", null);
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        if (req == REQ_FILE) {
            if (fileCb != null) {
                fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
                fileCb = null;
            }
            return;
        }
        super.onActivityResult(req, result, data);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent == null) return;
        pendingTaskId = intent.getStringExtra("taskId");
        if (web != null) {
            web.evaluateJavascript(
                    "window.RifleNative && window.RifleNative.consume && window.RifleNative.consume()", null);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] granted) {
        super.onRequestPermissionsResult(req, perms, granted);
        if (req == REQ_NOTIFY && granted.length > 0 && granted[0] != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "系统里还没允许通知，提醒弹不出来", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        super.onBackPressed();
    }

    private void askNotifyPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(this)) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIFY);
        }
    }

    private void openExactAlarmSettingsIfNeeded() {
        if (Build.VERSION.SDK_INT < 31) return;
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am == null || am.canScheduleExactAlarms()) return;
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            i.setData(Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception ignored) {
        }
    }

    /* 页面调用的桥：只做提醒相关的事，别的什么也不给 */
    class Bridge {

        /* 页面启动时兜底读一次：inset 可能在脚本执行之后才分发 */
        @JavascriptInterface
        public int safeBottom() {
            return safeBottomDp;
        }

        @JavascriptInterface
        public String appVersion() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void setReminders(String json) {
            try {
                JSONObject root = new JSONObject(json);
                boolean on = root.optBoolean("on", false);
                String from = root.optString("from", "她");
                String kickoff = root.optString("kickoff", "");
                SharedPreferences sp = getSharedPreferences(Reminders.PREFS, MODE_PRIVATE);
                sp.edit().putBoolean("on", on)
                        .putString(Reminders.KEY_FROM, from)
                        .putString(Reminders.KEY_KICKOFF, kickoff).apply();

                Reminders.cancelAll(MainActivity.this, Reminders.saved(MainActivity.this));
                if (!on) {
                    Reminders.save(MainActivity.this, new JSONArray());
                    return;
                }
                JSONArray items = root.optJSONArray("items");
                JSONArray keep = items == null ? new JSONArray() : items;
                Reminders.save(MainActivity.this, keep);
                Reminders.schedule(MainActivity.this, keep, from, kickoff);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public String notificationsEnabled() {
            return Reminders.canNotify(MainActivity.this) ? "1" : "0";
        }

        @JavascriptInterface
        public void requestNotifyPermission() {
            runOnUiThread(MainActivity.this::askNotifyPermission);
        }

        @JavascriptInterface
        public String exactAlarmReady() {
            if (Build.VERSION.SDK_INT < 31) return "1";
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            return (am != null && am.canScheduleExactAlarms()) ? "1" : "0";
        }

        @JavascriptInterface
        public void testReminder() {
            SharedPreferences sp = getSharedPreferences(Reminders.PREFS, MODE_PRIVATE);
            String from = sp.getString(Reminders.KEY_FROM, "她");
            String kickoff = sp.getString(Reminders.KEY_KICKOFF, "");
            if (kickoff == null || kickoff.trim().isEmpty()) kickoff = "我看着呢，到点会叫你。";
            Reminders.post(MainActivity.this, from, kickoff, new java.util.Random().nextInt(8000) + 1000);
        }

        @JavascriptInterface
        public String consumeTaskActions() {
            return Reminders.takeActions(MainActivity.this).toString();
        }

        @JavascriptInterface
        public String consumeOpenTask() {
            String id = pendingTaskId;
            pendingTaskId = null;
            return id == null ? "" : id;
        }

        @JavascriptInterface
        public void syncWidget(String json) {
            try {
                JSONObject root = new JSONObject(json);
                getSharedPreferences(Reminders.PREFS, MODE_PRIVATE)
                        .edit().putString(Reminders.KEY_WIDGET, root.toString()).apply();
                TodayWidget.refresh(MainActivity.this);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public String platform() {
            return "android";
        }
    }
}
