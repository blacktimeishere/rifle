package app.rifle.daily;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/* 提醒的全部实现：闹钟排期、通知渠道、去重用的 requestCode */
final class Reminders {

    static final String CHANNEL = "rifle-reminder";
    static final String PREFS = "rifle";
    static final String KEY = "reminders";
    static final String KEY_FROM = "from";
    static final String KEY_KICKOFF = "kickoff";
    static final String KEY_TASK_ACTIONS = "task_actions";
    static final String KEY_WIDGET = "widget_snapshot";
    private static final long LEAD = 5 * 60 * 1000L;

    private Reminders() {}

    static void ensureChannel(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "日程提醒", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("到点提醒日程与训练");
        ch.enableVibration(true);
        ch.setShowBadge(true);
        nm.createNotificationChannel(ch);
    }

    static boolean canNotify(Context ctx) {
        if (Build.VERSION.SDK_INT >= 33) {
            return ctx.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    static void post(Context ctx, String title, String body, int id) {
        post(ctx, title, body, id, "");
    }

    /* taskId 非空时在通知上挂「完成」按钮，不用切回 App 也能勾掉一件事 */
    static void post(Context ctx, String title, String body, int id, String taskId) {
        if (!canNotify(ctx)) return;
        ensureChannel(ctx);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(ctx, id, open, flags);

        Notification.Builder b = new Notification.Builder(ctx, CHANNEL)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setSmallIcon(R.drawable.ic_stat_ring)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setShowWhen(true);

        if (taskId != null && !taskId.trim().isEmpty()
                && !taskId.startsWith("fit-") && !taskId.startsWith("nightly-")) {
            Intent done = new Intent(ctx, TaskActionReceiver.class)
                    .setAction(TaskActionReceiver.ACTION_COMPLETE)
                    .putExtra("taskId", taskId)
                    .putExtra("done", true)
                    .putExtra("notifyId", id);
            PendingIntent piDone = PendingIntent.getBroadcast(ctx, id + 700000, done, flags);
            b.addAction(new Notification.Action.Builder(
                    android.R.drawable.ic_menu_save, "完成", piDone).build());
        }
        nm.notify(id, b.build());
    }

    /* items: [{id, title, at:"HH:MM", lead, due}]，文案优先用页面里按角色写好的 */
    static void schedule(Context ctx, JSONArray items, String from, String kickoff) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null || items == null) return;
        String who = (from == null || from.trim().isEmpty()) ? "她" : from.trim();
        long now = System.currentTimeMillis();
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            String id = it.optString("id", "");
            String title = it.optString("title", "一件事");
            String at = it.optString("at", "");
            String lead = it.optString("lead", "");
            String due = it.optString("due", "");
            if (lead.trim().isEmpty()) lead = "「" + title + "」马上开始";
            if (due.trim().isEmpty()) due = "「" + title + "」该做了";
            if (id.isEmpty() || at.length() != 5 || at.charAt(2) != ':') continue;
            int h;
            int m;
            try {
                h = Integer.parseInt(at.substring(0, 2));
                m = Integer.parseInt(at.substring(3, 5));
            } catch (NumberFormatException e) {
                continue;
            }
            if (h > 23 || m > 59) continue;

            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, h);
            c.set(Calendar.MINUTE, m);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            long when = c.getTimeInMillis();
            int base = Math.abs(id.hashCode() % 90000);

            if (when - LEAD > now) {
                fire(am, when - LEAD, base * 2 + 1, ctx, who, lead, id);
            }
            if (when > now) {
                fire(am, when, base * 2 + 2, ctx, who, due, id);
            }
        }
    }

    static void cancelAll(Context ctx, JSONArray items) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null || items == null) return;
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            String id = it.optString("id", "");
            if (id.isEmpty()) continue;
            int base = Math.abs(id.hashCode() % 90000);
            for (int k = 1; k <= 2; k++) {
                Intent i2 = new Intent(ctx, ReminderReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(ctx, base * 2 + k, i2, flags);
                am.cancel(pi);
                pi.cancel();
            }
        }
    }

    private static void fire(AlarmManager am, long when, int code, Context ctx, String head, String body, String taskId) {
        Intent i = new Intent(ctx, ReminderReceiver.class)
                .putExtra("title", head)
                .putExtra("body", body)
                .putExtra("id", code)
                .putExtra("taskId", taskId);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(ctx, code, i, flags);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }

    static JSONArray saved(Context ctx) {
        try {
            return new JSONArray(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static void save(Context ctx, JSONArray items) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, items == null ? "[]" : items.toString()).apply();
    }

    /* 通知或桌面小组件里勾完：取消这件事剩下的闹钟，并从待提醒清单里移除 */
    static void completeTask(Context ctx, String taskId, boolean done) {
        if (taskId == null || taskId.trim().isEmpty()) return;
        cancelTaskAlarms(ctx, taskId);
        JSONArray items = saved(ctx);
        JSONArray keep = new JSONArray();
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null || !taskId.equals(it.optString("id", ""))) keep.put(it);
        }
        save(ctx, keep);
        queueAction(ctx, taskId, done);
    }

    private static void cancelTaskAlarms(Context ctx, String taskId) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        int base = Math.abs(taskId.hashCode() % 90000);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        for (int k = 1; k <= 2; k++) {
            Intent i = new Intent(ctx, ReminderReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, base * 2 + k, i, flags);
            am.cancel(pi);
            pi.cancel();
        }
    }

    private static void queueAction(Context ctx, String taskId, boolean done) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        JSONArray q;
        try { q = new JSONArray(sp.getString(KEY_TASK_ACTIONS, "[]")); }
        catch (Exception e) { q = new JSONArray(); }
        try {
            JSONObject row = new JSONObject();
            row.put("id", taskId);
            row.put("done", done);
            row.put("ts", System.currentTimeMillis());
            q.put(row);
        } catch (Exception e) { return; }
        sp.edit().putString(KEY_TASK_ACTIONS, q.toString()).apply();
    }

    /* 页面下次打开或回到前台时一次性取走，避免重复应用 */
    static JSONArray takeActions(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        JSONArray q;
        try { q = new JSONArray(sp.getString(KEY_TASK_ACTIONS, "[]")); }
        catch (Exception e) { q = new JSONArray(); }
        sp.edit().putString(KEY_TASK_ACTIONS, "[]").apply();
        return q;
    }
}
