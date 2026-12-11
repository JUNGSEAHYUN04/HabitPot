package kr.co.company.habitpot;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 친구 기능 저장소.
 * - 내 베란다(화분·꾸미기·레벨)를 Firestore users/{친구코드} 에 올리고, 친구 베란다를 읽어 온다.
 * - 친구에게 보내는 응원·물방울·콕 찌르기는 users/{친구코드}/inbox 에 쌓이고,
 *   받는 쪽이 앱을 열면 내려받아 로컬 DB(inbox)에 저장하고 경험치를 받는다.
 * - 네트워크는 작업 스레드(ExecutorService)에서, 결과는 Handler 로 메인 스레드에 돌려준다 (11장).
 */
public final class FriendStore {
    public static final String KIND_WATER = "water";     // 친구 화분에 응원 물방울
    public static final String KIND_CHEER = "cheer";     // 응원 한마디
    public static final String KIND_NUDGE = "nudge";     // 콕 찌르기 (물 줄 때가 됐어요)
    public static final String KIND_FRIEND = "friend";   // 나를 친구로 추가했어요

    /** 결과 콜백: 메인 스레드에서 불린다. error 가 null 이면 성공 */
    public interface Callback<T> {
        void onResult(T result, String error);
    }

    /** 친구 베란다 한 장면 */
    public static class FriendVeranda {
        public String code, nickname;
        public int xp;
        public final List<Habit> pots = new ArrayList<>();
        public final List<Decor> decor = new ArrayList<>();
        public long updatedAt;

        public Level level() {
            return Level.of(xp);
        }
    }

    private static FriendStore instance;
    private final Context ctx;
    private final FirebaseRest rest;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public static synchronized FriendStore get(Context ctx) {
        if (instance == null) instance = new FriendStore(ctx.getApplicationContext());
        return instance;
    }

    private FriendStore(Context ctx) {
        this.ctx = ctx;
        this.rest = new FirebaseRest(ctx);
    }

    public static boolean isEnabled() {
        return FirebaseRest.isConfigured();
    }

    private interface Job<T> {
        T run() throws Exception;
    }

    private <T> void runAsync(final Job<T> job, final Callback<T> cb) {
        if (!isEnabled()) {
            if (cb != null) main.post(() -> cb.onResult(null, "친구 기능이 아직 설정되지 않았어요"));
            return;
        }
        worker.execute(() -> {
            T result = null;
            String error = null;
            try {
                result = job.run();
            } catch (IOException e) {
                error = "인터넷 연결을 확인해 주세요";
            } catch (Exception e) {
                error = e.getMessage() != null ? e.getMessage() : "알 수 없는 오류";
            }
            final T r = result;
            final String err = error;
            if (cb != null) main.post(() -> cb.onResult(r, err));
        });
    }

    // ───────────── 내 베란다 올리기 ─────────────
    /** 지금 내 베란다를 친구들이 볼 수 있게 올린다 (실패해도 조용히 넘어간다) */
    public void publishMyVeranda() {
        if (!isEnabled() || !Account.exists(ctx)) return;
        final JSONObject data;
        try {
            data = snapshot();
        } catch (JSONException e) {
            return;
        }
        runAsync(() -> {
            data.put("uid", rest.uid());
            rest.setDoc("users/" + Account.friendCode(ctx), data);
            return Boolean.TRUE;
        }, null);
    }

    private JSONObject snapshot() throws JSONException {
        HabitDbHelper db = HabitDbHelper.getInstance(ctx);
        JSONArray pots = new JSONArray();
        for (Habit h : db.getGrowing()) {
            pots.put(new JSONObject()
                    .put("id", h.id)
                    .put("name", h.name)
                    .put("plantType", h.plantType)
                    .put("goalDays", h.goalDays)
                    .put("total", h.total)
                    .put("lastDay", h.lastDay == null ? "" : h.lastDay)
                    .put("createdAt", h.createdAt)
                    .put("today", DayUtil.today())
                    .put("checkedToday", h.checkedToday));
        }
        JSONArray decor = new JSONArray();
        for (String slot : Decor.SLOTS) {
            Decor d = Decor.placed(ctx, slot);
            if (d != null) decor.put(d.id);
        }
        return new JSONObject()
                .put("code", Account.friendCode(ctx))
                .put("nickname", Account.nickname(ctx))
                .put("xp", db.totalXp())
                .put("bloomed", db.getBloomed().size())
                .put("pots", pots)
                .put("decor", decor)
                .put("updatedAt", System.currentTimeMillis());
    }

    // ───────────── 친구 찾기 / 베란다 읽기 ─────────────
    public void addFriend(final String rawCode, final Callback<FriendVeranda> cb) {
        final String code = rawCode.trim().toUpperCase();
        if (code.equals(Account.friendCode(ctx))) {
            main.post(() -> cb.onResult(null, "내 코드예요. 친구의 코드를 넣어 주세요"));
            return;
        }
        runAsync(() -> {
            JSONObject doc = rest.getDoc("users/" + code);
            if (doc == null) throw new Exception("그 코드의 친구를 찾지 못했어요");
            FriendVeranda v = parse(doc);
            HabitDbHelper.getInstance(ctx).addFriend(v.code, v.nickname);
            // 상대에게 "친구로 추가했어요" 알림 (상대도 나를 추가할 수 있게)
            rest.addDoc("users/" + code + "/inbox", message(KIND_FRIEND, "", ""));
            return v;
        }, cb);
    }

    public void loadVeranda(final String code, final Callback<FriendVeranda> cb) {
        runAsync(() -> {
            JSONObject doc = rest.getDoc("users/" + code);
            if (doc == null) throw new Exception("친구 베란다를 찾지 못했어요");
            FriendVeranda v = parse(doc);
            HabitDbHelper.getInstance(ctx).addFriend(v.code, v.nickname);   // 별명이 바뀌었으면 갱신
            return v;
        }, cb);
    }

    private FriendVeranda parse(JSONObject doc) throws JSONException {
        FriendVeranda v = new FriendVeranda();
        v.code = doc.optString("code");
        v.nickname = doc.optString("nickname", "친구");
        v.xp = doc.optInt("xp");
        v.updatedAt = doc.optLong("updatedAt");
        JSONArray pots = doc.optJSONArray("pots");
        String today = DayUtil.today();
        if (pots != null) {
            for (int i = 0; i < pots.length(); i++) {
                JSONObject p = pots.getJSONObject(i);
                Habit h = new Habit();
                h.id = p.optLong("id");
                h.name = p.optString("name");
                h.plantType = p.optInt("plantType");
                h.goalDays = p.optInt("goalDays", 21);
                h.total = p.optInt("total");
                String last = p.optString("lastDay", "");
                h.lastDay = last.isEmpty() ? null : last;
                h.createdAt = p.optLong("createdAt");
                // 올린 날이 오늘일 때만 "오늘 물 줌"을 믿는다
                h.checkedToday = today.equals(p.optString("today")) && p.optBoolean("checkedToday");
                if (!h.checkedToday && today.equals(h.lastDay)) h.checkedToday = true;
                v.pots.add(h);
            }
        }
        JSONArray decor = doc.optJSONArray("decor");
        if (decor != null) {
            for (int i = 0; i < decor.length(); i++) {
                Decor d = Decor.byId(decor.optString(i));
                if (d != null) v.decor.add(d);
            }
        }
        return v;
    }

    // ───────────── 상호작용 보내기 ─────────────
    public void send(final String toCode, final String kind, final String potName, final String text,
                     final Callback<Boolean> cb) {
        runAsync(() -> {
            rest.addDoc("users/" + toCode + "/inbox", message(kind, potName, text));
            return Boolean.TRUE;
        }, cb);
    }

    private JSONObject message(String kind, String potName, String text) throws JSONException {
        return new JSONObject()
                .put("fromCode", Account.friendCode(ctx))
                .put("fromName", Account.nickname(ctx))
                .put("kind", kind)
                .put("potName", potName == null ? "" : potName)
                .put("message", text == null ? "" : text)
                .put("createdAt", System.currentTimeMillis());
    }

    /** 오늘 이 친구의 이 화분에 이미 물방울을 보냈는가 (하루 한 번) */
    public boolean sentWaterToday(String code, long potId) {
        return Prefs.get(ctx).getBoolean(waterKey(code, potId), false);
    }

    public void markWaterSent(String code, long potId) {
        Prefs.get(ctx).edit().putBoolean(waterKey(code, potId), true).apply();
    }

    private static String waterKey(String code, long potId) {
        return "sent_water_" + code + "_" + potId + "_" + DayUtil.today();
    }

    // ───────────── 받은 것 내려받기 ─────────────
    /** 새로 받은 항목 수를 돌려준다. 응원·물방울은 하나당 경험치 +3 */
    public void syncInbox(final Callback<Integer> cb) {
        runAsync(() -> {
            String my = Account.friendCode(ctx);
            HabitDbHelper db = HabitDbHelper.getInstance(ctx);
            int fresh = 0;
            for (JSONObject m : rest.listDocs("users/" + my + "/inbox", "createdAt", 50)) {
                String id = m.optString("_id");
                String kind = m.optString("kind");
                String from = m.optString("fromName", "친구");
                boolean isNew = db.insertInbox(id, m.optString("fromCode"), from, kind,
                        m.optString("potName"), m.optString("message"), m.optLong("createdAt"));
                if (isNew) {
                    fresh++;
                    if (KIND_WATER.equals(kind) || KIND_CHEER.equals(kind)) db.addFriendXp(from, Level.XP_FRIEND);
                }
                rest.deleteDoc("users/" + my + "/inbox/" + id);   // 받았으면 서버에서는 지운다
            }
            return fresh;
        }, cb);
    }

    /** 받은 항목 한 줄 설명 */
    public static String describe(String kind, String from, String pot, String message) {
        switch (kind) {
            case KIND_WATER: return from + "님이 「" + pot + "」 화분에 응원 물방울을 줬어요";
            case KIND_NUDGE: return from + "님이 「" + pot + "」 화분이 목마르대요";
            case KIND_FRIEND: return from + "님이 나를 친구로 추가했어요";
            default: return from + "님의 응원: " + message;
        }
    }
}
