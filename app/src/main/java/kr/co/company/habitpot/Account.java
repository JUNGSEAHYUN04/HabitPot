package kr.co.company.habitpot;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;

/**
 * 별명 계정 (12장 SharedPreferences).
 * - 처음 실행할 때 별명을 정하면 계정이 만들어진다. 비밀번호 없이 별명 + 친구 코드로 구분한다.
 * - 친구 코드: 헷갈리는 글자(0/O, 1/I)를 뺀 6자리. 친구에게 알려 주면 서로 추가할 수 있다.
 */
public final class Account {
    private static final String KEY_CODE = "friend_code";
    private static final String KEY_CREATED = "account_created_at";
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private Account() { }

    public static boolean exists(Context ctx) {
        return !Prefs.get(ctx).getString(Prefs.NICKNAME, "").trim().isEmpty();
    }

    public static String nickname(Context ctx) {
        String n = Prefs.get(ctx).getString(Prefs.NICKNAME, "").trim();
        return n.isEmpty() ? "나" : n;
    }

    /** 별명 규칙: 2~10자, 공백만으로는 안 됨 */
    public static String validate(String nickname) {
        String n = nickname == null ? "" : nickname.trim();
        if (n.length() < 2) return "별명은 두 글자 이상이어야 해요";
        if (n.length() > 10) return "별명은 열 글자까지 쓸 수 있어요";
        return null;
    }

    public static void create(Context ctx, String nickname) {
        SharedPreferences.Editor e = Prefs.get(ctx).edit()
                .putString(Prefs.NICKNAME, nickname.trim())
                .putLong(KEY_CREATED, System.currentTimeMillis());
        if (Prefs.get(ctx).getString(KEY_CODE, null) == null) e.putString(KEY_CODE, newCode());
        e.apply();
    }

    public static String friendCode(Context ctx) {
        String code = Prefs.get(ctx).getString(KEY_CODE, null);
        if (code == null) {
            code = newCode();
            Prefs.get(ctx).edit().putString(KEY_CODE, code).apply();
        }
        return code;
    }

    static String newCode() {
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) sb.append(CODE_CHARS.charAt(r.nextInt(CODE_CHARS.length())));
        return sb.toString();
    }
}
