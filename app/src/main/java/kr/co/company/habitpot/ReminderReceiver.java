package kr.co.company.habitpot;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 매일 알람 시각에 깨어나, 오늘 물을 못 받은 화분이 있을 때만 알림을 띄운다. */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            NotificationHelper.applySchedule(context);   // 재부팅 후 알람 다시 등록
            return;
        }
        int thirsty = HabitDbHelper.getInstance(context).countThirstyToday();
        if (thirsty > 0) NotificationHelper.showReminder(context, thirsty);
    }
}
