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
 * xp_log   : 경험치 기록 (v2). 화분을 치워도 쌓은 경험치는 남도록 habits 와 외래키로 묶지 않는다.
 *
 * friends  : 추가한 친구 (v3)
 * inbox    : 친구에게 받은 응원·물방울·콕 찌르기 (v3)
 *
 * v1 → v2 (onUpgrade): habits 에 target_date(꽃 피울 목표일) 열 추가, xp_log 테이블 추가 후
 * 기존 물 주기·개화 기록으로 경험치를 채워 넣는다. 기존 데이터는 지우지 않는다.
 */
public class HabitDbHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "habitpot.db";
    private static final int DATABASE_VERSION = 3;

    // 경험치 종류 (xp_log.kind)
    public static final String XP_WATER = "water";
    public static final String XP_MEMO = "memo";
    public static final String XP_STREAK = "streak";
    public static final String XP_BLOOM = "bloom";
    public static final String XP_FRIEND = "friend";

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
                + "bloomed_at INTEGER DEFAULT 0, "
                + "target_date TEXT);");
        db.execSQL("CREATE TABLE checkins ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "habit_id INTEGER NOT NULL REFERENCES habits(_id) ON DELETE CASCADE, "
                + "day TEXT NOT NULL, "
                + "rating REAL DEFAULT 0, "
                + "memo TEXT, "
                + "UNIQUE(habit_id, day));");
        createXpLog(db);
        createSocial(db);
    }

    private static void createSocial(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE friends ("
                + "code TEXT PRIMARY KEY, "
                + "nickname TEXT NOT NULL, "
                + "added_at INTEGER NOT NULL);");
        db.execSQL("CREATE TABLE inbox ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "remote_id TEXT UNIQUE, "
                + "from_code TEXT, "
                + "from_name TEXT, "
                + "kind TEXT NOT NULL, "
                + "pot_name TEXT, "
                + "message TEXT, "
                + "created_at INTEGER NOT NULL);");
    }

    private static void createXpLog(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE xp_log ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "habit_id INTEGER, "
                + "habit_name TEXT, "
                + "day TEXT NOT NULL, "
                + "kind TEXT NOT NULL, "
                + "amount INTEGER NOT NULL, "
                + "created_at INTEGER NOT NULL);");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE habits ADD COLUMN target_date TEXT");
            createXpLog(db);
            long now = System.currentTimeMillis();
            // 지금까지의 물 주기 → 경험치
            db.execSQL("INSERT INTO xp_log (habit_id, habit_name, day, kind, amount, created_at) "
                    + "SELECT c.habit_id, h.name, c.day, '" + XP_WATER + "', " + Level.XP_WATER + ", " + now
                    + " FROM checkins c JOIN habits h ON h._id = c.habit_id");
            // 이미 핀 꽃 → 경험치
            db.execSQL("INSERT INTO xp_log (habit_id, habit_name, day, kind, amount, created_at) "
                    + "SELECT _id, name, date(bloomed_at / 1000, 'unixepoch', 'localtime'), '" + XP_BLOOM + "', "
                    + Level.XP_BLOOM + ", bloomed_at FROM habits WHERE bloomed_at > 0");
        }
        if (oldVersion < 3) createSocial(db);
    }

    // ───────────── habits ─────────────
    public long insertHabit(Habit h) {
        ContentValues v = new ContentValues();
        v.put("name", h.name);
        v.put("category", h.category);
        v.put("plant_type", h.plantType);
        v.put("goal_days", h.goalDays);
        v.put("created_at", h.createdAt);
        v.put("target_date", h.targetDate);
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

    /** 꽃 피울 목표일 (yyyy-MM-dd). null 이면 지움 */
    public void setTargetDate(long id, String day) {
        ContentValues v = new ContentValues();
        if (day == null) v.putNull("target_date"); else v.put("target_date", day);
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
        getWritableDatabase().execSQL("DELETE FROM xp_log");
        getWritableDatabase().execSQL("DELETE FROM inbox");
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

    /** 오늘 물 준 기록 취소: 오늘 그 화분으로 받은 경험치도 함께 되돌린다 */
    public void cancelToday(long habitId) {
        String[] args = {String.valueOf(habitId), DayUtil.today()};
        getWritableDatabase().delete("checkins", "habit_id = ? AND day = ?", args);
        getWritableDatabase().delete("xp_log", "habit_id = ? AND day = ? AND kind != '" + XP_BLOOM + "'", args);
    }

    // ───────────── xp_log (경험치) ─────────────
    public void addXp(long habitId, String habitName, String kind, int amount) {
        ContentValues v = new ContentValues();
        v.put("habit_id", habitId);
        v.put("habit_name", habitName);
        v.put("day", DayUtil.today());
        v.put("kind", kind);
        v.put("amount", amount);
        v.put("created_at", System.currentTimeMillis());
        getWritableDatabase().insert("xp_log", null, v);
    }

    public int totalXp() {
        Cursor c = getReadableDatabase().rawQuery("SELECT IFNULL(SUM(amount), 0) FROM xp_log", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    /**
     * 성장 기록 화면의 SimpleCursorAdapter 용 커서 (_id 열이 꼭 있어야 한다).
     * kind 가 null 이면 전체.
     */
    public Cursor xpCursor(String kind) {
        String sql = "SELECT _id, habit_name, day, kind, amount FROM xp_log"
                + (kind == null ? "" : " WHERE kind = ?")
                + " ORDER BY day DESC, _id DESC";
        return getReadableDatabase().rawQuery(sql, kind == null ? null : new String[]{kind});
    }

    /** 종류별 경험치 합계 */
    public int xpSum(String kind) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT IFNULL(SUM(amount), 0) FROM xp_log WHERE kind = ?", new String[]{kind});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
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

    // ───────────── friends / inbox (친구) ─────────────
    public void addFriend(String code, String nickname) {
        ContentValues v = new ContentValues();
        v.put("code", code);
        v.put("nickname", nickname);
        v.put("added_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("friends", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void removeFriend(String code) {
        getWritableDatabase().delete("friends", "code = ?", new String[]{code});
    }

    public boolean isFriend(String code) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM friends WHERE code = ?", new String[]{code});
        boolean yes = c.moveToFirst();
        c.close();
        return yes;
    }

    /** [code, nickname] 목록, 최근 추가 순 */
    public List<String[]> getFriends() {
        List<String[]> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT code, nickname FROM friends ORDER BY added_at DESC", null);
        while (c.moveToNext()) list.add(new String[]{c.getString(0), c.getString(1)});
        c.close();
        return list;
    }

    /** 받은 항목 저장. 이미 받은 것(remote_id 중복)이면 false */
    public boolean insertInbox(String remoteId, String fromCode, String fromName, String kind,
                               String potName, String message, long createdAt) {
        ContentValues v = new ContentValues();
        v.put("remote_id", remoteId);
        v.put("from_code", fromCode);
        v.put("from_name", fromName);
        v.put("kind", kind);
        v.put("pot_name", potName);
        v.put("message", message);
        v.put("created_at", createdAt);
        return getWritableDatabase().insertWithOnConflict("inbox", null, v, SQLiteDatabase.CONFLICT_IGNORE) != -1;
    }

    /** 받은 응원 목록 커서 (SimpleCursorAdapter 용) */
    public Cursor inboxCursor() {
        return getReadableDatabase().rawQuery(
                "SELECT _id, from_name, kind, pot_name, message, created_at FROM inbox ORDER BY created_at DESC LIMIT 100",
                null);
    }

    /** 친구에게 응원·물방울을 받았을 때 경험치 */
    public void addFriendXp(String friendName, int amount) {
        addXp(0, friendName, XP_FRIEND, amount);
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
            h.targetDate = c.getString(c.getColumnIndexOrThrow("target_date"));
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
