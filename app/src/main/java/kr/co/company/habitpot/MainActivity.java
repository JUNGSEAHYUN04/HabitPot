package kr.co.company.habitpot;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 메인 화면 "베란다".
 * - 오늘 물 준 화분 수 + 자정까지 남은 시간(작업 스레드로 1초마다 갱신)
 * - 베란다 / 온실 탭 = 프래그먼트 교체
 * - 나의 베란다 카드: 레벨·경험치와 꾸민 장면(VerandaView). 누르면 꾸미기 화면 (startActivityForResult)
 * - 옵션 메뉴: 베란다 꾸미기, 성장 기록, 일지 내보내기(AsyncTask + 내부/외부 파일), 일지 보기, 설정, 앱 정보
 * - 새 화분 심기 = startActivityForResult
 */
public class MainActivity extends AppCompatActivity {
    private static final String TAG = "LifeCycle";
    static final int REQ_ADD = 1;
    static final int REQ_DECORATE = 2;
    static final String JOURNAL_FILE = "habitpot_journal.txt";
    private static final String STATE_TAB = "showingShelf";

    private TextView tvGreeting, tvDate, tvToday, tvCountdown;
    private TextView tvLevel, tvLevelTitle, tvXp, tvNextDecor;
    private ProgressBar pbXp;
    private VerandaView veranda;
    private View dotNewDecor;
    private ProgressBar pbToday;
    private View btnTabShelf, btnTabGreenhouse;
    private boolean showingShelf = true;
    private Fragment current;
    private HabitDbHelper db;

    // 자정 카운트다운 스레드
    private volatile boolean running = false;
    private Thread clockThread;
    private String shownDay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Log.i(TAG, "MainActivity onCreate() 호출");
        setupBars();

        db = HabitDbHelper.getInstance(this);
        tvGreeting = findViewById(R.id.tvGreeting);
        tvDate = findViewById(R.id.tvDate);
        veranda = findViewById(R.id.veranda);
        tvLevel = findViewById(R.id.tvLevel);
        tvLevelTitle = findViewById(R.id.tvLevelTitle);
        tvXp = findViewById(R.id.tvXp);
        pbXp = findViewById(R.id.pbXp);
        tvNextDecor = findViewById(R.id.tvNextDecor);
        dotNewDecor = findViewById(R.id.dotNewDecor);
        tvToday = findViewById(R.id.tvToday);
        tvCountdown = findViewById(R.id.tvCountdown);
        pbToday = findViewById(R.id.pbToday);
        btnTabShelf = findViewById(R.id.btnTabShelf);
        btnTabGreenhouse = findViewById(R.id.btnTabGreenhouse);

        btnTabShelf.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(true);
            }
        });
        btnTabGreenhouse.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(false);
            }
        });
        // 베란다 카드나 꾸미기 버튼 → 꾸미기 화면 (명시적 인텐트 + 결과 받기, 8장)
        View.OnClickListener openDecorate = new View.OnClickListener() {
            @Override
            @SuppressWarnings("deprecation")
            public void onClick(View v) {
                startActivityForResult(new Intent(MainActivity.this, DecorateActivity.class), REQ_DECORATE);
            }
        };
        findViewById(R.id.btnDecorate).setOnClickListener(openDecorate);
        veranda.setOnClickListener(openDecorate);

        findViewById(R.id.btnAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            @SuppressWarnings("deprecation")
            public void onClick(View v) {
                startActivityForResult(new Intent(MainActivity.this, AddHabitActivity.class), REQ_ADD);
            }
        });

        if (savedInstanceState != null) showingShelf = savedInstanceState.getBoolean(STATE_TAB, true);
        showTab(showingShelf);

        NotificationHelper.createChannel(this);
        requestNotificationPermission();
        NotificationHelper.applySchedule(this);
    }

    /** 디자인: 툴바(옵션 메뉴) + 상태바·내비게이션 바와 겹치지 않게 여백 */
    private void setupBars() {
        SystemBars.edgeToEdge(this, false);   // 밝은 배경 → 상태바 아이콘은 어둡게
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayShowTitleEnabled(false);
        android.graphics.drawable.Drawable more = getDrawable(R.drawable.ic_more).mutate();
        more.setTint(getColor(R.color.text_main));
        toolbar.setOverflowIcon(more);
        SystemBars.padTop(findViewById(R.id.header));
        View rightPane = findViewById(R.id.rightPane);          // 가로 화면에만 있음
        if (rightPane != null) SystemBars.padTop(rightPane);
        SystemBars.padBottom(findViewById(R.id.bottomBar), false);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_TAB, showingShelf);
    }

    private void showTab(boolean shelf) {
        showingShelf = shelf;
        current = shelf ? new ShelfFragment() : new GreenhouseFragment();
        FragmentTransaction ft = getSupportFragmentManager().beginTransaction();
        ft.replace(R.id.fragmentContainer, current);
        ft.commit();
        btnTabShelf.setSelected(shelf);
        btnTabGreenhouse.setSelected(!shelf);
    }

    /** 상단: 인사말 + 오늘 물 준 화분 수 */
    public void refreshHeader() {
        tvGreeting.setText(getString(R.string.greeting_fmt, Prefs.nickname(this)));
        tvDate.setText(DayUtil.pretty(System.currentTimeMillis()));
        List<Habit> growing = db.getGrowing();
        veranda.setPlants(growing);
        veranda.reloadDecor();
        refreshLevel();
        int done = 0;
        for (Habit h : growing) if (h.checkedToday) done++;
        if (growing.isEmpty()) {
            tvToday.setText(R.string.today_empty);
            pbToday.setMax(1);
            pbToday.setProgress(0);
        } else {
            tvToday.setText(getString(R.string.today_fmt, done, growing.size()));
            pbToday.setMax(growing.size());
            pbToday.setProgress(done);
        }
        shownDay = DayUtil.today();
    }

    /** 레벨·경험치 바 + 다음 해금 안내 + 새 오브젝트 알림 점 */
    private void refreshLevel() {
        Level lv = Level.of(db.totalXp());
        tvLevel.setText("Lv." + lv.level);
        tvLevelTitle.setText(lv.title());
        tvXp.setText(lv.into + " / " + lv.need + " XP");
        pbXp.setMax(lv.need);
        pbXp.setProgress(lv.into);
        Decor next = Decor.nextLocked(lv.level);
        tvNextDecor.setText(next == null
                ? "모든 오브젝트를 해금했어요! 마음껏 꾸며 보세요"
                : "Lv." + next.level + "에 「" + next.name + "」 해금 · " + lv.remaining() + " XP 남음");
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
        if (current instanceof ShelfFragment) ((ShelfFragment) current).reload();
        Toast.makeText(this, "🌅 새로운 하루! 화분들이 물을 기다려요.", Toast.LENGTH_SHORT).show();
    }

    // ───────────── 8장: 결과 받기 ─────────────
    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_ADD && resultCode == RESULT_OK && data != null) {
            String name = data.getStringExtra(AddHabitActivity.RESULT_NAME);
            int goal = data.getIntExtra(AddHabitActivity.RESULT_GOAL, 0);
            Toast.makeText(this, "🌱 「" + name + "」 화분을 심었어요!\n" + goal + "번 물을 주면 꽃이 펴요.",
                    Toast.LENGTH_LONG).show();
            if (!showingShelf) showTab(true);
        } else if (requestCode == REQ_DECORATE && resultCode == RESULT_OK && data != null) {
            int placed = data.getIntExtra(DecorateActivity.RESULT_PLACED, 0);
            Toast.makeText(this, placed > 0
                    ? "🛋 베란다에 오브젝트 " + placed + "개를 놓았어요."
                    : "베란다를 깔끔하게 비웠어요.", Toast.LENGTH_SHORT).show();
        }
    }

    // ───────────── 5장: 옵션 메뉴 ─────────────
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_decorate) {
            startActivityForResult(new Intent(this, DecorateActivity.class), REQ_DECORATE);
            return true;
        } else if (id == R.id.action_growth_log) {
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
                    .setTitle("🪴 습관 화분")
                    .setMessage("습관 하나 = 화분 하나.\n\n"
                            + "하루에 한 번 습관을 지키면 물을 줄 수 있어요. 물을 줄수록 식물이 자라고, "
                            + "목표 횟수를 채우면 꽃이 피어 온실로 옮겨져요.\n\n"
                            + "이틀 동안 물을 못 받으면 목이 마르고, 사흘이 지나면 시들어요. "
                            + "그래도 다시 물을 주면 살아나요.\n\n"
                            + "물을 주면 경험치가 쌓이고, 레벨이 오를 때마다 베란다를 꾸밀 오브젝트가 해금돼요.\n\n버전 2.0")
                    .setPositiveButton("확인", null)
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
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
            sb.append("습관 화분 일지 — ").append(Prefs.nickname(MainActivity.this)).append("\n");
            sb.append("작성일: ").append(DayUtil.pretty(System.currentTimeMillis())).append("\n");
            Level lv = Level.of(db.totalXp());
            sb.append("정원사 레벨: Lv.").append(lv.level).append(" ").append(lv.title())
              .append(" (누적 ").append(lv.xp).append(" XP)\n");

            for (int i = 0; i < all.size(); i++) {
                Habit h = all.get(i);
                sb.append("\n").append(h.isBloomed() ? "🌸 " : "🪴 ").append(h.name)
                  .append(" [").append(h.category).append("]\n");
                sb.append("물 준 횟수 ").append(h.total).append(" / ").append(h.goalDays)
                  .append(" · 현재 ").append(h.streak).append("일 연속 · 최고 ")
                  .append(h.bestStreak).append("일\n");
                for (CheckIn c : db.getCheckIns(h.id)) {
                    sb.append("  - ").append(c.day);
                    if (c.rating > 0) sb.append(" ★").append(c.rating);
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
                .setTitle("📓 " + JOURNAL_FILE)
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
