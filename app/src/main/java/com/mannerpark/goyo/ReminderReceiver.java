package com.mannerpark.goyo;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;

/** 정해 둔 잠자리 시각에 "고요가 기다리고 있습니다" 알림을 띄운다. */
public class ReminderReceiver extends BroadcastReceiver {
    static final String PREF = "goyo";
    private static final String CH = "goyo_remind";
    private static final String ACTION = "com.mannerpark.goyo.REMIND";

    @Override
    public void onReceive(Context c, Intent i) {
        SharedPreferences p = c.getSharedPreferences(PREF, 0);
        int hour = p.getInt("hour", -1);
        if (hour < 0) return;
        if (ACTION.equals(i.getAction()) && !SoundService.running) {
            show(c, p.getInt("left", 0), p.getString("note", ""));
        }
        schedule(c, hour); // 다음 날 것을 다시 건다 (폰을 껐다 켠 뒤에도)
    }

    static void schedule(Context c, int hour) {
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, hour);
        t.set(Calendar.MINUTE, 0);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis() + 60000L) {
            t.add(Calendar.DAY_OF_YEAR, 1);
        }
        c.getSystemService(AlarmManager.class)
                .setWindow(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), 10 * 60 * 1000L, pending(c));
    }

    static void cancel(Context c) {
        c.getSystemService(AlarmManager.class).cancel(pending(c));
    }

    private static PendingIntent pending(Context c) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(ACTION);
        return PendingIntent.getBroadcast(c, 7, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void show(Context c, int left, String note) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                CH, c.getString(R.string.remind_channel), NotificationManager.IMPORTANCE_DEFAULT));
        String text = note != null && !note.isEmpty() ? note
                : left > 0 ? c.getString(R.string.remind_left, left)
                : c.getString(R.string.remind_text);
        PendingIntent open = PendingIntent.getActivity(
                c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CH)
                .setContentTitle(c.getString(R.string.app_name))
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setSmallIcon(R.drawable.ic_moon)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        nm.notify(2, n);
    }
}
