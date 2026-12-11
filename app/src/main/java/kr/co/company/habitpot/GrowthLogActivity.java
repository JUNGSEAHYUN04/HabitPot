package kr.co.company.habitpot;

import android.database.Cursor;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.SimpleCursorAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * 성장 기록: 경험치를 받은 내역.
 * - 12장 "데이터베이스와 어댑터": DB 커서를 SimpleCursorAdapter 로 ListView 에 바로 연결
 * - ViewBinder 로 열 값을 아이콘·문구로 바꿔서 보여준다
 * - 7장 Spinner 로 종류별 필터, 3장 TableLayout 으로 종류별 합계
 */
public class GrowthLogActivity extends AppCompatActivity {
    private static final String[] FILTER_KINDS = {null, HabitDbHelper.XP_WATER, HabitDbHelper.XP_MEMO,
            HabitDbHelper.XP_STREAK, HabitDbHelper.XP_BLOOM};

    private HabitDbHelper db;
    private SimpleCursorAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_growth_log);
        ListView list = findViewById(R.id.listXp);
        SystemBars.setupSubScreen(this, list);
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(R.string.title_growth_log);

        db = HabitDbHelper.getInstance(this);
        Level lv = Level.of(db.totalXp());
        ((TextView) findViewById(R.id.tvLevelLine)).setText("Lv." + lv.level + " " + lv.title()
                + " · 다음 레벨까지 " + lv.remaining() + " XP");
        ((TextView) findViewById(R.id.tvTotal)).setText(getString(R.string.log_total_fmt, lv.xp));
        ((TextView) findViewById(R.id.tvSumWater)).setText(String.valueOf(db.xpSum(HabitDbHelper.XP_WATER)));
        ((TextView) findViewById(R.id.tvSumMemo)).setText(String.valueOf(db.xpSum(HabitDbHelper.XP_MEMO)));
        ((TextView) findViewById(R.id.tvSumStreak)).setText(String.valueOf(db.xpSum(HabitDbHelper.XP_STREAK)));
        ((TextView) findViewById(R.id.tvSumBloom)).setText(String.valueOf(db.xpSum(HabitDbHelper.XP_BLOOM)));

        list.setEmptyView(findViewById(R.id.emptyLog));
        adapter = new SimpleCursorAdapter(this, R.layout.item_xp, db.xpCursor(null),
                new String[]{"kind", "habit_name", "day", "amount"},
                new int[]{R.id.ivKind, R.id.tvHabit, R.id.tvDay, R.id.tvAmount}, 0);
        adapter.setViewBinder(new SimpleCursorAdapter.ViewBinder() {
            @Override
            public boolean setViewValue(View view, Cursor cursor, int columnIndex) {
                String col = cursor.getColumnName(columnIndex);
                if (col.equals("kind")) {
                    String k = cursor.getString(columnIndex);
                    // 아이콘 대신 종류별 파스텔 점 하나만
                    view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(kindColor(k))));
                    return true;
                } else if (col.equals("habit_name")) {
                    String kind = cursor.getString(cursor.getColumnIndexOrThrow("kind"));
                    ((TextView) view).setText(cursor.getString(columnIndex) + " · " + kindName(kind));
                    return true;
                } else if (col.equals("day")) {
                    ((TextView) view).setText(DayUtil.pretty(cursor.getString(columnIndex)));
                    return true;
                } else if (col.equals("amount")) {
                    ((TextView) view).setText("+" + cursor.getInt(columnIndex) + " XP");
                    return true;
                }
                return false;
            }
        });
        list.setAdapter(adapter);

        Spinner sp = findViewById(R.id.spFilter);
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                // 새 커서로 바꾸고 이전 커서는 닫는다
                Cursor old = adapter.swapCursor(db.xpCursor(FILTER_KINDS[position]));
                if (old != null) old.close();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    /** 경험치 종류마다 다른 파스텔 원: 물=하늘, 메모=버터, 연속=복숭아, 개화=라일락 */
    private static int kindColor(String kind) {
        if (HabitDbHelper.XP_MEMO.equals(kind)) return R.color.butter;
        if (HabitDbHelper.XP_STREAK.equals(kind)) return R.color.peach;
        if (HabitDbHelper.XP_BLOOM.equals(kind)) return R.color.lilac;
        return R.color.sky;
    }

    static int kindIcon(String kind) {
        if (HabitDbHelper.XP_MEMO.equals(kind)) return R.drawable.ic_edit;
        if (HabitDbHelper.XP_STREAK.equals(kind)) return R.drawable.ic_flame;
        if (HabitDbHelper.XP_BLOOM.equals(kind)) return R.drawable.ic_flower;
        return R.drawable.ic_drop;
    }

    static String kindName(String kind) {
        if (HabitDbHelper.XP_MEMO.equals(kind)) return "메모";
        if (HabitDbHelper.XP_STREAK.equals(kind)) return "7일 연속 보너스";
        if (HabitDbHelper.XP_BLOOM.equals(kind)) return "꽃 피우기";
        return "물 주기";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Cursor c = adapter.getCursor();
        if (c != null) c.close();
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
