package es.katr.timer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

/* Buttons on the notification, and the alarm at the end of a phase. */
public class ActionReceiver extends BroadcastReceiver {

    static final String TOGGLE = "es.katr.timer.TOGGLE";
    static final String SKIP = "es.katr.timer.SKIP";
    static final String DEADLINE = "es.katr.timer.DEADLINE";

    @Override
    public void onReceive(Context context, Intent intent) {
        MainActivity activity = MainActivity.current;

        if (activity == null) {
            TimerNotifier.stop(context);
            return;
        }

        String action = intent.getAction();

        if (TOGGLE.equals(action)) {
            activity.run("toggle");
        } else if (SKIP.equals(action)) {
            activity.run("skip");
        } else if (DEADLINE.equals(action)) {
            // Stay awake long enough for the page to move on and play its cue.
            PowerManager power = context.getSystemService(PowerManager.class);
            PowerManager.WakeLock lock = power.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, "timer:deadline");
            lock.acquire(5000);
            activity.run("tick");
        }
    }
}
