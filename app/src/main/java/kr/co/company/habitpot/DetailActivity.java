package kr.co.company.habitpot;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 화분 상세 화면.
 * - ListView 하나에 addHeaderView 로 큰 화분·통계를 붙이고, 아래에 물 준 기록을 나열 (7장)
 * - 물 주기: 커스텀 대화상자(RatingBar + EditText) → DB 저장 (5·12장)
 * - 물 주는 애니메이션: 작업 스레드가 Handler 에 Message 를 보내 프레임을 그린다 (11장)
 * - 목표를 채우면 꽃이 피고 온실로 이동, 자랑하기(암시적 인텐트) (8장)
 */
public class DetailActivity extends AppCompatActivity {
    public static final String EXTRA_HABIT_ID = "habit_id";

    private static final int MSG_FRAME = 1;
    private static final int MSG_DONE = 2;
    private static final int FRAMES = 60;

    private HabitDbHelper db;
    private Habit habit;
    private final List<CheckIn> records = new ArrayList<>();
    private RecordAdapter adapter;

    private PlantView plant;
    private TextView tvName, tvMeta, tvHealth, tvGrowth, tvStreak, tvBest, tvAvg, tvNoRecord;
    private ProgressBar pbGrowth;
    private LinearLayout weekStrip;
    private Button btnWater;

    // 애니메이션
    private float fromGrowth, toGrowth;
    private volatile boolean animating = false;

    /** 11장: 작업 스레드가 보낸 Message 를 메인 스레드에서 처리 */
    private final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message msg) {
            if (msg.what == MSG_FRAME) {
                float p = msg.arg1 / (float) FRAMES;
                plant.setWaterProgress(p);
                // 물방울이 흙에 닿는 후반부(50% 이후)에 식물이 자란다
                float grow = Math.max(0f, (p - 0.5f) / 0.5f);
                plant.setGrowth(fromGrowth + (toGrowth - fromGrowth) * grow);
            } else if (msg.what == MSG_DONE) {
                plant.setWaterProgress(0f);
                animating = false;
                afterWatering();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);
        SystemBars.setupSubScreen(this, findViewById(R.id.listRecords));

        db = HabitDbHelper.getInstance(this);
        long id = getIntent().getLongExtra(EXTRA_HABIT_ID, -1);
        habit = db.getHabit(id);
        if (habit == null) {
            Toast.makeText(this, "화분을 찾을 수 없어요.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ListView list = findViewById(R.id.listRecords);
        View header = LayoutInflater.from(this).inflate(R.layout.detail_header, list, false);
        list.addHeaderView(header, null, false);
        tvNoRecord = (TextView) LayoutInflater.from(this).inflate(R.layout.detail_footer, list, false);
        list.addFooterView(tvNoRecord, null, false);
        adapter = new RecordAdapter(this, records);
        list.setAdapter(adapter);

        plant = header.findViewById(R.id.plantBig);
        tvName = header.findViewById(R.id.tvName);
        tvMeta = header.findViewById(R.id.tvMeta);
        tvHealth = header.findViewById(R.id.tvHealth);
        tvGrowth = header.findViewById(R.id.tvGrowth);
        pbGrowth = header.findViewById(R.id.pbGrowth);
        weekStrip = header.findViewById(R.id.weekStrip);
        tvStreak = header.findViewById(R.id.tvStreak);
        tvBest = header.findViewById(R.id.tvBest);
        tvAvg = header.findViewById(R.id.tvAvg);
        btnWater = header.findViewById(R.id.btnWater);

        btnWater.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWaterDialog();
            }
        });
        header.findViewById(R.id.btnShare).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(shareIntent(habit));
            }
        });

        bind();
    }

    /** DB 에서 다시 읽어 화면 전체 갱신 */
    private void bind() {
        habit = db.getHabit(habit.id);
        if (habit == null) { finish(); return; }
        records.clear();
        records.addAll(db.getCheckIns(habit.id));
        adapter.notifyDataSetChanged();
        tvNoRecord.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE);

        if (getSupportActionBar() != null) getSupportActionBar().setTitle(habit.name);
        plant.setPlant(habit.growth(), habit.health(), habit.plantType);
        tvName.setText(habit.name);
        String[] types = getResources().getStringArray(R.array.plant_types);
        tvMeta.setText(habit.category + " · " + types[habit.plantType] + " · "
                + DayUtil.pretty(habit.createdAt) + " 심음");
        tvHealth.setText(habit.healthText());
        SystemBars.iconStart(tvHealth, healthIcon(), 18, getColor(R.color.leaf));

        pbGrowth.setMax(habit.goalDays);
        pbGrowth.setProgress(habit.total);
        tvGrowth.setText(habit.isBloomed()
                ? "물 " + habit.total + "번 만에 꽃을 피웠어요"
                : "물 " + habit.total + " / " + habit.goalDays + "번 · 꽃까지 " + habit.remainingDays() + "번 남음");

        tvStreak.setText(String.valueOf(habit.streak));
        tvBest.setText(String.valueOf(habit.bestStreak));
        tvAvg.setText(habit.avgRating > 0 ? String.format(Locale.KOREA, "%.1f", habit.avgRating) : "-");

        buildWeekStrip();

        if (habit.isBloomed()) {
            btnWater.setEnabled(false);
            btnWater.setText(R.string.btn_bloomed);
        } else if (habit.checkedToday) {
            btnWater.setEnabled(false);
            btnWater.setText(R.string.btn_watered);
        } else {
            btnWater.setEnabled(true);
            btnWater.setText(R.string.btn_water);
        }
    }

    /** 최근 7일 물 준 날 표시 (뷰를 코드로 생성) */
    private void buildWeekStrip() {
        weekStrip.removeAllViews();
        Set<String> days = new HashSet<>();
        for (CheckIn c : records) days.add(c.day);
        LocalDate today = LocalDate.now();
        LocalDate planted = DayUtil.dateOf(habit.createdAt);
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            TextView tv = new TextView(this);
            // 물 준 날: 물방울 / 안 준 날: 빈 원 / 심기 전: 흐린 빈 원 (선 아이콘)
            boolean watered = days.contains(d.toString());
            tv.setText(DayUtil.weekdayLetter(d));
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(13);
            tv.setCompoundDrawablePadding(Math.round(8 * getResources().getDisplayMetrics().density));
            SystemBars.iconBottom(tv, watered ? R.drawable.ic_drop : R.drawable.ic_circle, 20,
                    getColor(watered ? R.color.leaf : d.isBefore(planted) ? R.color.line : R.color.disabled));
            tv.setTextColor(getColor(i == 0 ? R.color.leaf : R.color.text_sub));
            if (i == 0) tv.setTypeface(getResources().getFont(R.font.suit_bold));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            weekStrip.addView(tv, lp);
        }
    }

    /** 상태 문구 앞 선 아이콘 */
    private int healthIcon() {
        if (habit.isBloomed()) return R.drawable.ic_flower;
        if (habit.checkedToday) return R.drawable.ic_check_circle;
        switch (habit.health()) {
            case PlantView.HEALTH_THIRSTY: return R.drawable.ic_alert;
            case PlantView.HEALTH_WILTED: return R.drawable.ic_wilt;
            default: return R.drawable.ic_sprout;
        }
    }

    // ───────────── 물 주기 ─────────────
    private void showWaterDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_water, null);
        final RatingBar rb = view.findViewById(R.id.rbToday);
        final EditText memo = view.findViewById(R.id.etMemo);
        final TextView comment = view.findViewById(R.id.tvRatingComment);
        rb.setOnRatingBarChangeListener(new RatingBar.OnRatingBarChangeListener() {
            @Override
            public void onRatingChanged(RatingBar ratingBar, float rating, boolean fromUser) {
                comment.setText(ratingComment(rating));
            }
        });
        comment.setText(ratingComment(0));

        new AlertDialog.Builder(this)
                .setTitle("💧 「" + habit.name + "」 오늘 지켰나요?")
                .setView(view)
                .setPositiveButton("물 주기", (d, w) -> water(rb.getRating(), memo.getText().toString().trim()))
                .setNegativeButton("아직이요", null)
                .show();
    }

    private static String ratingComment(float r) {
        if (r <= 0) return "오늘 실천이 얼마나 만족스러웠나요?";
        if (r < 2.5f) return "겨우 해냈어요. 그래도 한 거예요!";
        if (r < 4f) return "괜찮게 해냈어요 🙂";
        return "완벽한 하루! 🌟";
    }

    private void water(float rating, String memo) {
        if (animating) return;
        boolean wasWilted = habit.health() == PlantView.HEALTH_WILTED;
        fromGrowth = habit.growth();
        if (db.water(habit.id, rating, memo) == -1) {
            Toast.makeText(this, "오늘은 이미 물을 줬어요.", Toast.LENGTH_SHORT).show();
            return;
        }
        habit = db.getHabit(habit.id);
        toGrowth = habit.growth();
        btnWater.setEnabled(false);
        plant.setHealth(PlantView.HEALTH_OK);
        if (wasWilted) Toast.makeText(this, "🌿 시들었던 화분이 다시 살아났어요!", Toast.LENGTH_SHORT).show();
        startWaterAnimation();
    }

    /** 11장: 작업 스레드 → Handler.sendMessage 로 60프레임 애니메이션 */
    private void startWaterAnimation() {
        animating = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                for (int i = 1; i <= FRAMES && animating; i++) {
                    Message msg = handler.obtainMessage(MSG_FRAME, i, 0);
                    handler.sendMessage(msg);
                    try {
                        Thread.sleep(25);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
                handler.sendEmptyMessage(MSG_DONE);
            }
        }).start();
    }

    private void afterWatering() {
        NotificationHelper.cancelReminderNotification(this);
        if (!habit.isBloomed() && habit.total >= habit.goalDays) {
            db.setBloomed(habit.id, System.currentTimeMillis());
            bind();
            showBloomDialog();
        } else {
            bind();
            int stageBefore = PlantView.stageOf(fromGrowth), stageAfter = PlantView.stageOf(toGrowth);
            String msg = stageAfter > stageBefore
                    ? "🌱 " + stageName(stageAfter) + "(으)로 자랐어요!"
                    : "💧 물을 줬어요. 꽃까지 " + habit.remainingDays() + "번 남았어요.";
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        }
    }

    private static String stageName(int stage) {
        String[] names = {"씨앗", "새싹", "떡잎", "줄기", "꽃봉오리", "꽃"};
        return names[stage];
    }

    private void showBloomDialog() {
        new AlertDialog.Builder(this)
                .setTitle("🌸 꽃이 피었어요!")
                .setMessage("「" + habit.name + "」을(를) " + habit.total + "번 지켜서 꽃을 피웠어요.\n"
                        + "최고 " + habit.bestStreak + "일 연속! 이 화분은 온실로 옮길게요.")
                .setPositiveButton("자랑하기", (d, w) -> startActivity(shareIntent(habit)))
                .setNegativeButton("확인", null)
                .show();
    }

    /** 8장: 암시적 인텐트로 다른 앱에 공유 */
    public static Intent shareIntent(Habit h) {
        String text = h.isBloomed()
                ? "🌸 습관 화분에서 「" + h.name + "」 꽃을 피웠어요! 물 " + h.total + "번, 최고 "
                        + h.bestStreak + "일 연속 🔥"
                : "🪴 「" + h.name + "」 화분을 키우는 중! 지금 " + h.streak + "일 연속, 꽃까지 "
                        + h.remainingDays() + "번 남았어요.";
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        return Intent.createChooser(send, "화분 자랑하기");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        animating = false;
        handler.removeCallbacksAndMessages(null);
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
