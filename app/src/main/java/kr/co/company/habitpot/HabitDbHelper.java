package kr.co.company.habitpot;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * SQLite 데이터베이스 (12장).
 * habits   : 습관(화분) 정보
 * checkins : 날짜별 물 주기 기록 (habit_id + day 가 중복되지 않도록 UNIQUE)
 */
public class HabitDbHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "habitpot.db";
    private static final int DATABASE_VERSION = 1;

    private static HabitDbHelper instance;

    public static synchronized HabitDbHelper getInstance(Context context) {
        if (instance == null) instance = new HabitDbHelper(context.getApplicationContext());
        return instance;
    }

    private HabitDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);   // 화분 삭제 시 기록도 함께 삭제
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE habits ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "category TEXT, "
                + "plant_type INTEGER DEFAULT 0, "
                + "goal_days INTEGER NOT NULL, "
                + "created_at INTEGER NOT NULL, "
                + "bloomed_at INTEGER DEFAULT 0);");
        db.execSQL("CREATE TABLE checkins ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "habit_id INTEGER NOT NULL REFERENCES habits(_id) ON DELETE CASCADE, "
                + "day TEXT NOT NULL, "
                + "rating REAL DEFAULT 0, "
                + "memo TEXT, "
                + "UNIQUE(habit_id, day));");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS checkins");
        db.execSQL("DROP TABLE IF EXISTS habits");
        onCreate(db);
    }

    // ───────────── habits ─────────────
    public long insertHabit(Habit h) {
        ContentValues v = new ContentValues();
        v.put("name", h.name);
        v.put("category", h.category);
        v.put("plant_type", h.plantType);
        v.put("goal_days", h.goalDays);
        v.put("created_at", h.createdAt);
        h.id = getWritableDatabase().insert("habits", null, v);
        return h.id;
    }

    /** 자라는 중인 화분 (베란다) */
    public List<Habit> getGrowing() {
        return queryHabits("SELECT * FROM habits WHERE bloomed_at = 0 ORDER BY created_at ASC", null);
    }

    /** 꽃이 핀 화분 (온실): 최근에 핀 순 */
    public List<Habit> getBloomed() {
        return queryHabits("SELECT * FROM habits WHERE bloomed_at > 0 ORDER BY bloomed_at DESC", null);
    }

    public Habit getHabit(long id) {
        List<Habit> list = queryHabits("SELECT * FROM habits WHERE _id = ?", new String[]{String.valueOf(id)});
        return list.isEmpty() ? null : list.get(0);
    }

    public void rename(long id, String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        getWritableDatabase().update("habits", v, "_id = ?", new String[]{String.valueOf(id)});
    }

    public void setBloomed(long id, long time) {
        ContentValues v = new ContentValues();
        v.put("bloomed_at", time);
        getWritableDatabase().update("habits", v, "_id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteHabit(long id) {
        getWritableDatabase().delete("habits", "_id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteAll() {
        getWritableDatabase().execSQL("DELETE FROM checkins");
        getWritableDatabase().execSQL("DELETE FROM habits");
    }

    // ───────────── checkins ─────────────
    /** 오늘 물 주기. 이미 줬으면 -1 */
    public long water(long habitId, float rating, String memo) {
        ContentValues v = new ContentValues();
        v.put("habit_id", habitId);
        v.put("day", DayUtil.today());
        v.put("rating", rating);
        v.put("memo", memo);
        return getWritableDatabase().insertWithOnConflict("checkins", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void cancelToday(long habitId) {
        getWritableDatabase().delete("checkins", "habit_id = ? AND day = ?",
                new String[]{String.valueOf(habitId), DayUtil.today()});
    }

    public List<CheckIn> getCheckIns(long habitId) {
        List<CheckIn> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id, day, rating, memo FROM checkins WHERE habit_id = ? ORDER BY day DESC",
                new String[]{String.valueOf(habitId)});
        while (c.moveToNext()) {
            CheckIn ci = new CheckIn();
            ci.id = c.getLong(0);
            ci.habitId = habitId;
            ci.day = c.getString(1);
            ci.rating = c.getFloat(2);
            ci.memo = c.getString(3);
            list.add(ci);
        }
        c.close();
        return list;
    }

    /** 오늘 아직 물을 못 받은 (자라는 중인) 화분 수 — 알림에서 사용 */
    public int countThirstyToday() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM habits h WHERE h.bloomed_at = 0 AND NOT EXISTS "
                        + "(SELECT 1 FROM checkins c WHERE c.habit_id = h._id AND c.day = ?)",
                new String[]{DayUtil.today()});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    // ───────────── 내부 ─────────────
    private List<Habit> queryHabits(String sql, String[] args) {
        List<Habit> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        while (c.moveToNext()) {
            Habit h = new Habit();
            h.id = c.getLong(c.getColumnIndexOrThrow("_id"));
            h.name = c.getString(c.getColumnIndexOrThrow("name"));
            h.category = c.getString(c.getColumnIndexOrThrow("category"));
            h.plantType = c.getInt(c.getColumnIndexOrThrow("plant_type"));
            h.goalDays = c.getInt(c.getColumnIndexOrThrow("goal_days"));
            h.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
            h.bloomedAt = c.getLong(c.getColumnIndexOrThrow("bloomed_at"));
            list.add(h);
        }
        c.close();
        for (Habit h : list) fillStats(h);
        return list;
    }

    /** 체크 기록으로 누적 횟수·연속 일수·평균 만족도 계산 */
    private void fillStats(Habit h) {
        Set<String> days = new HashSet<>();
        float ratingSum = 0;
        int rated = 0;
        String last = null;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT day, rating FROM checkins WHERE habit_id = ? ORDER BY day DESC",
                new String[]{String.valueOf(h.id)});
        while (c.moveToNext()) {
            String day = c.getString(0);
            if (last == null) last = day;
            days.add(day);
            float r = c.getFloat(1);
            if (r > 0) { ratingSum += r; rated++; }
        }
        c.close();

        h.total = days.size();
        h.lastDay = last;
        h.avgRating = rated > 0 ? ratingSum / rated : 0f;
        h.checkedToday = days.contains(DayUtil.today());

        // 현재 연속: 오늘(또는 어제)부터 거꾸로 세기
        LocalDate d = LocalDate.now();
        if (!h.checkedToday) d = d.minusDays(1);
        int streak = 0;
        while (days.contains(d.toString())) {
            streak++;
            d = d.minusDays(1);
        }
        h.streak = streak;

        // 최고 연속
        int best = 0;
        for (String day : days) {
            LocalDate start = LocalDate.parse(day);
            if (days.contains(start.minusDays(1).toString())) continue;   // 연속 구간의 시작만
            int run = 0;
            while (days.contains(start.plusDays(run).toString())) run++;
            best = Math.max(best, run);
        }
        h.bestStreak = best;
    }
}
