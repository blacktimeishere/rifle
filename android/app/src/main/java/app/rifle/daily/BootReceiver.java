package app.rifle.daily;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/* 重启或升级后，系统会清掉闹钟，这里按上次存下的清单重排一遍 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;

        SharedPreferences sp = ctx.getSharedPreferences(Reminders.PREFS, Context.MODE_PRIVATE);
        boolean on = sp.getBoolean("on", false);
        if (!on) return;
        Reminders.ensureChannel(ctx);
        Reminders.schedule(ctx, Reminders.saved(ctx),
                sp.getString(Reminders.KEY_FROM, "她"),
                sp.getString(Reminders.KEY_KICKOFF, ""));
    }
}
