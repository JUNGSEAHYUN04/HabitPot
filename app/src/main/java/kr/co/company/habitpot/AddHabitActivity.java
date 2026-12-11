package kr.co.company.habitpot;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * 새 화분 심기.
 * - EditText(습관 이름), Spinner(분류), RadioGroup(식물 종류), SeekBar(목표 횟수) (3·4·7장)
 * - 식물 종류를 바꾸면 미리보기 PlantView 가 바로 바뀐다
 * - 저장 후 setResult 로 메인에 결과 전달 (8장)
 */
public class AddHabitActivity extends AppCompatActivity {
    public static final String RESULT_NAME = "result_name";
    public static final String RESULT_GOAL = "result_goal";

    static final int GOAL_MIN = 7;
    static final int GOAL_MAX = 66;
    private static final int[] TYPE_IDS = {
            R.id.rbSunflower, R.id.rbTulip, R.id.rbCherry, R.id.rbRose, R.id.rbLavender};

    private EditText etName;
    private Spinner spCategory;
    private RadioGroup rgType;
    private SeekBar sbGoal;
    private TextView tvGoal, tvGoalComment;
    private PlantView preview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add);
        SystemBars.setupSubScreen(this, findViewById(R.id.scroll));

        etName = findViewById(R.id.etName);
        spCategory = findViewById(R.id.spCategory);
        rgType = findViewById(R.id.rgType);
        sbGoal = findViewById(R.id.sbGoal);
        tvGoal = findViewById(R.id.tvGoal);
        tvGoalComment = findViewById(R.id.tvGoalComment);
        preview = findViewById(R.id.plantPreview);

        // 식물 종류 선택 → 미리보기 갱신
        rgType.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                preview.setPlant(1f, PlantView.HEALTH_OK, selectedType());
            }
        });

        // 목표 횟수 SeekBar (7 ~ 66)
        sbGoal.setMax(GOAL_MAX - GOAL_MIN);
        sbGoal.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                showGoal(progress + GOAL_MIN);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        int defaultGoal = Prefs.get(this).getInt(Prefs.DEFAULT_GOAL, 21);
        sbGoal.setProgress(defaultGoal - GOAL_MIN);
        showGoal(defaultGoal);

        // 빠른 목표 버튼 3개가 리스너 하나를 공유
        View.OnClickListener preset = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int id = v.getId();
                int days = id == R.id.btnGoal7 ? 7 : id == R.id.btnGoal21 ? 21 : 66;
                sbGoal.setProgress(days - GOAL_MIN);
            }
        };
        findViewById(R.id.btnGoal7).setOnClickListener(preset);
        findViewById(R.id.btnGoal21).setOnClickListener(preset);
        findViewById(R.id.btnGoal66).setOnClickListener(preset);

        Button btnPlant = findViewById(R.id.btnPlant);
        btnPlant.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                plant();
            }
        });

        preview.setPlant(1f, PlantView.HEALTH_OK, selectedType());
    }

    private void showGoal(int days) {
        tvGoal.setText("물 " + days + "번이면 꽃이 펴요");
        tvGoalComment.setText(DayUtil.goalComment(days));
    }

    private int selectedType() {
        int checked = rgType.getCheckedRadioButtonId();
        for (int i = 0; i < TYPE_IDS.length; i++) {
            if (TYPE_IDS[i] == checked) return i;
        }
        return 0;
    }

    private void plant() {
        String name = etName.getText().toString().trim();
        if (name.isEmpty()) {
            etName.setError("어떤 습관을 키울지 적어 주세요");
            return;
        }
        Habit h = new Habit();
        h.name = name;
        h.category = spCategory.getSelectedItem().toString();
        h.plantType = selectedType();
        h.goalDays = sbGoal.getProgress() + GOAL_MIN;
        h.createdAt = System.currentTimeMillis();
        HabitDbHelper.getInstance(this).insertHabit(h);

        Intent result = new Intent();
        result.putExtra(RESULT_NAME, h.name);
        result.putExtra(RESULT_GOAL, h.goalDays);
        setResult(RESULT_OK, result);
        finish();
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
