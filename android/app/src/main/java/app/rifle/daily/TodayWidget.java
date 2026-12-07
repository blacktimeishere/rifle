package app.rifle.daily;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/* 桌面小组件：只读页面推过来的今日清单，点一行回 App，点右边圆圈直接勾完成 */
public class TodayWidget extends AppWidgetProvider {

    private static final int ROWS = 4;

    static void refresh(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        if (mgr == null) return;
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, TodayWidget.class));
        if (ids == null || ids.length == 0) return;
        new TodayWidget().onUpdate(ctx, mgr, ids);
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] appWidgetIds) {
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.today_widget);
        JSONArray items = new JSONArray();
        String date = "";
        SharedPreferences sp = ctx.getSharedPreferences(Reminders.PREFS, Context.MODE_PRIVATE);
        try {
            JSONObject root = new JSONObject(sp.getString(Reminders.KEY_WIDGET, "{}"));
            date = root.optString("date", "");
            JSONArray arr = root.optJSONArray("items");
            if (arr != null) items = arr;
        } catch (Exception ignored) {
        }

        /* 快照是昨天（或更早）推来的，就当今天还没安排，别把旧任务挂在桌面上 */
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date());
        if (date.length() >= 10 && !today.equals(date)) {
            date = today;
            items = new JSONArray();
        }

        String label;
        if (date.length() >= 10) {
            label = date.substring(5, 7) + "月" + date.substring(8, 10) + "日 · 今天";
        } else {
            label = new SimpleDateFormat("MM月dd日", Locale.CHINA).format(new Date()) + " · 今天";
        }
        rv.setTextViewText(R.id.wHead, label);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent openAll = new Intent(ctx, MainActivity.class);
        openAll.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        rv.setOnClickPendingIntent(R.id.wHead, PendingIntent.getActivity(ctx, 500, openAll, flags));

        Intent clear = new Intent(ctx, TaskActionReceiver.class)
                .setAction(TaskActionReceiver.ACTION_CLEAR_WIDGET);
        rv.setOnClickPendingIntent(R.id.wClear, PendingIntent.getBroadcast(ctx, 600, clear, flags));

        int[] rowIds = {R.id.wRow0, R.id.wRow1, R.id.wRow2, R.id.wRow3};
        int[] timeIds = {R.id.wTime0, R.id.wTime1, R.id.wTime2, R.id.wTime3};
        int[] titleIds = {R.id.wTitle0, R.id.wTitle1, R.id.wTitle2, R.id.wTitle3};
        int[] checkIds = {R.id.wCheck0, R.id.wCheck1, R.id.wCheck2, R.id.wCheck3};

        for (int i = 0; i < ROWS; i++) {
            if (i >= items.length()) {
                rv.setViewVisibility(rowIds[i], View.GONE);
                continue;
            }
            JSONObject it = items.optJSONObject(i);
            if (it == null) {
                rv.setViewVisibility(rowIds[i], View.GONE);
                continue;
            }
            String taskId = it.optString("id", "");
            boolean done = it.optBoolean("done", false);
            rv.setViewVisibility(rowIds[i], View.VISIBLE);
            rv.setTextViewText(timeIds[i], it.optString("at", ""));
            rv.setTextViewText(titleIds[i], it.optString("title", ""));
            rv.setTextViewText(checkIds[i], done ? "✓" : "○");

            Intent open = new Intent(ctx, MainActivity.class);
            open.putExtra("taskId", taskId);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            rv.setOnClickPendingIntent(rowIds[i], PendingIntent.getActivity(ctx, 300 + i, open, flags));

            Intent toggle = new Intent(ctx, TaskActionReceiver.class)
                    .setAction(TaskActionReceiver.ACTION_TOGGLE)
                    .putExtra("taskId", taskId)
                    .putExtra("done", !done);
            rv.setOnClickPendingIntent(checkIds[i], PendingIntent.getBroadcast(ctx, 400 + i, toggle, flags));
        }
        rv.setViewVisibility(R.id.wEmpty, items.length() == 0 ? View.VISIBLE : View.GONE);
        for (int id : appWidgetIds) mgr.updateAppWidget(id, rv);
    }
}
