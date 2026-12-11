package kr.co.company.habitpot;

/** 물 주기(습관 실천) 기록 한 건. DB checkins 테이블의 한 행. */
public class CheckIn {
    public long id;
    public long habitId;
    public String day;      // yyyy-MM-dd
    public float rating;    // 오늘의 실천 만족도 (RatingBar)
    public String memo;
}
