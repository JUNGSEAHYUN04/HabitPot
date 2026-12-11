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
 *  - 외곽선은 검정이 아니라 **따뜻한 갈색 한 가지**(LINE), 둥근 이음새. 모든 오브젝트가 같은 선을 쓴다.
 *  - 면은 그라데이션 없이 채도 낮은 파스텔 단색 2톤: 밝은 바탕 + 아래·옆에 한 단계 진한 그늘 덩어리.
 *  - 윗면·가장자리 안쪽에 흰 점선 하이라이트 (gloss).
 *  - 얼굴은 그리지 않는다.
 *  - 나뭇결·잎맥·바느질 같은 잔디테일은 ink 색을 반투명하게.
 *  - 그림자는 아래에 납작한 반투명 갈색 타원 하나.
 */
public final class Toon {
    private Toon() { }

    // ── 선과 그림자 ──
    public static final int LINE = 0xFF5E4535;        // 갈색 외곽선 (검정 금지)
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
    public static final int WOOD = 0xFFD8B590;
    public static final int WOOD_SHADE = 0xFFC29C77;
    public static final int WOOD_LIGHT = 0xFFEBD5B6;

    // ── 파스텔 (채도 낮은 따뜻한 색) ──
    public static final int BUTTER = 0xFFF8DC86;
    public static final int BUTTER_SHADE = 0xFFEEC566;
    public static final int PEACH = 0xFFF9CBAA;
    public static final int PEACH_SHADE = 0xFFEFB48E;
    public static final int PINK = 0xFFF8C6CB;
    public static final int PINK_SHADE = 0xFFEFAAB0;
    public static final int SAGE = 0xFFBDD59E;
    public static final int SAGE_SHADE = 0xFFA9C98A;
    public static final int LEAF = 0xFF9FC474;
    public static final int LEAF_SHADE = 0xFF84AE5C;
    public static final int SKY = 0xFFC2DEEA;
    public static final int SKY_SHADE = 0xFFA5CCDE;
    public static final int LAVENDER = 0xFFD8CBF0;
    public static final int STONE = 0xFFD6D2C8;
    public static final int STONE_SHADE = 0xFFBDB7AA;
    public static final int BLUSH = 0x80FF9FA8;

    private static final DashPathEffect[] dashCache = new DashPathEffect[1];
    private static float dashFor = -1;

    /**
     * 외곽선 색. 참고 그림처럼 모든 오브젝트를 같은 따뜻한 갈색 선 하나로 두른다
     * (면 색마다 선 색을 바꾸지 않는다). 인자는 예전 호출과 맞추려고 남겨 둔다.
     */
    public static int ink(int c) {
        return LINE;
    }

    /** ink 색 반투명 (나뭇결·잎맥 같은 잔디테일) */
    public static int detail(int c, int alpha) {
        return (ink(c) & 0xFFFFFF) | (alpha << 24);
    }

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

    /** 면 색의 진한 톤으로 선 */
    public static void line(Paint p, float width, int fillColor) {
        line(p, width);
        p.setColor(ink(fillColor));
    }

    /** path 를 채우고 같은 색의 진한 톤 선을 두른다 */
    public static void shape(Canvas c, Paint p, Path path, int color, float lw) {
        fill(p, color);
        c.drawPath(path, p);
        line(p, lw, color);
        c.drawPath(path, p);
        fill(p, color);
    }

    public static void roundRect(Canvas c, Paint p, RectF r, float radius, int color, float lw) {
        fill(p, color);
        c.drawRoundRect(r, radius, radius, p);
        line(p, lw, color);
        c.drawRoundRect(r, radius, radius, p);
        fill(p, color);
    }

    public static void oval(Canvas c, Paint p, RectF r, int color, float lw) {
        fill(p, color);
        c.drawOval(r, p);
        line(p, lw, color);
        c.drawOval(r, p);
        fill(p, color);
    }

    public static void circle(Canvas c, Paint p, float cx, float cy, float rad, int color, float lw) {
        fill(p, color);
        c.drawCircle(cx, cy, rad, p);
        line(p, lw, color);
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

    /** 흰 점선 하이라이트 (선의 가운데 80%만) */
    public static void dashLine(Canvas c, Paint p, float x1, float y1, float x2, float y2, float width) {
        gloss(p, width);
        float dx = (x2 - x1) * 0.1f, dy = (y2 - y1) * 0.1f;
        c.drawLine(x1 + dx, y1 + dy, x2 - dx, y2 - dy, p);
        p.setPathEffect(null);
    }

    public static void dashArc(Canvas c, Paint p, RectF r, float start, float sweep, float width) {
        gloss(p, width);
        c.drawArc(r, start + sweep * 0.1f, sweep * 0.8f, false, p);
        p.setPathEffect(null);
    }

    /** 흰 점선 하이라이트 붓: 참고 그림처럼 면 안쪽 가장자리를 따라 끊어진 흰 선 */
    public static void gloss(Paint p, float width) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width * 1.2f);
        p.setColor(0xE6FFFFFF);
        p.setPathEffect(new DashPathEffect(new float[]{width * 1.8f, width * 2.2f}, 0));
    }

    /** 안쪽 그늘 덩어리: clip 된 상태에서 아래·오른쪽을 진하게 */
    public static void shade(Canvas c, Paint p, Path clip, RectF blob, int color) {
        int save = c.save();
        c.clipPath(clip);
        fill(p, color);
        c.drawOval(blob, p);
        c.restoreToCount(save);
    }

    /** 반투명 진한 톤 디테일 선 (나뭇결·잎맥) */
    public static void detailLine(Paint p, float width, int fillColor, int alpha) {
        line(p, width);
        p.setColor(detail(fillColor, alpha));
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
            line(p, lw, petal);
            c.drawCircle(px, py, s * 0.78f, p);
        }
        fill(p, petal);
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 - Math.PI / 2;
            c.drawCircle(cx + (float) Math.cos(a) * s, cy + (float) Math.sin(a) * s, s * 0.78f, p);
        }
        circle(c, p, cx, cy, s * 0.5f, BUTTER, lw * 0.8f);
    }

    /** 라탄 격자: clip 안에 대각선 두 방향 줄을 반투명 갈색으로 */
    public static void lattice(Canvas c, Paint p, Path clip, RectF bounds, float gap, float width) {
        int save = c.save();
        c.clipPath(clip);
        line(p, width);
        p.setColor(0x806E5140);
        float h = bounds.height();
        for (float x = bounds.left - h; x < bounds.right + h; x += gap) {
            c.drawLine(x, bounds.top, x + h, bounds.bottom, p);
            c.drawLine(x + h, bounds.top, x, bounds.bottom, p);
        }
        c.restoreToCount(save);
        fill(p, 0);
    }

    /** 물방울 하나: 꼭지(x,y), 높이 s */
    public static void drop(Canvas c, Paint p, Path path, float x, float y, float s, int color, float lw) {
        path.reset();
        path.moveTo(x, y);
        path.cubicTo(x + s * 0.18f, y + s * 0.3f, x + s * 0.5f, y + s * 0.5f, x + s * 0.5f, y + s * 0.72f);
        path.cubicTo(x + s * 0.5f, y + s * 0.9f, x + s * 0.27f, y + s, x, y + s);
        path.cubicTo(x - s * 0.27f, y + s, x - s * 0.5f, y + s * 0.9f, x - s * 0.5f, y + s * 0.72f);
        path.cubicTo(x - s * 0.5f, y + s * 0.5f, x - s * 0.18f, y + s * 0.3f, x, y);
        path.close();
        shape(c, p, path, color, lw);
        fill(p, 0xE6FFFFFF);
        RectF r = new RectF(x - s * 0.3f, y + s * 0.55f, x - s * 0.14f, y + s * 0.8f);
        c.drawOval(r, p);
        fill(p, 0);
    }

    /** 하트 모양 덩굴잎 (아이비·스킨답서스): 꼭지(x,y)에서 angle 방향(도, 0=위)으로 */
    public static void heartLeaf(Canvas c, Paint p, Path path, float x, float y, float size, float angle, int color, float lw) {
        c.save();
        c.translate(x, y);
        c.rotate(angle);
        float s = size;
        path.reset();
        path.moveTo(0, -s * 0.18f);
        path.cubicTo(-s * 0.35f, -s * 0.05f, -s * 0.62f, -s * 0.45f, -s * 0.42f, -s * 0.72f);
        path.cubicTo(-s * 0.28f, -s * 0.9f, -s * 0.08f, -s * 0.98f, 0, -s * 1.08f);
        path.cubicTo(s * 0.08f, -s * 0.98f, s * 0.28f, -s * 0.9f, s * 0.42f, -s * 0.72f);
        path.cubicTo(s * 0.62f, -s * 0.45f, s * 0.35f, -s * 0.05f, 0, -s * 0.18f);
        path.close();
        shape(c, p, path, color, lw);
        detailLine(p, lw * 0.7f, color, 0x88);
        c.drawLine(0, -s * 0.24f, 0, -s * 0.8f, p);
        fill(p, 0);
        c.restore();
    }

    /** 늘어진 덩굴: (x1,y1)~(x2,y2) 사이를 sag 만큼 처지며 하트잎이 번갈아 달린다 */
    public static void vine(Canvas c, Paint p, Path path, float x1, float y1, float x2, float y2, float sag,
                            float leaf, int count, float lw, int[] flowers) {
        line(p, lw * 0.9f, 0xFF8DB36A);
        path.reset();
        path.moveTo(x1, y1);
        path.quadTo((x1 + x2) / 2f, (y1 + y2) / 2f + sag, x2, y2);
        c.drawPath(path, p);
        int[] greens = {0xFFA9C98A, 0xFF8DB36A, 0xFFB9D49A};
        for (int i = 0; i <= count; i++) {
            float t = i / (float) count;
            float px = (1 - t) * (1 - t) * x1 + 2 * (1 - t) * t * (x1 + x2) / 2f + t * t * x2;
            float py = (1 - t) * (1 - t) * y1 + 2 * (1 - t) * t * ((y1 + y2) / 2f + sag) + t * t * y2;
            float ang = (i % 2 == 0 ? 150 : 210) + (i % 3) * 8;
            float sz = leaf * (0.8f + (i % 3) * 0.15f);
            heartLeaf(c, p, path, px, py, sz, ang, greens[i % greens.length], lw);
            if (flowers != null && i % 3 == 1) flower(c, p, px + leaf * 0.3f, py - leaf * 0.1f, leaf * 0.28f, flowers[(i / 3) % flowers.length], lw * 0.6f);
        }
    }
}
