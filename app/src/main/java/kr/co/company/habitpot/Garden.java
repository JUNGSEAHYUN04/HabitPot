package kr.co.company.habitpot;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.util.List;

/**
 * 물 주기 → 경험치 → 레벨 업 → 오브젝트 해금 흐름을 한 곳에서 처리한다.
 * 상세 화면의 물 주기와 베란다의 "한꺼번에 물 주기"(컨텍스트 액션 모드)가 함께 쓴다.
 */
public final class Garden {
    private Garden() { }

    /** 물 주기 결과 */
    public static class Result {
        public boolean watered;      // false 면 오늘 이미 줬음
        public boolean bloomed;      // 이번에 꽃이 폈는가
        public int xpGained;
        public int levelBefore, levelAfter;
        public Habit habit;          // 물 준 뒤 다시 읽은 화분

        public boolean leveledUp() {
            return levelAfter > levelBefore;
        }
    }

    public static Result water(Context ctx, long habitId, float rating, String memo) {
        HabitDbHelper db = HabitDbHelper.getInstance(ctx);
        Result r = new Result();
        r.levelBefore = Level.of(db.totalXp()).level;
        r.levelAfter = r.levelBefore;
        if (db.water(habitId, rating, memo) == -1) return r;
        r.watered = true;

        Habit h = db.getHabit(habitId);
        db.addXp(h.id, h.name, HabitDbHelper.XP_WATER, Level.XP_WATER);
        r.xpGained += Level.XP_WATER;
        if (memo != null && !memo.isEmpty()) {
            db.addXp(h.id, h.name, HabitDbHelper.XP_MEMO, Level.XP_MEMO);
            r.xpGained += Level.XP_MEMO;
        }
        if (h.streak > 0 && h.streak % 7 == 0) {
            db.addXp(h.id, h.name, HabitDbHelper.XP_STREAK, Level.XP_STREAK7);
            r.xpGained += Level.XP_STREAK7;
        }
        if (!h.isBloomed() && h.total >= h.goalDays) {
            db.setBloomed(h.id, System.currentTimeMillis());
            db.addXp(h.id, h.name, HabitDbHelper.XP_BLOOM, Level.XP_BLOOM);
            r.xpGained += Level.XP_BLOOM;
            r.bloomed = true;
        }
        r.habit = db.getHabit(habitId);
        r.levelAfter = Level.of(db.totalXp()).level;
        return r;
    }

    /** 레벨 업 축하 대화상자: 새로 해금된 오브젝트를 보여주고 꾸미기 화면으로 안내 (커스텀 대화상자, 5장) */
    public static void showLevelUp(final Activity activity, int before, int after) {
        View v = LayoutInflater.from(activity).inflate(R.layout.dialog_level_up, null);
        Level lv = Level.of(HabitDbHelper.getInstance(activity).totalXp());
        ((TextView) v.findViewById(R.id.tvLevelUpTitle)).setText("Lv." + after + " " + lv.title());

        List<Decor> unlocked = Decor.unlockedBetween(before, after);
        DecorView icon = v.findViewById(R.id.decorNew);
        TextView desc = v.findViewById(R.id.tvLevelUpDesc);
        if (unlocked.isEmpty()) {
            icon.setVisibility(View.GONE);
            desc.setText("다음 레벨에서 새 오브젝트가 기다리고 있어요.");
        } else {
            icon.setDecor(unlocked.get(0));
            StringBuilder sb = new StringBuilder();
            for (Decor d : unlocked) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(d.name);
            }
            desc.setText("새 오브젝트 「" + sb + "」을(를) 베란다에 놓을 수 있어요!");
        }

        AlertDialog.Builder b = new AlertDialog.Builder(activity).setView(v)
                .setNegativeButton("나중에", null);
        if (!unlocked.isEmpty()) {
            b.setPositiveButton("꾸미러 가기", (d, w) ->
                    activity.startActivity(new Intent(activity, DecorateActivity.class)));
        }
        b.show();
    }
}
