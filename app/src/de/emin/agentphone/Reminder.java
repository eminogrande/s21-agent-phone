package de.emin.agentphone;

import android.app.*;
import android.content.*;
import android.os.SystemClock;

/** Android wakes only this private receiver, never the model. No exact alarm access. */
public final class Reminder extends BroadcastReceiver {
    private static final String CHANNEL = "reminders";

    static int schedule(Context app, long seconds, int count, String text) {
        NotificationManager nm = app.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Reminders",
                NotificationManager.IMPORTANCE_DEFAULT);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        nm.createNotificationChannel(channel);
        if (!nm.areNotificationsEnabled() ||
                nm.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE)
            return 0;
        SharedPreferences prefs = app.getSharedPreferences("reminders", Context.MODE_PRIVATE);
        int id = prefs.getInt("next", 1);
        prefs.edit().putInt("next", id == Integer.MAX_VALUE ? 1 : id + 1).apply();
        Intent job = new Intent(app, Reminder.class).putExtra("id", id)
                .putExtra("interval", seconds * 1000).putExtra("count", count).putExtra("text", text);
        arm(app, job);
        return id;
    }

    private static void arm(Context app, Intent job) {
        PendingIntent delivery = PendingIntent.getBroadcast(app, job.getIntExtra("id", 0), job,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        app.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + job.getLongExtra("interval", 0), delivery);
    }

    static boolean cancel(Context app, int id) {
        PendingIntent job = PendingIntent.getBroadcast(app, id, new Intent(app, Reminder.class),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (job == null) return false;
        app.getSystemService(AlarmManager.class).cancel(job);
        job.cancel();
        app.getSystemService(NotificationManager.class).cancel(id);
        return true;
    }

    @Override public void onReceive(Context context, Intent job) {
        int id = job.getIntExtra("id", 0), remaining = job.getIntExtra("count", 0);
        String text = job.getStringExtra("text");
        if (id <= 0 || remaining < 1 || remaining > 30 || text == null) return;
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm.areNotificationsEnabled()) {
            Notification message = new Notification.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("Reminder #" + id)
                    .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
                    .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).build();
            nm.notify(id, message);
            if (remaining > 1) {
                arm(context, job.putExtra("count", remaining - 1));
                return;
            }
        }
        PendingIntent sent = PendingIntent.getBroadcast(context, id, new Intent(context, Reminder.class),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (sent != null) sent.cancel();
    }
}
