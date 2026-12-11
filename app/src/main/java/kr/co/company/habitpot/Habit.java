package kr.co.company.habitpot;

import java.time.LocalDate;

/**
 * 습관(화분) 하나. DB habits 테이블의 한 행 + 체크 기록에서 계산한 통계.
 */
public class Habit {
    public long id;
    public String name;
    public String category;
    public int plantType;      // 0 해바라기, 1 튤립, 2 벚꽃, 3 장미, 4 라벤더
    public int goalDays;       // 꽃이 피기까지 필요한 물 주기 횟수
    public long createdAt;
    public long bloomedAt;     // 0 이면 아직 자라는 중
    public String targetDate;  // 꽃 피울 목표일 yyyy-MM-dd (없으면 null) — DatePickerDialog 로 정함

    // ── checkins 테이블에서 계산되는 값 ──
    public int total;          // 지금까지 물 준 횟수
    public int streak;         // 현재 연속 일수
    public int bestStreak;     // 최고 연속 일수
    public String lastDay;     // 마지막으로 물 준 날 (yyyy-MM-dd), 없으면 null
    public boolean checkedToday;
    public float avgRating;

    public boolean isBloomed() {
        return bloomedAt > 0;
    }

    /** 성장도 0.0 ~ 1.0 */
    public float growth() {
        if (goalDays <= 0) return 0f;
        return Math.min(1f, (float) total / goalDays);
    }

    /** 마지막으로 물 준 뒤(없으면 심은 뒤) 며칠이 지났는가 */
    public long daysSinceWater() {
        LocalDate today = LocalDate.now();
        LocalDate base = lastDay != null ? LocalDate.parse(lastDay) : DayUtil.dateOf(createdAt);
        return DayUtil.daysBetween(base, today);
    }

    /**
     * 화분 상태: 오늘 물을 줬거나 하루만 비었으면 건강,
     * 이틀째 못 받으면 목마름, 사흘 이상이면 시듦. 꽃이 핀 화분은 항상 건강.
     */
    public int health() {
        if (isBloomed() || checkedToday) return PlantView.HEALTH_OK;
        long d = daysSinceWater();
        if (lastDay == null && d <= 1) return PlantView.HEALTH_OK;
        if (d <= 1) return PlantView.HEALTH_OK;
        if (d == 2) return PlantView.HEALTH_THIRSTY;
        return PlantView.HEALTH_WILTED;
    }

    public String healthText() {
        if (isBloomed()) return "꽃이 피었어요";
        if (checkedToday) return "오늘 물을 마셨어요";
        switch (health()) {
            case PlantView.HEALTH_THIRSTY: return "목말라요! 오늘 꼭 물을 주세요";
            case PlantView.HEALTH_WILTED: return "시들었어요… 물을 주면 다시 살아나요";
            default: return "오늘 물 줄 차례예요";
        }
    }

    public int remainingDays() {
        return Math.max(0, goalDays - total);
    }

    /** 목표일까지 남은 날 수 (목표일이 없으면 Long.MIN_VALUE) */
    public long daysToTarget() {
        if (targetDate == null) return Long.MIN_VALUE;
        return DayUtil.daysBetween(LocalDate.now(), LocalDate.parse(targetDate));
    }

    /** "D-12", "D-DAY", "D+3" */
    public String dDayText() {
        long d = daysToTarget();
        if (d == Long.MIN_VALUE) return null;
        if (d == 0) return "D-DAY";
        return d > 0 ? "D-" + d : "D+" + (-d);
    }
}
