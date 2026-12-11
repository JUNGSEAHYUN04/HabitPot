package kr.co.company.habitpot;

/**
 * 경험치(XP)와 레벨 계산.
 * - 물 주기 +10, 메모를 남기면 +2, 7일 연속마다 +20, 꽃 피우기 +50, 친구 응원을 받으면 +3
 * - 레벨 L 에서 L+1 로 가려면 60 + 20 × (L - 1) XP 가 필요하다 (60, 80, 100, …)
 * 레벨이 오르면 베란다를 꾸밀 오브젝트가 해금된다 (Decor 참고).
 */
public final class Level {
    public static final int XP_WATER = 10;
    public static final int XP_MEMO = 2;
    public static final int XP_STREAK7 = 20;
    public static final int XP_BLOOM = 50;
    public static final int XP_FRIEND = 3;   // 친구에게 응원·물방울을 받을 때

    private static final String[] TITLES = {
            "씨앗 정원사", "새싹 정원사", "떡잎 정원사", "초보 정원사", "성실한 정원사",
            "부지런한 정원사", "숙련된 정원사", "꽃밭 정원사", "베테랑 정원사", "베란다 마스터"};

    public final int level;      // 1부터
    public final int xp;         // 누적 경험치
    public final int into;       // 이번 레벨에서 쌓은 경험치
    public final int need;       // 다음 레벨까지 필요한 전체 경험치

    private Level(int level, int xp, int into, int need) {
        this.level = level;
        this.xp = xp;
        this.into = into;
        this.need = need;
    }

    public static int needFor(int level) {
        return 60 + 20 * (level - 1);
    }

    public static Level of(int xp) {
        int lv = 1, rest = Math.max(0, xp);
        while (rest >= needFor(lv)) {
            rest -= needFor(lv);
            lv++;
        }
        return new Level(lv, xp, rest, needFor(lv));
    }

    public int remaining() {
        return need - into;
    }

    public String title() {
        return TITLES[Math.min(level, TITLES.length) - 1];
    }
}
