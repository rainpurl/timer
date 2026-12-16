package es.katr.timer;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;

import org.json.JSONObject;

import java.lang.reflect.Method;

/*
 * The ongoing timer notification. The time left is its title, redrawn
 * each second while the screen is on. On Android 16 and later it also
 * asks to be promoted to a Live Update, which puts it at the top of the
 * shade and shows the time as a chip in the status bar (on Samsung, in
 * the Now Bar).
 */
final class TimerNotifier {

    static final int ID = 1;
    static final String CHANNEL = "timer";

    private static boolean serviceOn = false;

    private TimerNotifier() {
    }

    // The last state the page reported, and a loop that redraws the
    // notification each second so the time left reads like a clock.
    private static JSONObject last;
    private static final android.os.Handler loop =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private static Context appContext;

    private static final Runnable redraw = new Runnable() {
        @Override
        public void run() {
            if (last == null || appContext == null) return;

            android.os.PowerManager power = appContext.getSystemService(android.os.PowerManager.class);

            // Nobody sees the notification with the screen off, so only
            // redraw while it is on.
            if (power == null || power.isInteractive()) {
                appContext.getSystemService(NotificationManager.class)
                        .notify(ID, build(appContext, last));
            }

            if (last.optBoolean("run")) {
                long now = System.currentTimeMillis();
                loop.postDelayed(this, 1000 - (now % 1000) + 20);
            }
        }
    };

    static void show(Context context, JSONObject state) {
        appContext = context.getApplicationContext();
        last = state;

        Notification notification = build(context, state);
        NotificationManager manager = context.getSystemService(NotificationManager.class);

        if (!manager.areNotificationsEnabled()) askForNotifications(context);

        if (!serviceOn) {
            TimerService.pending = notification;
            serviceOn = true;

            try {
                context.startForegroundService(new Intent(context, TimerService.class));
            } catch (Exception e) {
                // Starting the service can be refused while the app is in
                // the background. The notification still shows.
                manager.notify(ID, notification);
            }
        } else {
            manager.notify(ID, notification);
        }

        loop.removeCallbacks(redraw);
        if (state.optBoolean("run")) loop.postDelayed(redraw, 1000);

        long end = state.optLong("end", 0);

        if (state.optBoolean("run") && end > 0) schedule(context, end);
        else cancelAlarm(context);
    }

    static void stop(Context context) {
        last = null;
        loop.removeCallbacks(redraw);
        cancelAlarm(context);
        context.getSystemService(NotificationManager.class).cancel(ID);

        if (serviceOn) {
            serviceOn = false;
            context.stopService(new Intent(context, TimerService.class));
        }
    }

    private static Notification build(Context context, JSONObject state) {
        channel(context);

        boolean run = state.optBoolean("run");
        String name = state.optString("name", "Timer");
        String detail = state.optString("detail", "");
        long end = state.optLong("end", 0);
        long left = run && end > 0
                ? Math.max(0, end - System.currentTimeMillis())
                : state.optLong("left", 0);
        long total = state.optLong("total", 0);

        String time = clock(left);
        String text = (run ? "" : "Paused · ") + name + (detail.isEmpty() ? "" : " · " + detail);

        Intent open = new Intent(context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);

        Notification.Builder builder = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_timer)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(false)
                .setContentTitle(time)
                .setContentText(text)
                .setContentIntent(PendingIntent.getActivity(context, 0, open,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .addAction(action(context, ActionReceiver.TOGGLE, run ? "Pause" : "Resume"))
                .addAction(action(context, ActionReceiver.SKIP, "Skip"));

        if (total > 0) {
            int max = (int) Math.min(Integer.MAX_VALUE, total / 1000);
            int done = (int) Math.max(0, Math.min(max, (total - left) / 1000));
            builder.setProgress(max, done, false);
        }

        promote(builder, time);

        return builder.build();
    }

    // Live Updates arrived in Android 16. These calls go through reflection
    // so the app still builds and runs where they do not exist.
    private static void promote(Notification.Builder builder, String chipText) {
        if (Build.VERSION.SDK_INT < 36) return;

        Bundle extras = new Bundle();
        extras.putBoolean("android.requestPromotedOngoing", true);

        // Samsung One UI 8.5 and later only shows another app's Live
        // Update as a status bar chip when this extra is set. It has no
        // effect anywhere else.
        extras.putBoolean("android.ongoingActivityNoti.automation", true);
        builder.addExtras(extras);

        try {
            Method method = Notification.Builder.class.getMethod("setRequestPromotedOngoing", boolean.class);
            method.invoke(builder, true);
        } catch (Exception ignored) {
        }

        if (chipText != null) {
            try {
                Method method = Notification.Builder.class.getMethod("setShortCriticalText", String.class);
                method.invoke(builder, chipText);
            } catch (Exception ignored) {
            }
        }
    }

    // Notifications are off for the app, so nothing can show. Opens
    // the app's notification settings, once per app launch.
    private static boolean askedForNotifications = false;

    private static void askForNotifications(Context context) {
        if (askedForNotifications) return;
        askedForNotifications = true;

        try {
            context.startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.getPackageName())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {
        }
    }

    // On Android 16 and later, opens the setting that allows Live Updates
    // once, if they are off for this app.
    static void askForChip(Context context) {
        if (Build.VERSION.SDK_INT < 36) return;

        SharedPreferences prefs = context.getSharedPreferences("timer", Context.MODE_PRIVATE);
        if (prefs.getBoolean("askedForChip", false)) return;

        try {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            Method can = NotificationManager.class.getMethod("canPostPromotedNotifications");
            if (Boolean.TRUE.equals(can.invoke(manager))) return;

            String action = (String) android.provider.Settings.class
                    .getField("ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS").get(null);

            prefs.edit().putBoolean("askedForChip", true).apply();

            context.startActivity(new Intent(action)
                    .putExtra("android.provider.extra.APP_PACKAGE", context.getPackageName())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {
        }
    }

    private static Notification.Action action(Context context, String what, String label) {
        Intent intent = new Intent(context, ActionReceiver.class).setAction(what);
        PendingIntent pending = PendingIntent.getBroadcast(context, what.hashCode(), intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Action.Builder(null, label, pending).build();
    }

    private static void channel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager.getNotificationChannel(CHANNEL) != null) return;

        NotificationChannel channel = new NotificationChannel(
                CHANNEL, "Timer countdown", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Shows the time left while a timer runs");
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
    }

    // Wakes the page when the phase ends, even if the phone is asleep,
    // so the next phase starts and its sound plays on time.
    private static void schedule(Context context, long end) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent pending = deadline(context);

        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pending);
        } catch (SecurityException e) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pending);
        }
    }

    private static void cancelAlarm(Context context) {
        context.getSystemService(AlarmManager.class).cancel(deadline(context));
    }

    private static PendingIntent deadline(Context context) {
        Intent intent = new Intent(context, ActionReceiver.class).setAction(ActionReceiver.DEADLINE);
        return PendingIntent.getBroadcast(context, 99, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static String clock(long ms) {
        long seconds = (ms + 999) / 1000;
        return (seconds / 60) + ":" + String.format(java.util.Locale.US, "%02d", seconds % 60);
    }
}
