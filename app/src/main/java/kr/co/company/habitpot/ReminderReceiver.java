package kr.co.company.habitpot;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 매일 알람 시각(또는 "1시간 뒤에" 알람)에 깨어나, 오늘 물을 못 받은 화분이 있을 때만 알림을 띄운다.
 * 알림의 "1시간 뒤에" 버튼도 이 리시버가 받는다.
 */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            NotificationHelper.applySchedule(context);   // 재부팅 후 알람 다시 등록
            return;
        }
        if (NotificationHelper.ACTION_SNOOZE.equals(intent.getAction())) {
            NotificationHelper.snooze(context);          // 알림의 "1시간 뒤에" 버튼
            return;
        }
        int thirsty = HabitDbHelper.getInstance(context).countThirstyToday();
        if (thirsty > 0) NotificationHelper.showReminder(context, thirsty);
    }
}
