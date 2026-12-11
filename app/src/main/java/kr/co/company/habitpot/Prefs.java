package kr.co.company.habitpot;

import android.content.Context;
import android.content.SharedPreferences;

/** SharedPreferences 키 모음 (12장) */
public final class Prefs {
    public static final String NAME = "habitpot_prefs";
    public static final String NICKNAME = "nickname";
    public static final String REMINDER_ON = "reminder_on";
    public static final String REMINDER_HOUR = "reminder_hour";
    public static final String REMINDER_MINUTE = "reminder_minute";
    public static final String DEFAULT_GOAL = "default_goal";
    /** 꾸미기 화면을 마지막으로 열었을 때의 레벨 (새 오브젝트 알림 점 표시용) */
    public static final String SEEN_LEVEL = "seen_level";

    private Prefs() { }

    public static SharedPreferences get(Context ctx) {
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String nickname(Context ctx) {
        String n = get(ctx).getString(NICKNAME, "").trim();
        return n.isEmpty() ? "나" : n;
    }
}
