package kr.co.company.habitpot;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** 날짜 계산 도우미 (java.time, API 26+) */
public final class DayUtil {
    private static final DateTimeFormatter PRETTY =
            DateTimeFormatter.ofPattern("yyyy.MM.dd (E)", Locale.KOREA);
    private static final DateTimeFormatter SHORT =
            DateTimeFormatter.ofPattern("M/d (E)", Locale.KOREA);

    private DayUtil() { }

    public static String today() {
        return LocalDate.now().toString();     // 예: 2026-12-11
    }

    public static LocalDate dateOf(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public static long daysBetween(LocalDate a, LocalDate b) {
        return ChronoUnit.DAYS.between(a, b);
    }

    public static String pretty(String isoDay) {
        return LocalDate.parse(isoDay).format(PRETTY);
    }

    public static String pretty(long millis) {
        return dateOf(millis).format(PRETTY);
    }

    public static String shortDay(String isoDay) {
        return LocalDate.parse(isoDay).format(SHORT);
    }

    /** 오늘 자정까지 남은 시간 "HH:mm:ss" */
    public static String untilMidnight() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime midnight = now.toLocalDate().plusDays(1).atStartOfDay();
        long s = ChronoUnit.SECONDS.between(now, midnight);
        return String.format(Locale.KOREA, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }

    /** 요일 한 글자: 월 화 수 … */
    public static String weekdayLetter(LocalDate d) {
        String[] w = {"월", "화", "수", "목", "금", "토", "일"};
        return w[d.getDayOfWeek().getValue() - 1];
    }

    /** 목표 일수에 대한 한 줄 설명 (SeekBar 옆에 표시) */
    public static String goalComment(int days) {
        if (days < 14) return "가볍게 시작해 보는 미니 화분";
        if (days < 21) return "2주를 넘기면 몸이 기억하기 시작해요";
        if (days < 30) return "21일: 습관이 자리 잡기 시작하는 기간";
        if (days < 66) return "한 달 이상, 제법 단단한 뿌리가 생겨요";
        return "66일: 습관이 자동으로 굴러간다는 연구 결과의 평균";
    }
}
