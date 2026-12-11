package kr.co.company.habitpot;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.content.res.Configuration;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 홈 화면 "나의 베란다" — 게임풍 HUD (DESIGN.md 7장).
 * - 화면 전체: 베란다 장면(VerandaView). 화분을 누르면 상세 화면, 화분이 없으면 가운데 빈 상태 카드
 * - 위 HUD: 레벨 배지(누르면 다음 해금 안내), 누적 경험치, 친구 버튼, 더보기(PopupMenu, 5장)
 * - 오늘 할 일 보드: 화분마다 체크칸, 자정까지 남은 시간(작업 스레드로 1초마다 갱신, 11장). 이름표를 누르면 접힘
 * - 물 게이지: 오늘 물 준 화분 비율 (커스텀 뷰 GaugeView)
 * - 아래 슬롯 바: 물 주기 / 화분 심기 / 꾸미기 / 내 화분
 * - 처음 실행이면 별명 계정 만들기 화면으로 보낸다
 */
public class MainActivity extends AppCompatActivity {
    private static final String TAG = "LifeCycle";
    static final int REQ_ADD = 1;
    static final int REQ_DECORATE = 2;
    static final String JOURNAL_FILE = "habitpot_journal.txt";

    private static final int MAX_TASK_ROWS = 4;
    private TextView tvOwner, tvCountdown, tvLevel, tvLevelTitle, tvXp, tvGauge, tvBoardTitle;
    private ProgressBar pbXp;
    private GaugeView gauge;
    private LinearLayout taskList;
    private View dotNewDecor;
    private boolean boardOpen = true;
    private List<Habit> growing = new ArrayList<>();
    private VerandaView veranda;
    private View emptyCard;
    private HabitDbHelper db;

    // 자정 카운트다운 스레드
    private volatile boolean running = false;
    private Thread clockThread;
    private String shownDay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Account.exists(this)) {                       // 계정이 없으면 별명부터
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        Log.i(TAG, "MainActivity onCreate() 호출");
        setupBars();

        db = HabitDbHelper.getInstance(this);
        tvOwner = findViewById(R.id.tvOwner);
        tvCountdown = findViewById(R.id.tvCountdown);
        tvLevel = findViewById(R.id.tvLevel);
        tvLevelTitle = findViewById(R.id.tvLevelTitle);
        tvXp = findViewById(R.id.tvXp);
        tvGauge = findViewById(R.id.tvGauge);
        tvBoardTitle = findViewById(R.id.tvBoardTitle);
        pbXp = findViewById(R.id.pbXp);
        gauge = findViewById(R.id.waterGauge);
        taskList = findViewById(R.id.taskList);
        dotNewDecor = findViewById(R.id.dotNewDecor);
        veranda = findViewById(R.id.veranda);
        emptyCard = findViewById(R.id.emptyCard);

        // 장면 속 화분 → 상세 화면 (명시적 인텐트 + extra, 8장)
        veranda.setOnPotClickListener(new VerandaView.OnPotClickListener() {
            @Override
            public void onPotClick(Habit habit) {
                openDetail(habit);
            }
        });

        View.OnClickListener openAdd = new View.OnClickListener() {
            @Override
            @SuppressWarnings("deprecation")
            public void onClick(View v) {
                startActivityForResult(new Intent(MainActivity.this, AddHabitActivity.class), REQ_ADD);
            }
        };
        findViewById(R.id.slotPlant).setOnClickListener(openAdd);
        findViewById(R.id.btnEmptyAdd).setOnClickListener(openAdd);
        findViewById(R.id.slotWater).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                waterNext();
            }
        });
        findViewById(R.id.slotPots).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, PotsActivity.class));
            }
        });
        findViewById(R.id.slotDecor).setOnClickListener(new View.OnClickListener() {
            @Override
            @SuppressWarnings("deprecation")
            public void onClick(View v) {
                startActivityForResult(new Intent(MainActivity.this, DecorateActivity.class), REQ_DECORATE);
            }
        });
        findViewById(R.id.btnFriends).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, FriendsActivity.class));
            }
        });
        findViewById(R.id.btnMore).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMoreMenu(v);
            }
        });
        findViewById(R.id.levelBadge).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLevelInfo();
            }
        });
        tvBoardTitle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boardOpen = !boardOpen;
                refreshTasks();
            }
        });
        // 가로 화면은 높이가 낮으니 할 일 보드를 접은 채로 시작 (8장 상태 저장으로 유지)
        boardOpen = savedInstanceState != null
                ? savedInstanceState.getBoolean("boardOpen", true)
                : getResources().getConfiguration().orientation != Configuration.ORIENTATION_LANDSCAPE;

        NotificationHelper.createChannel(this);
        requestNotificationPermission();
        NotificationHelper.applySchedule(this);
    }

    /** 상태바·내비게이션 바와 겹치지 않게 HUD 여백 + 장면에 가려지는 높이 알려 주기 */
    private void setupBars() {
        SystemBars.edgeToEdge(this, false);   // 밝은 장면 → 상태바 아이콘은 어둡게
        SystemBars.padTop(findViewById(R.id.header));
        SystemBars.padBottom(findViewById(R.id.bottomCard), false);
        View.OnLayoutChangeListener sync = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                syncSceneInsets();
            }
        };
        findViewById(R.id.header).addOnLayoutChangeListener(sync);
        findViewById(R.id.bottomCard).addOnLayoutChangeListener(sync);
    }

    /** HUD 아래 ~ 슬롯 바 위가 보이는 영역. 빈 상태 카드도 그 가운데로 옮긴다 */
    private void syncSceneInsets() {
        View header = findViewById(R.id.header), bottom = findViewById(R.id.bottomCard);
        int top = header.getBottom();
        // 세로 화면: 슬롯 바가 아래에 깔린다. 가로 화면: 오른쪽에 서 있으므로 아래는 가리지 않는다
        boolean barAtBottom = bottom.getWidth() > veranda.getWidth() / 2;
        int covered = barAtBottom ? veranda.getHeight() - bottom.getTop() : 0;
        veranda.setSceneInsets(top, covered);
        emptyCard.setTranslationY((top - covered) / 2f);
    }

    private void openDetail(Habit habit) {
        Intent intent = new Intent(this, DetailActivity.class);
        intent.putExtra(DetailActivity.EXTRA_HABIT_ID, habit.id);
        startActivity(intent);
    }

    /** 물 주기 슬롯: 아직 물을 못 받은 첫 화분으로 */
    private void waterNext() {
        for (Habit h : growing) {
            if (!h.checkedToday) {
                openDetail(h);
                return;
            }
        }
        Toast.makeText(this, growing.isEmpty() ? "먼저 화분을 심어 주세요." : "오늘은 모든 화분에 물을 줬어요.",
                Toast.LENGTH_SHORT).show();
    }

    /** 레벨 배지: 다음 레벨까지 남은 경험치와 다음 해금 오브젝트 */
    private void showLevelInfo() {
        Level lv = Level.of(db.totalXp());
        Decor next = Decor.nextLocked(lv.level);
        new AlertDialog.Builder(this)
                .setTitle("레벨 " + lv.level + " " + lv.title())
                .setMessage("다음 레벨까지 " + lv.remaining() + " XP 남았어요.\n"
                        + (next == null ? "모든 오브젝트를 해금했어요." : "레벨 " + next.level + "이 되면 「" + next.name + "」을 쓸 수 있어요.")
                        + "\n\n물 주기 +" + Level.XP_WATER + " · 메모 +" + Level.XP_MEMO + " · 7일 연속 +" + Level.XP_STREAK7
                        + " · 꽃 피우기 +" + Level.XP_BLOOM + " · 친구 응원 받기 +" + Level.XP_FRIEND)
                .setPositiveButton("확인", null)
                .setNeutralButton("성장 기록", (d, w) -> startActivity(new Intent(this, GrowthLogActivity.class)))
                .show();
    }

    /** 더보기 버튼: PopupMenu (5장) */
    private void showMoreMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenuInflater().inflate(R.menu.menu_more, popup.getMenu());
        popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                return handleMenu(item.getItemId());
            }
        });
        popup.show();
    }

    /** HUD·장면 전체 갱신 */
    public void refreshHeader() {
        growing = db.getGrowing();
        int done = 0;
        for (Habit h : growing) if (h.checkedToday) done++;

        tvOwner.setText(Account.nickname(this));
        veranda.setPlants(growing);
        veranda.reloadDecor();
        emptyCard.setVisibility(growing.isEmpty() ? View.VISIBLE : View.GONE);

        findViewById(R.id.taskBoard).setVisibility(growing.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.gaugeBox).setVisibility(growing.isEmpty() ? View.GONE : View.VISIBLE);
        gauge.setProgress(growing.isEmpty() ? 0f : done / (float) growing.size());
        tvGauge.setText(done + "/" + growing.size());
        refreshTasks();
        refreshLevel();
        shownDay = DayUtil.today();
    }

    /** 오늘 할 일 보드: 물을 아직 안 준 화분을 위로, 최대 4줄 */
    private void refreshTasks() {
        int left = 0;
        for (Habit h : growing) if (!h.checkedToday) left++;
        tvBoardTitle.setText(left == 0 ? "오늘 할 일 완료" : "오늘 할 일 " + left + (boardOpen ? "  ▴" : "  ▾"));
        taskList.removeAllViews();
        taskList.setVisibility(boardOpen ? View.VISIBLE : View.GONE);
        tvCountdown.setVisibility(boardOpen && left > 0 ? View.VISIBLE : View.GONE);
        if (!boardOpen) return;
        List<Habit> order = new ArrayList<>();
        for (Habit h : growing) if (!h.checkedToday) order.add(h);
        for (Habit h : growing) if (h.checkedToday) order.add(h);
        LayoutInflater inf = LayoutInflater.from(this);
        for (int i = 0; i < order.size() && i < MAX_TASK_ROWS; i++) {
            final Habit h = order.get(i);
            View row = inf.inflate(R.layout.item_task, taskList, false);
            TextView tv = row.findViewById(R.id.tvTask);
            tv.setText(h.name);
            tv.setAlpha(h.checkedToday ? 0.55f : 1f);
            ((ImageView) row.findViewById(R.id.ivTask))
                    .setImageResource(h.checkedToday ? R.drawable.ic_box_on : R.drawable.ic_box_off);
            row.setContentDescription(h.name + (h.checkedToday ? ", 오늘 물 줌" : ", 물 주기 전"));
            row.setOnClickListener(v -> openDetail(h));
            taskList.addView(row);
        }
        if (order.size() > MAX_TASK_ROWS) {
            TextView more = (TextView) inf.inflate(R.layout.item_task, taskList, false).findViewById(R.id.tvTask);
            ((ViewGroup) more.getParent()).removeView(more);
            more.setText("외 " + (order.size() - MAX_TASK_ROWS) + "개는 내 화분에서");
            more.setTextColor(getColor(R.color.wood));
            more.setOnClickListener(v -> startActivity(new Intent(this, PotsActivity.class)));
            taskList.addView(more, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    Math.round(26 * getResources().getDisplayMetrics().density)));
        }
    }

    /** 레벨 배지·경험치 + 새로 해금된 오브젝트 표시 */
    private void refreshLevel() {
        int total = db.totalXp();
        Level lv = Level.of(total);
        tvLevel.setText(String.valueOf(lv.level));
        tvLevelTitle.setText(lv.title());
        pbXp.setMax(lv.need);
        pbXp.setProgress(lv.into);
        tvXp.setText(String.format(Locale.KOREA, "%,d XP", total));
        int seen = Prefs.get(this).getInt(Prefs.SEEN_LEVEL, 1);
        dotNewDecor.setVisibility(Decor.unlockedBetween(seen, lv.level).isEmpty() ? View.GONE : View.VISIBLE);
    }

    // ───────────── 11장: 자정 카운트다운 작업 스레드 ─────────────
    private void startClock() {
        running = true;
        clockThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (running) {
                    tvCountdown.post(new Runnable() {
                        @Override
                        public void run() {
                            tvCountdown.setText(getString(R.string.countdown_fmt, DayUtil.untilMidnight()));
                            // 자정이 지나 날짜가 바뀌면 화분 상태를 다시 계산
                            if (!DayUtil.today().equals(shownDay)) onDayChanged();
                        }
                    });
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }
        });
        clockThread.start();
    }

    private void stopClock() {
        running = false;
        if (clockThread != null) clockThread.interrupt();
    }

    private void onDayChanged() {
        refreshHeader();
        Toast.makeText(this, "새로운 하루예요. 화분들이 물을 기다려요.", Toast.LENGTH_SHORT).show();
    }

    // ───────────── 8장: 결과 받기 ─────────────
    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_ADD && resultCode == RESULT_OK && data != null) {
            String name = data.getStringExtra(AddHabitActivity.RESULT_NAME);
            int goal = data.getIntExtra(AddHabitActivity.RESULT_GOAL, 0);
            Toast.makeText(this, "「" + name + "」 화분을 심었어요. " + goal + "번 물을 주면 꽃이 펴요.",
                    Toast.LENGTH_LONG).show();
        } else if (requestCode == REQ_DECORATE && resultCode == RESULT_OK && data != null) {
            int placed = data.getIntExtra(DecorateActivity.RESULT_PLACED, 0);
            Toast.makeText(this, placed > 0
                    ? "베란다에 오브젝트 " + placed + "개를 놓았어요."
                    : "베란다를 깔끔하게 비웠어요.", Toast.LENGTH_SHORT).show();
        }
    }

    // ───────────── 5장: 더보기 메뉴 처리 ─────────────
    @SuppressWarnings("deprecation")
    private boolean handleMenu(int id) {
        if (id == R.id.action_growth_log) {
            startActivity(new Intent(this, GrowthLogActivity.class));
            return true;
        } else if (id == R.id.action_export) {
            new ExportTask().execute();
            return true;
        } else if (id == R.id.action_view_journal) {
            showJournal();
            return true;
        } else if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        } else if (id == R.id.action_about) {
            new AlertDialog.Builder(this)
                    .setTitle("습관 화분")
                    .setMessage("습관 하나 = 화분 하나.\n\n"
                            + "하루에 한 번 습관을 지키면 물을 줄 수 있어요. 물을 줄수록 식물이 자라고, "
                            + "목표 횟수를 채우면 꽃이 피어요.\n\n"
                            + "이틀 동안 물을 못 받으면 목이 마르고, 사흘이 지나면 시들어요. "
                            + "그래도 다시 물을 주면 살아나요.\n\n"
                            + "물을 주면 경험치가 쌓이고, 레벨이 오를 때마다 베란다를 꾸밀 오브젝트가 해금돼요. "
                            + "친구를 추가하면 친구 베란다에 놀러 가서 물을 주거나 응원을 남길 수 있어요.\n\n버전 3.0")
                    .setPositiveButton("확인", null)
                    .show();
            return true;
        }
        return false;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("boardOpen", boardOpen);
    }

    // ───────────── 11장 AsyncTask + 12장 파일 ─────────────
    // AsyncTask 는 API 30 부터 deprecated 이지만 강의에서 다룬 4단계 구조를 보여주기 위해 사용
    @SuppressWarnings("deprecation")
    private class ExportTask extends AsyncTask<Void, Integer, String> {
        private AlertDialog dialog;
        private ProgressBar bar;
        private TextView msg;

        @Override
        protected void onPreExecute() {
            View v = LayoutInflater.from(MainActivity.this).inflate(R.layout.dialog_progress, null);
            bar = v.findViewById(R.id.pbExport);
            msg = v.findViewById(R.id.tvExportMsg);
            msg.setText("화분 일지를 정리하는 중…");
            dialog = new AlertDialog.Builder(MainActivity.this).setView(v).setCancelable(false).create();
            dialog.show();
        }

        @Override
        protected String doInBackground(Void... params) {
            List<Habit> all = new ArrayList<>(db.getGrowing());
            all.addAll(db.getBloomed());
            StringBuilder sb = new StringBuilder();
            sb.append("습관 화분 일지 — ").append(Account.nickname(MainActivity.this)).append("\n");
            sb.append("작성일: ").append(DayUtil.pretty(System.currentTimeMillis())).append("\n");
            Level lv = Level.of(db.totalXp());
            sb.append("정원사 레벨: Lv.").append(lv.level).append(" ").append(lv.title())
              .append(" (누적 ").append(lv.xp).append(" XP)\n");

            for (int i = 0; i < all.size(); i++) {
                Habit h = all.get(i);
                sb.append("\n").append(h.isBloomed() ? "[꽃] " : "[화분] ").append(h.name)
                  .append(" [").append(h.category).append("]\n");
                sb.append("물 준 횟수 ").append(h.total).append(" / ").append(h.goalDays)
                  .append(" · 현재 ").append(h.streak).append("일 연속 · 최고 ")
                  .append(h.bestStreak).append("일\n");
                for (CheckIn c : db.getCheckIns(h.id)) {
                    sb.append("  - ").append(c.day);
                    if (c.rating > 0) sb.append(" 별점 ").append(c.rating);
                    if (c.memo != null && !c.memo.isEmpty()) sb.append(" ").append(c.memo);
                    sb.append("\n");
                }
                publishProgress(i + 1, all.size());
            }

            byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
            // ① 내부 저장소: 앱만 읽을 수 있는 파일
            try (FileOutputStream fos = openFileOutput(JOURNAL_FILE, MODE_PRIVATE)) {
                fos.write(bytes);
            } catch (IOException e) {
                return "저장 실패: " + e.getMessage();
            }
            // ② 외부 저장소: 외부 미디어가 장착돼 있는지 먼저 검사한 뒤 앱 전용 폴더(Documents)에 복사본 저장
            String external = "";
            if (Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
                File dir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
                if (dir != null) {
                    File out = new File(dir, JOURNAL_FILE);
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(bytes);
                        external = "\n외부 저장소에도 복사했어요:\n" + out.getAbsolutePath();
                    } catch (IOException e) {
                        external = "\n(외부 저장소 복사 실패)";
                    }
                }
            } else {
                external = "\n(외부 저장소가 없어 내부에만 저장했어요)";
            }
            return "화분 " + all.size() + "개의 일지를 " + JOURNAL_FILE + "에 저장했어요." + external;
        }

        @Override
        protected void onProgressUpdate(Integer... values) {
            bar.setMax(values[1]);
            bar.setProgress(values[0]);
            msg.setText("화분 일지를 정리하는 중… (" + values[0] + "/" + values[1] + ")");
        }

        @Override
        protected void onPostExecute(String result) {
            dialog.dismiss();
            Toast.makeText(MainActivity.this, result, Toast.LENGTH_LONG).show();
        }
    }

    private void showJournal() {
        String text;
        try (FileInputStream fis = openFileInput(JOURNAL_FILE)) {
            byte[] buffer = new byte[fis.available()];
            int read = fis.read(buffer);
            text = new String(buffer, 0, Math.max(read, 0), StandardCharsets.UTF_8);
        } catch (IOException e) {
            text = "아직 저장된 일지가 없어요.\n메뉴의 '일지 내보내기'를 먼저 눌러 주세요.";
        }
        new AlertDialog.Builder(this)
                .setTitle(JOURNAL_FILE)
                .setMessage(text)
                .setPositiveButton("닫기", null)
                .show();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
        }
    }

    // ───────────── 8장: 생명주기 ─────────────
    @Override
    protected void onStart() {
        super.onStart();
        Log.i(TAG, "MainActivity onStart() 호출");
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.i(TAG, "MainActivity onResume() 호출");
        refreshHeader();
        // 친구 기능: 내 베란다를 올리고, 받은 응원을 내려받는다 (작업 스레드)
        FriendStore store = FriendStore.get(this);
        store.publishMyVeranda();
        store.syncInbox(new FriendStore.Callback<Integer>() {
            @Override
            public void onResult(Integer fresh, String error) {
                if (fresh == null || fresh == 0) return;
                Toast.makeText(MainActivity.this, "친구에게서 응원 " + fresh + "개가 도착했어요.", Toast.LENGTH_SHORT).show();
                refreshLevel();
            }
        });
        startClock();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Log.i(TAG, "MainActivity onPause() 호출");
        stopClock();
    }

    @Override
    protected void onStop() {
        super.onStop();
        Log.i(TAG, "MainActivity onStop() 호출");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.i(TAG, "MainActivity onDestroy() 호출");
    }
}
