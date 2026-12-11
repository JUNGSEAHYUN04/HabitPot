package kr.co.company.habitpot;

import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TimePicker;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

/**
 * 설정: 닉네임, 물 주기 알림 on/off, 알림 시각(TimePickerDialog), 기본 목표 (12장 SharedPreferences)
 * 메인 화면의 onResume 이 이 화면의 onStop 보다 먼저 불리므로 onPause 에서 저장한다.
 */
public class SettingsActivity extends AppCompatActivity {
    private EditText etNickname;
    private Switch swReminder;
    private Button btnTime, btnGoal;
    private int hour, minute, defaultGoal;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        SystemBars.setupSubScreen(this, findViewById(R.id.scroll));

        etNickname = findViewById(R.id.etNickname);
        swReminder = findViewById(R.id.swReminder);
        btnTime = findViewById(R.id.btnTime);
        btnGoal = findViewById(R.id.btnGoal);

        SharedPreferences p = Prefs.get(this);
        etNickname.setText(p.getString(Prefs.NICKNAME, ""));
        swReminder.setChecked(p.getBoolean(Prefs.REMINDER_ON, true));
        hour = p.getInt(Prefs.REMINDER_HOUR, 21);
        minute = p.getInt(Prefs.REMINDER_MINUTE, 0);
        defaultGoal = p.getInt(Prefs.DEFAULT_GOAL, 21);
        showTime();
        showGoal();

        swReminder.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                btnTime.setEnabled(isChecked);
            }
        });
        btnTime.setEnabled(swReminder.isChecked());

        btnTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new TimePickerDialog(SettingsActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view, int h, int m) {
                        hour = h;
                        minute = m;
                        showTime();
                    }
                }, hour, minute, true).show();
            }
        });

        // 기본 목표: 단일 선택 목록 대화상자
        btnGoal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final int[] values = {7, 14, 21, 30, 66};
                String[] labels = {"7번 (일주일)", "14번 (2주)", "21번 (3주)", "30번 (한 달)", "66번 (자동 습관)"};
                int checked = 2;
                for (int i = 0; i < values.length; i++) if (values[i] == defaultGoal) checked = i;
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle("새 화분의 기본 목표")
                        .setSingleChoiceItems(labels, checked, (d, which) -> {
                            defaultGoal = values[which];
                            showGoal();
                            d.dismiss();
                        })
                        .show();
            }
        });

        findViewById(R.id.btnClearAll).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle("⚠️ 모든 화분 치우기")
                        .setMessage("베란다와 온실의 모든 화분, 물 준 기록, 경험치와 꾸민 오브젝트가 사라집니다.\n되돌릴 수 없어요.")
                        .setPositiveButton("모두 치우기", (d, w) -> {
                            HabitDbHelper.getInstance(SettingsActivity.this).deleteAll();
                            Decor.clearAll(SettingsActivity.this);
                            Prefs.get(SettingsActivity.this).edit().remove(Prefs.SEEN_LEVEL).apply();
                            Toast.makeText(SettingsActivity.this, "베란다를 비웠어요.", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("취소", null)
                        .show();
            }
        });
    }

    private void showTime() {
        btnTime.setText(String.format(Locale.KOREA, "매일 %02d:%02d 에 알려주기", hour, minute));
    }

    private void showGoal() {
        btnGoal.setText("새 화분 기본 목표: 물 " + defaultGoal + "번");
    }

    @Override
    protected void onPause() {
        super.onPause();
        Prefs.get(this).edit()
                .putString(Prefs.NICKNAME, etNickname.getText().toString().trim())
                .putBoolean(Prefs.REMINDER_ON, swReminder.isChecked())
                .putInt(Prefs.REMINDER_HOUR, hour)
                .putInt(Prefs.REMINDER_MINUTE, minute)
                .putInt(Prefs.DEFAULT_GOAL, defaultGoal)
                .apply();
        NotificationHelper.applySchedule(this);   // 바뀐 시각으로 알람 다시 등록
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
