package kr.co.company.habitpot;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * "몽글 파스텔" 일러스트 공통 붓. (DESIGN.md 8장)
 * 베란다 장면(VerandaView), 화분(PlantView), 꾸미기 오브젝트(Decor)가 같은 색과 같은 선으로 그려지도록
 * 색 팔레트와 "채우고 → 갈색 선 → 점선 하이라이트" 순서를 여기 한 곳에 모아 둔다.
 *
 * 규칙 요약
 *  - 외곽선은 검정이 아니라 따뜻한 갈색(LINE) 한 가지, 둥근 이음새.
 *  - 면은 그라데이션 없이 단색 2톤: 밝은 바탕 + 아래·옆에 한 단계 진한 그늘.
 *  - 윗면 안쪽에 흰 점선(바느질 느낌) 하이라이트.
 *  - 그림자는 아래에 납작한 반투명 갈색 타원 하나.
 */
public final class Toon {
    private Toon() { }

    // ── 선과 그림자 ──
    public static final int LINE = 0xFF6E5140;        // 갈색 외곽선 (검정 금지)
    public static final int LINE_SOFT = 0xFF9C7B62;   // 안쪽 디테일 선
    public static final int SHADOW = 0x2E8A6A4A;      // 바닥 그림자
    public static final int HILITE = 0xCCFFFFFF;      // 점선 하이라이트

    // ── 바탕 (벽·바닥) ──
    public static final int CREAM = 0xFFFFF6E3;
    public static final int IVORY = 0xFFFBEFD6;
    public static final int TILE = 0xFFF6E7C9;
    public static final int TILE_LINE = 0xFFEEDBB6;
    public static final int WALL = 0xFFEFF2DC;        // 연한 세이지 벽
    public static final int WALL_STRIPE = 0xFFE4EACB;

    // ── 나무 ──
    public static final int WOOD = 0xFFD2A574;
    public static final int WOOD_SHADE = 0xFFB4865A;
    public static final int WOOD_LIGHT = 0xFFE8C99A;

    // ── 파스텔 (채도 낮은 따뜻한 색) ──
    public static final int BUTTER = 0xFFFFDC7E;
    public static final int BUTTER_SHADE = 0xFFF0BE55;
    public static final int PEACH = 0xFFF6B48F;
    public static final int PEACH_SHADE = 0xFFE39570;
    public static final int PINK = 0xFFF5B3B8;
    public static final int PINK_SHADE = 0xFFE7928F;
    public static final int SAGE = 0xFFB9D49A;
    public static final int SAGE_SHADE = 0xFF97BA78;
    public static final int LEAF = 0xFF8DBB6E;
    public static final int LEAF_SHADE = 0xFF6E9C58;
    public static final int SKY = 0xFFBFDDEE;
    public static final int SKY_SHADE = 0xFF9CC5DE;
    public static final int LAVENDER = 0xFFC6B4E6;
    public static final int STONE = 0xFFD6D2C8;
    public static final int STONE_SHADE = 0xFFBDB7AA;
    public static final int BLUSH = 0x80FF9FA8;

    private static final DashPathEffect[] dashCache = new DashPathEffect[1];
    private static float dashFor = -1;

    /** 채우기 */
    public static void fill(Paint p, int color) {
        p.setPathEffect(null);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    /** 갈색 외곽선 붓 */
    public static void line(Paint p, float width) {
        p.setPathEffect(null);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
        p.setColor(LINE);
    }

    /** path 를 채우고 갈색 선을 두른다 */
    public static void shape(Canvas c, Paint p, Path path, int color, float lw) {
        fill(p, color);
        c.drawPath(path, p);
        line(p, lw);
        c.drawPath(path, p);
        fill(p, color);
    }

    public static void roundRect(Canvas c, Paint p, RectF r, float radius, int color, float lw) {
        fill(p, color);
        c.drawRoundRect(r, radius, radius, p);
        line(p, lw);
        c.drawRoundRect(r, radius, radius, p);
        fill(p, color);
    }

    public static void oval(Canvas c, Paint p, RectF r, int color, float lw) {
        fill(p, color);
        c.drawOval(r, p);
        line(p, lw);
        c.drawOval(r, p);
        fill(p, color);
    }

    public static void circle(Canvas c, Paint p, float cx, float cy, float rad, int color, float lw) {
        fill(p, color);
        c.drawCircle(cx, cy, rad, p);
        line(p, lw);
        c.drawCircle(cx, cy, rad, p);
        fill(p, color);
    }

    /** 흰 점선 하이라이트 붓 (윗면 안쪽에 바느질처럼) */
    public static void dash(Paint p, float width) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
        p.setColor(HILITE);
        if (dashFor != width || dashCache[0] == null) {
            dashCache[0] = new DashPathEffect(new float[]{width * 2.2f, width * 2.4f}, 0);
            dashFor = width;
        }
        p.setPathEffect(dashCache[0]);
    }

    public static void dashLine(Canvas c, Paint p, float x1, float y1, float x2, float y2, float width) {
        dash(p, width);
        c.drawLine(x1, y1, x2, y2, p);
        p.setPathEffect(null);
    }

    public static void dashArc(Canvas c, Paint p, RectF r, float start, float sweep, float width) {
        dash(p, width);
        c.drawArc(r, start, sweep, false, p);
        p.setPathEffect(null);
    }

    /** 납작한 바닥 그림자 */
    public static void shadow(Canvas c, Paint p, RectF r) {
        fill(p, SHADOW);
        c.drawOval(r, p);
    }

    /** 볼터치 두 개 */
    public static void blush(Canvas c, Paint p, float lx, float rx, float y, float rw, float rh, RectF r) {
        fill(p, BLUSH);
        r.set(lx - rw, y - rh, lx + rw, y + rh);
        c.drawOval(r, p);
        r.set(rx - rw, y - rh, rx + rw, y + rh);
        c.drawOval(r, p);
    }

    /** 5장 꽃잎 작은 꽃 (장면 장식용) */
    public static void flower(Canvas c, Paint p, float cx, float cy, float s, int petal, float lw) {
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 - Math.PI / 2;
            float px = cx + (float) Math.cos(a) * s, py = cy + (float) Math.sin(a) * s;
            line(p, lw);
            c.drawCircle(px, py, s * 0.78f, p);
        }
        fill(p, petal);
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 - Math.PI / 2;
            c.drawCircle(cx + (float) Math.cos(a) * s, cy + (float) Math.sin(a) * s, s * 0.78f, p);
        }
        circle(c, p, cx, cy, s * 0.5f, BUTTER, lw * 0.8f);
    }
}
