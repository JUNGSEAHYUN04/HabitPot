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

    private Prefs() { }

    public static SharedPreferences get(Context ctx) {
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String nickname(Context ctx) {
        String n = get(ctx).getString(NICKNAME, "").trim();
        return n.isEmpty() ? "나" : n;
    }
}
