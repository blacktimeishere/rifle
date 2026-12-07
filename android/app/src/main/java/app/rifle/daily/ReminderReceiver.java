package app.rifle.daily;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null) return;
        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        String taskId = intent.getStringExtra("taskId");
        int id = intent.getIntExtra("id", 1001);
        Reminders.post(ctx, title == null ? "Rifle" : title, body == null ? "" : body, id,
                taskId == null ? "" : taskId);
    }
}
