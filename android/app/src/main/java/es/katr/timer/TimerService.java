package es.katr.timer;

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/*
 * Keeps the app running while a timer is under way, so the page can move
 * to the next phase and play its sounds while you use other apps.
 */
public class TimerService extends Service {

    static Notification pending;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notification = pending;

        if (notification == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(TimerNotifier.ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(TimerNotifier.ID, notification);
        }

        return START_NOT_STICKY;
    }

    // Swiping the app away ends the countdown notification. The timer
    // itself is saved by the page and picks up when the app opens again.
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        TimerNotifier.stop(this);
        stopSelf();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
