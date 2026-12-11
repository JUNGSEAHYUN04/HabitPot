package kr.co.company.habitpot;

import android.Manifest;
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

import java.util.Calendar;

/** 매일 정해진 시각에 "목마른 화분" 알림을 보내는 기능 (5장 알림 + AlarmManager) */
public final class NotificationHelper {
    public static final String CHANNEL_ID = "water_reminder";
    private static final int NOTI_ID = 1;
    private static final int REQ_ALARM = 10;

    private NotificationHelper() { }

    public static void createChannel(Context ctx) {
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "물 주기 알림", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("오늘 물을 못 받은 화분이 있으면 알려줍니다.");
        ctx.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    public static void showReminder(Context ctx, int thirsty) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        createChannel(ctx);
        Intent intent = new Intent(ctx, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_drop)
                .setContentTitle("💧 목마른 화분이 " + thirsty + "개 있어요")
                .setContentText("오늘이 가기 전에 물을 주면 시들지 않아요.")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        ctx.getSystemService(NotificationManager.class).notify(NOTI_ID, n);
    }

    public static void cancelReminderNotification(Context ctx) {
        ctx.getSystemService(NotificationManager.class).cancel(NOTI_ID);
    }

    /** 설정값에 따라 매일 반복 알람을 등록하거나 해제 */
    public static void applySchedule(Context ctx) {
        SharedPreferences p = Prefs.get(ctx);
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        PendingIntent pi = alarmIntent(ctx);
        am.cancel(pi);
        if (!p.getBoolean(Prefs.REMINDER_ON, true)) return;

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, p.getInt(Prefs.REMINDER_HOUR, 21));
        cal.set(Calendar.MINUTE, p.getInt(Prefs.REMINDER_MINUTE, 0));
        cal.set(Calendar.SECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_MONTH, 1);

        // 배터리를 아끼는 비정확 반복 알람 (권한 불필요)
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY, pi);
    }

    private static PendingIntent alarmIntent(Context ctx) {
        Intent intent = new Intent(ctx, ReminderReceiver.class);
        return PendingIntent.getBroadcast(ctx, REQ_ALARM, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
