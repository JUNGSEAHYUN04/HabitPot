package kr.co.company.habitpot;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;

/**
 * "몽글 파스텔" 일러스트 공통 붓. (DESIGN.md 8장)
 * 베란다 장면(VerandaView), 화분(PlantView), 꾸미기 오브젝트(Decor)가 같은 색과 같은 선으로 그려지도록
 * 색 팔레트와 "채우고 → 갈색 선 → 점선 하이라이트" 순서를 여기 한 곳에 모아 둔다.
 *
 * 규칙 요약
 *  - 외곽선은 검정이 아니라 **그 면 색의 진한 톤**(ink), 가늘고 둥근 이음새. 색 없는 선은 따뜻한 갈색(LINE).
 *  - 면은 그라데이션 없이 단색 2톤: 밝은 바탕 + 아래·옆에 한 단계 진한 그늘 덩어리.
 *  - 위·왼쪽에 짧고 둥근 흰 하이라이트 획 (gloss).
 *  - 나뭇결·잎맥·바느질 같은 잔디테일은 ink 색을 반투명하게.
 *  - 그림자는 아래에 납작한 반투명 갈색 타원 하나.
 */
public final class Toon {
    private Toon() { }

    // ── 선과 그림자 ──
    public static final int LINE = 0xFF8A6F60;        // 갈색 외곽선 (검정 금지)
    public static final int LINE_SOFT = 0xFF9C7B62;   // 안쪽 디테일 선
    public static final int SHADOW = 0x2E8A6A4A;      // 바닥 그림자
    public static final int HILITE = 0xF2FFFFFF;      // 점선 하이라이트

    // ── 바탕 (벽·바닥) ──
    public static final int CREAM = 0xFFFFF6E3;
    public static final int IVORY = 0xFFFBEFD6;
    public static final int TILE = 0xFFF6E7C9;
    public static final int TILE_LINE = 0xFFEEDBB6;
    public static final int WALL = 0xFFEFF2DC;        // 연한 세이지 벽
    public static final int WALL_STRIPE = 0xFFE4EACB;

    // ── 나무 ──
    public static final int WOOD = 0xFFE2C9AE;
    public static final int WOOD_SHADE = 0xFFCDB091;
    public static final int WOOD_LIGHT = 0xFFF0E0CC;

    // ── 파스텔 (채도 낮은 따뜻한 색) ──
    public static final int BUTTER = 0xFFFCE3A0;
    public static final int BUTTER_SHADE = 0xFFF0BE55;
    public static final int PEACH = 0xFFF8CDB4;
    public static final int PEACH_SHADE = 0xFFE39570;
    public static final int PINK = 0xFFF9CDD3;
    public static final int PINK_SHADE = 0xFFE7928F;
    public static final int SAGE = 0xFFC6E0A8;
    public static final int SAGE_SHADE = 0xFF97BA78;
    public static final int LEAF = 0xFFB4D490;
    public static final int LEAF_SHADE = 0xFF6E9C58;
    public static final int SKY = 0xFFCDE6F5;
    public static final int SKY_SHADE = 0xFF9CC5DE;
    public static final int LAVENDER = 0xFFE1D5F5;
    public static final int STONE = 0xFFD6D2C8;
    public static final int STONE_SHADE = 0xFFBDB7AA;
    public static final int BLUSH = 0x80FF9FA8;

    private static final DashPathEffect[] dashCache = new DashPathEffect[1];
    private static float dashFor = -1;

    /** 면 색의 진한 톤: 외곽선·디테일용 (밝기 58%, 따뜻한 갈색 쪽으로 살짝) */
    public static int ink(int c) {
        return LINE;   // 레퍼런스: 모든 오브제가 같은 진갈색 한 가지 선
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
        p.setColor(pastel(color));
    }

    /** 아주 여린 파스텔: 모든 면 색을 크림색(#FFFBF3) 쪽으로 30% 섞는다 (흰색·반투명은 그대로) */
    public static int pastel(int c) {
        int a = (c >>> 24) & 255;
        if (a != 255) return c;
        float t = 0.30f;
        int r = (int) (((c >> 16) & 255) * (1 - t) + 0xFF * t);
        int g = (int) (((c >> 8) & 255) * (1 - t) + 0xFB * t);
        int bl = (int) ((c & 255) * (1 - t) + 0xF3 * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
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

    // ───────────── 손그림 선 ─────────────
    // 레퍼런스처럼 선이 자로 잰 듯 반듯하지 않고 살짝 흔들리며, 군데군데 짧게 끊겨 있다.
    // MODE_OUTLINE → MODE_FILL 두 번 그리면 겹친 조각들의 안쪽 선은 덮이고 바깥 실루엣 선만 남는다 (식물 잎마다 선 없음).
    public static final int MODE_BOTH = 0, MODE_OUTLINE = 1, MODE_FILL = 2;
    public static int mode = MODE_BOTH;

    private static final PathMeasure PM = new PathMeasure();
    private static final Path WOB = new Path(), GAP = new Path(), TMP = new Path();
    private static final float[] POS = new float[2], TAN = new float[2];

    private static float noise(float d, float seed) {
        return (float) (0.6 * Math.sin(d + seed) + 0.4 * Math.sin(d * 2.3 + seed * 1.7));
    }

    /** src 를 손으로 그린 듯 흔들리게 dst 에 다시 만든다. gaps 면 윤곽마다 1~2군데 짧게 끊는다 */
    /** true 면 흔들림·끊김 없이 반듯한 선 (화분처럼 깔끔해야 하는 것) */
    public static boolean clean = false;

    public static void handDrawn(Path src, Path dst, float lw, boolean gaps) {
        if (clean) { dst.set(src); return; }
        dst.reset();
        PM.setPath(src, false);
        float amp = lw * 0.16f, wave = lw * 7f, step = Math.max(0.5f, lw * 0.9f);
        do {
            float len = PM.getLength();
            if (len <= 0) continue;
            boolean closed = PM.isClosed();
            PM.getPosTan(0, POS, TAN);
            float seed = (POS[0] * 0.37f + POS[1] * 0.71f) % 6.28f;
            int nGap = !gaps ? 0 : len > lw * 45 ? 2 : len > lw * 14 ? 1 : 0;
            float g1 = len * (0.28f + 0.2f * (float) Math.abs(Math.sin(seed))), g2 = len * (0.68f + 0.15f * (float) Math.abs(Math.cos(seed)));
            float gl = lw * (1.1f + 0.5f * (float) Math.abs(Math.sin(seed * 3)));
            int n = Math.max(6, (int) (len / step));
            boolean pen = false;
            for (int i = 0; i <= n; i++) {
                float d = len * i / n;
                boolean inGap = (nGap >= 1 && d > g1 && d < g1 + gl) || (nGap >= 2 && d > g2 && d < g2 + gl);
                if (inGap) { pen = false; continue; }
                PM.getPosTan(closed && i == n ? 0 : d, POS, TAN);
                float t = closed && i == n ? 0 : d;
                float off = amp * noise(t / wave * 6.28f / 3f, seed);
                float x = POS[0] - TAN[1] * off, y = POS[1] + TAN[0] * off;
                if (!pen) { dst.moveTo(x, y); pen = true; } else dst.lineTo(x, y);
            }
            if (closed && nGap == 0) dst.close();
        } while (PM.nextContour());
    }

    /** 흔들리는 채우기 */
    public static void fillPath(Canvas c, Paint p, Path path, int color, float lw) {
        handDrawn(path, WOB, lw, false);
        fill(p, color);
        c.drawPath(WOB, p);
    }

    /** 흔들리고 끊긴 선. 실루엣 모드에서는 두 배 굵기로 (안쪽 절반은 채우기가 덮는다) */
    public static void outlinePath(Canvas c, Paint p, Path path, float lw) {
        handDrawn(path, GAP, lw, true);
        line(p, mode == MODE_OUTLINE ? lw * 2f : lw);
        c.drawPath(GAP, p);
    }

    /** path 를 채우고 손그림 선을 두른다 (mode 에 따라 한쪽만) */
    public static void shape(Canvas c, Paint p, Path path, int color, float lw) {
        if (mode != MODE_OUTLINE) fillPath(c, p, path, color, lw);
        if (mode != MODE_FILL) outlinePath(c, p, path, lw);
        fill(p, color);
    }

    public static void roundRect(Canvas c, Paint p, RectF r, float radius, int color, float lw) {
        TMP.reset();
        TMP.addRoundRect(r, radius, radius, Path.Direction.CW);
        shape(c, p, TMP, color, lw);
    }

    public static void oval(Canvas c, Paint p, RectF r, int color, float lw) {
        TMP.reset();
        TMP.addOval(r, Path.Direction.CW);
        shape(c, p, TMP, color, lw);
    }

    public static void circle(Canvas c, Paint p, float cx, float cy, float rad, int color, float lw) {
        TMP.reset();
        TMP.addCircle(cx, cy, rad, Path.Direction.CW);
        shape(c, p, TMP, color, lw);
    }

    /** 흰 점선 하이라이트 붓 (윗면 안쪽에 바느질처럼) */
    public static void dash(Paint p, float width) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
        p.setColor(HILITE);
        if (dashFor != width || dashCache[0] == null) {
            dashCache[0] = new DashPathEffect(new float[]{width * 2.6f, width * 2.2f}, 0);
            dashFor = width;
        }
        p.setPathEffect(dashCache[0]);
    }

    /** 짧고 둥근 흰 하이라이트 획 (선의 가운데 70%만) */
    public static void dashLine(Canvas c, Paint p, float x1, float y1, float x2, float y2, float width) {
        if (mode == MODE_OUTLINE) return;
        gloss(p, width);
        c.drawLine(x1, y1, x2, y2, p);
    }

    public static void dashArc(Canvas c, Paint p, RectF r, float start, float sweep, float width) {
        if (mode == MODE_OUTLINE) return;
        gloss(p, width);
        c.drawArc(r, start, sweep, false, p);
    }

    /** 흰 하이라이트 붓 */
    public static void gloss(Paint p, float width) {
        dash(p, width);   // 레퍼런스: 안쪽 가장자리를 따라가는 흰 바느질 점선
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
        int saved = mode;
        for (int pass = saved == MODE_BOTH ? 0 : 1; pass < 2; pass++) {
            if (saved == MODE_BOTH) mode = pass == 0 ? MODE_OUTLINE : MODE_FILL;
            for (int i = 0; i < 5; i++) {
                double a = Math.PI * 2 * i / 5 - Math.PI / 2;
                circle(c, p, cx + (float) Math.cos(a) * s, cy + (float) Math.sin(a) * s, s * 0.78f, petal, lw);
            }
            circle(c, p, cx, cy, s * 0.5f, BUTTER, lw * 0.8f);
        }
        mode = saved;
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
        if (mode != MODE_OUTLINE) {
            line(p, lw * 0.6f);
            p.setColor(0xFF9CC27A);
            c.drawLine(0, -s * 0.3f, 0, -s * 0.75f, p);
        }
        fill(p, 0);
        c.restore();
    }

    /** 늘어진 덩굴: (x1,y1)~(x2,y2) 사이를 sag 만큼 처지며 하트잎이 번갈아 달린다 */
    public static void vine(Canvas c, Paint p, Path path, float x1, float y1, float x2, float y2, float sag,
                            float leaf, int count, float lw, int[] flowers) {
        int saved = mode;
        if (saved == MODE_BOTH) {
            mode = MODE_OUTLINE;
            vinePass(c, p, path, x1, y1, x2, y2, sag, leaf, count, lw, flowers);
            mode = MODE_FILL;
        }
        vinePass(c, p, path, x1, y1, x2, y2, sag, leaf, count, lw, flowers);
        mode = saved;
    }

    private static void vinePass(Canvas c, Paint p, Path path, float x1, float y1, float x2, float y2, float sag,
                            float leaf, int count, float lw, int[] flowers) {
        path.reset();
        path.moveTo(x1, y1);
        path.quadTo((x1 + x2) / 2f, (y1 + y2) / 2f + sag, x2, y2);
        line(p, mode == MODE_OUTLINE ? lw * 2.6f : lw * 0.9f);
        if (mode != MODE_OUTLINE) p.setColor(0xFFA9CC88);
        c.drawPath(path, p);
        int[] greens = {0xFFC6E0A8, 0xFFA9CC88, 0xFFDCEEC4};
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
