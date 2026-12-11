package kr.co.company.habitpot;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 베란다 꾸미기 오브젝트.
 * - 자리(slot)마다 하나씩만 놓을 수 있고, 정해진 레벨이 되면 해금된다.
 * - 놓은 오브젝트는 SharedPreferences 에 "decor_자리" = 오브젝트 id 로 저장한다 (12장).
 * - 그림은 이미지 파일 없이 Canvas 로 직접 그린다. 베란다 장면은 가로 200 × 세로 100 가상 좌표이고,
 *   오브젝트마다 장면 안에서 차지할 상자(x, y, w, h)를 가진다. draw() 는 그 상자 안의 지역 좌표로 그린다.
 * - 그림 규칙은 DESIGN.md 8장 "몽글 파스텔": 갈색 외곽선(Toon.LINE) + 2톤 단색 + 흰 점선 하이라이트,
 *   짧고 통통한 다리, 살짝 위에서 내려다본 3/4 시점(윗면이 보이게).
 */
public final class Decor {
    public static final String SLOT_WALL = "wall";
    public static final String SLOT_HANG = "hang";
    public static final String SLOT_RUG = "rug";
    public static final String SLOT_LEFT = "left";
    public static final String SLOT_RIGHT = "right";
    public static final String SLOT_PET = "pet";
    public static final String[] SLOTS = {SLOT_WALL, SLOT_HANG, SLOT_RUG, SLOT_LEFT, SLOT_RIGHT, SLOT_PET};

    public final String id, name, slot, desc;
    public final int level;
    public final float x, y, w, h;   // 장면 안의 상자

    private Decor(String id, String name, String slot, int level, String desc,
                  float x, float y, float w, float h) {
        this.id = id;
        this.name = name;
        this.slot = slot;
        this.level = level;
        this.desc = desc;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    /** 해금 레벨 순서 */
    public static final List<Decor> ALL = Arrays.asList(
            new Decor("rug_stripe", "클로버 러그", SLOT_RUG, 2, "네잎클로버 모양 초록 러그", 46, 70, 100, 44),
            new Decor("lights", "전구 줄 조명", SLOT_HANG, 4, "베란다 위에 반짝이는 전구", 0, 0, 200, 22),
            new Decor("can", "물뿌리개", SLOT_RIGHT, 5, "꾸준한 정원사의 필수품", 168, 70, 30, 28),
            new Decor("window", "아치 창문", SLOT_WALL, 5, "꽃이 내다보이는 창", 82, 4, 36, 36),
            new Decor("balloon", "유리 풍경", SLOT_HANG, 6, "바람이 불면 딸랑", 160, 2, 28, 46),
            new Decor("birdhouse", "아이비 걸이 화분", SLOT_WALL, 8, "늘어진 아이비 덩굴", 86, 2, 30, 40),
            new Decor("rug_flower", "꽃 러그", SLOT_RUG, 9, "꽃을 피운 정원사의 러그", 46, 70, 100, 44),
            new Decor("star_lamp", "나무 벽등", SLOT_HANG, 10, "밤에도 따뜻한 불빛", 166, 0, 24, 42),
            new Decor("puppy", "비글 강아지", SLOT_PET, 10, "베란다를 지키는 친구", 146, 72, 26, 24));

    public static Decor byId(String id) {
        for (Decor d : ALL) if (d.id.equals(id)) return d;
        return null;
    }

    public boolean unlocked(int level) {
        return level >= this.level;
    }

    /** before 레벨 초과 ~ after 레벨 이하에서 새로 해금된 것 */
    public static List<Decor> unlockedBetween(int before, int after) {
        List<Decor> list = new ArrayList<>();
        for (Decor d : ALL) if (d.level > before && d.level <= after) list.add(d);
        return list;
    }

    /** 다음에 해금될 오브젝트 (없으면 null) */
    public static Decor nextLocked(int level) {
        for (Decor d : ALL) if (d.level > level) return d;
        return null;
    }

    // ───────────── 배치 저장 (SharedPreferences) ─────────────
    private static String key(String slot) {
        return "decor_" + slot;
    }

    /** 자리별로 놓인 오브젝트 (없으면 null) */
    public static Decor placed(Context ctx, String slot) {
        return byId(Prefs.get(ctx).getString(key(slot), ""));
    }

    public static boolean isPlaced(Context ctx, Decor d) {
        return d.id.equals(Prefs.get(ctx).getString(key(d.slot), ""));
    }

    public static void place(Context ctx, Decor d) {
        Prefs.get(ctx).edit().putString(key(d.slot), d.id).apply();
    }

    public static void remove(Context ctx, String slot) {
        Prefs.get(ctx).edit().remove(key(slot)).apply();
    }

    public static void clearAll(Context ctx) {
        SharedPreferences.Editor e = Prefs.get(ctx).edit();
        for (String s : SLOTS) e.remove(key(s));
        e.apply();
    }

    public static int placedCount(Context ctx) {
        int n = 0;
        for (String s : SLOTS) if (placed(ctx, s) != null) n++;
        return n;
    }


    // ───────────── 그리기 (지역 좌표 0..w, 0..h) ─────────────
    // 레퍼런스 분석 (DESIGN.md 8장): 굵고 일정한 진갈색 선 하나, 채도 낮은 파스텔 단색 면,
    // 아래쪽에 한 단계 진한 그늘 띠, 안쪽 가장자리의 흰 점선, 디테일은 꼭 필요한 것만. 오브제에 얼굴 없음.
    private static final float LW = 1.9f;    // 외곽선 (오브제 크기의 약 4%)
    private static final float DW = 1.1f;    // 흰 점선 굵기

    // 팔레트 (레퍼런스에서 뽑은 바랜 파스텔)
    static final int WOOD = 0xFFE2C9AE, WOOD_D = 0xFFCDB091, WOOD_L = 0xFFF0E0CC;
    static final int RATTAN = 0xFFF7E6C4, RATTAN_D = 0xFFE0C79C;
    static final int CREAM = 0xFFFFFAEF, CREAM_D = 0xFFEDE3CD;
    static final int BUTTER = 0xFFFCE3A0, BUTTER_D = 0xFFF2CF7C;
    static final int SAGE = 0xFFC6E0A8, SAGE_D = 0xFFA9CC88, SAGE_L = 0xFFDCEEC4;
    static final int GLASS = 0xFFE6F4F8, WATER = 0xFFCDE6F5;
    static final int PINK = 0xFFF9CDD3, PEACH = 0xFFF8C2A4;

    public void draw(Canvas c, Paint p, Path path, RectF r) {
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.ROUND);
        switch (id) {
            case "rug_stripe": drawCloverRug(c, p, path, r); break;
            case "rug_flower": drawFlowerRug(c, p, path, r); break;
            case "lights": drawLights(c, p, path, r); break;
            case "balloon": drawChime(c, p, path, r); break;
            case "star_lamp": drawWallLamp(c, p, path, r); break;
            case "can": drawCan(c, p, path, r); break;
            case "window": drawWindow(c, p, path, r); break;
            case "birdhouse": drawIvyBasket(c, p, path, r); break;
            case "puppy": drawPuppy(c, p, path, r); break;
            default: break;
        }
        Toon.fill(p, 0);
        p.setPathEffect(null);
    }

    // ── 공통 붓 ──
    private static void shape(Canvas c, Paint p, Path path, int color) {
        Toon.shape(c, p, path, color, LW);
    }

    private static void box(Canvas c, Paint p, RectF r, float l, float t, float rr, float b, float rad, int color) {
        r.set(l, t, rr, b);
        Toon.roundRect(c, p, r, rad, color, LW);
    }

    /** path 아래쪽 from 부터를 진한 색 띠로 (선 긋기 전에 호출) */
    private static void bandBelow(Canvas c, Paint p, Path clip, float from, int color) {
        int save = c.save();
        c.clipPath(clip);
        Toon.fill(p, color);
        c.drawRect(-500, from, 500, 500, p);
        c.restoreToCount(save);
    }

    /** 채우고 → 아래 띠 → 선 */
    private static void shapeBand(Canvas c, Paint p, Path path, int color, float from, int shadeColor) {
        Toon.fill(p, color);
        c.drawPath(path, p);
        bandBelow(c, p, path, from, shadeColor);
        Toon.line(p, LW);
        c.drawPath(path, p);
    }

    private static void stitch(Canvas c, Paint p, float x1, float y1, float x2, float y2) {
        Toon.dashLine(c, p, x1, y1, x2, y2, DW);
        p.setPathEffect(null);
    }

    /** 굵은 막대 (다리·흔들의자 받침): 선 색으로 한 번, 면 색으로 한 번 */
    private static void bar(Canvas c, Paint p, Path path, float width, int color) {
        Toon.line(p, width + LW * 2);
        c.drawPath(path, p);
        p.setColor(color);
        p.setStrokeWidth(width);
        c.drawPath(path, p);
    }

    /** 라탄 격자: clip 안에 대각선 두 방향 */
    private static void lattice(Canvas c, Paint p, Path clip, float l, float t, float rr, float b, float step) {
        int save = c.save();
        c.clipPath(clip);
        Toon.line(p, LW * 0.55f);
        p.setColor(RATTAN_D);
        for (float x = l - (b - t); x < rr; x += step) {
            c.drawLine(x, b, x + (b - t), t, p);
            c.drawLine(x, t, x + (b - t), b, p);
        }
        c.restoreToCount(save);
    }

    private static void floorShadow(Canvas c, Paint p, RectF r, float l, float rr, float y) {
        r.set(l, y - 1.8f, rr, y + 1.8f);
        Toon.shadow(c, p, r);
    }

    private static void ivyLeaf(Canvas c, Paint p, Path path, float x, float y, float size, float angle, int i) {
        int[] greens = {SAGE, SAGE_L, SAGE_D};
        Toon.heartLeaf(c, p, path, x, y, size * 1.35f, angle, greens[i % 3], LW * 0.65f);
    }

    // ── 러그 ──
    private void drawCloverRug(Canvas c, Paint p, Path path, RectF r) {
        Path lobe = new Path();
        path.reset();
        float cx = w / 2f, cy = h / 2f;
        float[][] lobes = {{cx - 23, cy, 23, 13}, {cx + 23, cy, 23, 13}, {cx, cy - 10, 19, 11}, {cx, cy + 10, 19, 11}};
        for (float[] lb : lobes) {
            r.set(lb[0] - lb[2], lb[1] - lb[3], lb[0] + lb[2], lb[1] + lb[3]);
            lobe.reset();
            lobe.addOval(r, Path.Direction.CW);
            path.op(lobe, Path.Op.UNION);
        }
        Toon.fill(p, SAGE);
        c.drawPath(path, p);
        Toon.line(p, LW);
        p.setColor(Toon.LINE);
        c.drawPath(path, p);
        // 잎맥: 가운데에서 네 갈래
        Toon.line(p, LW * 0.8f);
        p.setColor(SAGE_D);
        for (float[] lb : lobes) c.drawLine(cx, cy, cx + (lb[0] - cx) * 1.5f, cy + (lb[1] - cy) * 1.5f, p);
    }

    private void drawFlowerRug(Canvas c, Paint p, Path path, RectF r) {
        path.reset();
        r.set(3, 2, w - 3, h - 2);
        path.addOval(r, Path.Direction.CW);
        Toon.fill(p, PINK);
        c.drawPath(path, p);
        Toon.line(p, LW);
        c.drawPath(path, p);
        r.set(11, 6, w - 11, h - 6);
        Toon.oval(c, p, r, CREAM, LW * 0.7f);
        r.set(15, 8.5f, w - 15, h - 8.5f);
        Toon.dashArc(c, p, r, 0, 360, DW);
        p.setPathEffect(null);
        int[] petals = {BUTTER, 0xFFC9D9EE, PINK, 0xFFD8CBEB, PEACH};
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 + 0.3;
            float fx = w / 2f + (float) Math.cos(a) * (w / 2f - 26), fy = h / 2f + (float) Math.sin(a) * (h / 2f - 13);
            Toon.flower(c, p, fx, fy, 2.2f, petals[i], LW * 0.5f);
        }
        Toon.flower(c, p, w / 2f, h / 2f, 3f, PINK, LW * 0.55f);
    }

    // ── 의자 ──
    // ── 매다는 것 ──
    private void drawLights(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.7f);
        path.reset();
        path.moveTo(0, 3);
        path.quadTo(50, 18, 100, 3);
        path.quadTo(150, 18, 200, 3);
        c.drawPath(path, p);
        int[] colors = {BUTTER, PINK, SAGE_L, PEACH, 0xFFC9DCEB};
        int k = 0;
        for (int half = 0; half < 2; half++) {
            for (int i = 1; i <= 4; i++) {
                float t = i / 5f;
                float x = half * 100 + 100 * t;
                float y = (1 - t) * (1 - t) * 3 + 2 * (1 - t) * t * 18 + t * t * 3;
                int col = colors[k++ % colors.length];
                Toon.fill(p, (col & 0xFFFFFF) | 0x40000000);
                c.drawCircle(x, y + 8, 7.5f, p);
                path.reset();
                path.moveTo(x - 2.6f, y + 4);
                path.lineTo(x + 2.6f, y + 4);
                path.cubicTo(x + 5, y + 7, x + 4, y + 11.5f, x, y + 11.6f);
                path.cubicTo(x - 4, y + 11.5f, x - 5, y + 7, x - 2.6f, y + 4);
                path.close();
                Toon.shape(c, p, path, col, LW * 0.75f);
                box(c, p, r, x - 2.2f, y + 0.8f, x + 2.2f, y + 4.4f, 0.8f, WOOD_D);
            }
        }
    }

    private void drawChime(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.6f);
        c.drawLine(14, 0, 14, 13, p);
        // 유리 종
        path.reset();
        path.moveTo(5, 29);
        path.cubicTo(4, 18, 8, 13, 14, 13);
        path.cubicTo(20, 13, 24, 18, 23, 29);
        path.close();
        shapeBand(c, p, path, GLASS, 25, 0xFFC5DDE3);
        Toon.dashArc(c, p, new RectF(8, 16, 20, 30), 200, 70, DW);
        p.setPathEffect(null);
        // 초록 리본
        r.set(7.5f, 11, 13.5f, 16); Toon.oval(c, p, r, SAGE, LW * 0.7f);
        r.set(14.5f, 11, 20.5f, 16); Toon.oval(c, p, r, SAGE, LW * 0.7f);
        Toon.circle(c, p, 14, 13.5f, 1.6f, SAGE_D, LW * 0.6f);
        // 종이 띠
        Toon.line(p, LW * 0.5f);
        c.drawLine(14, 29, 14, 32, p);
        path.reset();
        path.moveTo(11.5f, 32); path.lineTo(16.5f, 32); path.lineTo(16.5f, 44); path.lineTo(14, 42); path.lineTo(11.5f, 44); path.close();
        shape(c, p, path, BUTTER);
    }

    private void drawWallLamp(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.6f);
        c.drawLine(12, 0, 12, 7, p);
        Toon.fill(p, 0x55FFE7A0);
        c.drawCircle(12, 24, 13, p);
        // 유리 몸통 + 나무 살
        box(c, p, r, 5.5f, 14, 18.5f, 33, 2.5f, BUTTER);
        Toon.line(p, LW * 0.8f);
        c.drawLine(12, 14.5f, 12, 32.5f, p);
        stitch(c, p, 8, 17, 8, 29);
        // 지붕
        path.reset();
        path.moveTo(3, 15.5f);
        path.quadTo(4, 7, 12, 6.5f);
        path.quadTo(20, 7, 21, 15.5f);
        path.close();
        shapeBand(c, p, path, WOOD, 12.5f, WOOD_D);
        Toon.circle(c, p, 12, 6, 1.8f, WOOD_D, LW * 0.7f);
        // 받침
        box(c, p, r, 4, 32, 20, 36.5f, 2, WOOD);
        box(c, p, r, 9, 36, 15, 39.5f, 1.5f, WOOD_D);
    }

    // ── 바닥 소품 ──
    private void drawCan(Canvas c, Paint p, Path path, RectF r) {
        int can = 0xFFCDE6F5, canD = 0xFFB0D2E8;
        floorShadow(c, p, r, 6, 28, 26.5f);
        // 손잡이
        r.set(12, 4, 25, 17);
        Toon.line(p, 3.4f + LW * 2);
        c.drawArc(r, 180, 180, false, p);
        p.setColor(can);
        p.setStrokeWidth(3.4f);
        c.drawArc(r, 180, 180, false, p);
        // 주둥이
        path.reset();
        path.moveTo(9, 19); path.lineTo(2, 9.5f); path.lineTo(5, 7.8f); path.lineTo(11, 15); path.close();
        shape(c, p, path, canD);
        c.save();
        c.rotate(-35, 2.5f, 7.6f);
        r.set(-0.8f, 5.4f, 6, 9.8f);
        Toon.oval(c, p, r, can, LW * 0.8f);
        c.restore();
        // 몸통
        path.reset();
        r.set(7, 11, 28, 27);
        path.addRoundRect(r, 5, 5, Path.Direction.CW);
        shapeBand(c, p, path, can, 22.5f, canD);
        stitch(c, p, 10.5f, 14.5f, 10.5f, 20);
        r.set(13, 9.5f, 22, 12.5f);
        Toon.oval(c, p, r, canD, LW * 0.8f);
        // 하트 스티커
        Toon.circle(c, p, 18.5f, 18, 3, CREAM, LW * 0.6f);
        Toon.fill(p, PINK);
        c.drawCircle(17.6f, 17.5f, 1.1f, p);
        c.drawCircle(19.4f, 17.5f, 1.1f, p);
        path.reset(); path.moveTo(16.5f, 17.9f); path.lineTo(20.5f, 17.9f); path.lineTo(18.5f, 20.2f); path.close();
        c.drawPath(path, p);
    }

    // ── 벽 ──
    private void drawWindow(Canvas c, Paint p, Path path, RectF r) {
        int frame = 0xFFFCDDA8;
        path.reset();
        path.moveTo(2, 34);
        path.lineTo(2, 15);
        path.quadTo(2, 2, 18, 2);
        path.quadTo(34, 2, 34, 15);
        path.lineTo(34, 34);
        path.close();
        shape(c, p, path, frame);
        for (int i = 0; i < 2; i++) {
            float l = i == 0 ? 6 : 19, rr = i == 0 ? 17 : 30;
            path.reset();
            path.moveTo(l, 31);
            path.lineTo(l, 14);
            path.quadTo(l, 6.5f, (l + rr) / 2f, 6.5f);
            path.quadTo(rr, 6.5f, rr, 14);
            path.lineTo(rr, 31);
            path.close();
            Toon.fill(p, 0xFFFFFCF3);
            c.drawPath(path, p);
            // 창밖 덤불과 꽃
            int save = c.save();
            c.clipPath(path);
            Toon.fill(p, SAGE);
            c.drawCircle(l + 1, 31, 5.5f, p);
            c.drawCircle((l + rr) / 2f, 29.5f, 5, p);
            c.drawCircle(rr - 1, 31, 5.5f, p);
            Toon.fill(p, i == 0 ? PINK : BUTTER);
            c.drawCircle(l + 3, 27.5f, 1.3f, p);
            c.drawCircle(rr - 3, 28.5f, 1.3f, p);
            c.restoreToCount(save);
            Toon.line(p, LW * 0.8f);
            c.drawPath(path, p);
            stitch(c, p, l + 2.2f, 13, l + 2.2f, 22);
        }
        box(c, p, r, 0, 31, 36, 35.5f, 2, WOOD);
    }

    private void drawIvyBasket(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.6f);
        c.drawLine(15, 2, 5, 15, p);
        c.drawLine(15, 2, 25, 15, p);
        Toon.circle(c, p, 15, 2.5f, 1.6f, WOOD_D, LW * 0.6f);
        // 늘어진 덩굴 (바구니 뒤)
        Toon.line(p, LW * 0.6f);
        p.setColor(SAGE_D);
        c.drawLine(7, 20, 4, 36, p);
        c.drawLine(23, 20, 26, 33, p);
        c.drawLine(15, 22, 15, 39, p);
        float[][] hang = {{4.5f, 28, 150}, {4, 35, 200}, {26, 27, 210}, {25.5f, 33, 160}, {15, 31, 165}, {15, 38, 200}};
        for (int i = 0; i < hang.length; i++) ivyLeaf(c, p, path, hang[i][0], hang[i][1], 4.6f, hang[i][2], i);
        // 바구니
        path.reset();
        path.moveTo(3, 15);
        path.lineTo(27, 15);
        path.quadTo(26, 26, 15, 26);
        path.quadTo(4, 26, 3, 15);
        path.close();
        Toon.fill(p, RATTAN);
        c.drawPath(path, p);
        lattice(c, p, path, 3, 15, 27, 26, 4.5f);
        Toon.line(p, LW);
        c.drawPath(path, p);
        box(c, p, r, 2, 13.5f, 28, 17, 1.7f, RATTAN_D);
        // 위로 수북한 잎
        float[][] top = {{7, 14, -50}, {12, 13, -15}, {18, 13, 15}, {23, 14, 50}, {15, 14, 0}};
        for (int i = 0; i < top.length; i++) ivyLeaf(c, p, path, top[i][0], top[i][1], 5.2f, top[i][2], i + 1);
    }

    // ── 동물 (얼굴은 동물에만) ──
    private void drawPuppy(Canvas c, Paint p, Path path, RectF r) {
        int white = 0xFFFFF8EC, tan = 0xFFD9A77C;
        floorShadow(c, p, r, 5, 22, 23);
        // 몸
        path.reset();
        r.set(6, 12, 21, 23);
        path.addRoundRect(r, 6, 6, Path.Direction.CW);
        shape(c, p, path, white);
        box(c, p, r, 8, 19.5f, 12, 23, 1.8f, white);
        box(c, p, r, 15, 19.5f, 19, 23, 1.8f, white);
        // 머리: 흰 바탕 + 갈색 이마
        path.reset();
        r.set(4.5f, 1.5f, 21.5f, 16);
        path.addRoundRect(r, 7, 7, Path.Direction.CW);
        Toon.fill(p, white);
        c.drawPath(path, p);
        int save = c.save();
        c.clipPath(path);
        Toon.fill(p, tan);
        r.set(2, -2, 24, 9);
        c.drawOval(r, p);
        c.restoreToCount(save);
        Toon.line(p, LW);
        c.drawPath(path, p);
        // 늘어진 귀
        for (int side = 0; side < 2; side++) {
            float l = side == 0 ? 0.5f : 19.5f;
            r.set(l, 3.5f, l + 6, 14);
            Toon.oval(c, p, r, 0xFFB98A66, LW);
        }
        // 얼굴
        Toon.fill(p, Toon.LINE);
        c.drawCircle(10, 10, 0.9f, p);
        c.drawCircle(16, 10, 0.9f, p);
        r.set(12.1f, 11.2f, 13.9f, 12.6f);
        c.drawOval(r, p);
        Toon.blush(c, p, 8.4f, 17.6f, 12.4f, 1.3f, 0.8f, r);
    }
}
