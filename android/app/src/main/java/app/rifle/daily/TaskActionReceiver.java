package app.rifle.daily;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/* 通知上的「完成」、小组件上的勾选和「清空」都走这里 */
public class TaskActionReceiver extends BroadcastReceiver {

    static final String ACTION_COMPLETE = "app.rifle.daily.COMPLETE";
    static final String ACTION_TOGGLE = "app.rifle.daily.TOGGLE";
    static final String ACTION_CLEAR_WIDGET = "app.rifle.daily.CLEAR_WIDGET";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();

        /* 只清桌面快照，不动 App 里的任务数据，避免误删 */
        if (ACTION_CLEAR_WIDGET.equals(action)) {
            try {
                JSONObject root = new JSONObject();
                root.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date()));
                root.put("items", new JSONArray());
                SharedPreferences sp = ctx.getSharedPreferences(Reminders.PREFS, Context.MODE_PRIVATE);
                sp.edit().putString(Reminders.KEY_WIDGET, root.toString()).apply();
            } catch (Exception ignored) {
            }
            TodayWidget.refresh(ctx);
            return;
        }

        if (!ACTION_COMPLETE.equals(action) && !ACTION_TOGGLE.equals(action)) return;
        String taskId = intent.getStringExtra("taskId");
        if (taskId == null || taskId.trim().isEmpty()) return;
        boolean done = intent.getBooleanExtra("done", true);

        Reminders.completeTask(ctx, taskId, done);
        int notifyId = intent.getIntExtra("notifyId", -1);
        if (notifyId > 0) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(notifyId);
        }
        TodayWidget.refresh(ctx);
    }
}
