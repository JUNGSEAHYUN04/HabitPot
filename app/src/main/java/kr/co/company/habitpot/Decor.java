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
 * - 그림은 이미지 파일 없이 Canvas 로 직접 그린다. 오브젝트마다 그림 크기(w, h)를 가지고,
 *   draw() 는 0..w, 0..h 지역 좌표로 그린다. 장면 안의 위치·배율은 VerandaView 가 자리별로 정한다.
 * - 그림 규칙은 DESIGN.md 8장 "몽글 파스텔": 굵기 같은 갈색 외곽선(Toon.LINE) + 파스텔 2톤 + 흰 점선 하이라이트,
 *   라탄 격자·덩굴잎, 살짝 위에서 내려다본 3/4 시점(윗면이 보이게). 오브젝트에 얼굴은 그리지 않는다.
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
    public final float w, h;   // 그림 크기 (지역 좌표)

    private Decor(String id, String name, String slot, int level, String desc, float w, float h) {
        this.id = id;
        this.name = name;
        this.slot = slot;
        this.level = level;
        this.desc = desc;
        this.w = w;
        this.h = h;
    }

    /**
     * 해금 레벨 순서. id 는 저장된 배치(SharedPreferences·친구 베란다)를 그대로 읽으려고 예전 값을 둔다.
     * 그림과 이름만 참고 그림(라탄 가구·티 테이블·유리 풍경·버섯 의자·토피어리 등)에 맞춰 바꿨다.
     */
    public static final List<Decor> ALL = Arrays.asList(
            new Decor("rug_stripe", "클로버 러그", SLOT_RUG, 2, "네잎클로버 모양 연두 러그", 110, 40),
            new Decor("chair", "라탄 의자", SLOT_LEFT, 3, "덩굴이 감긴 격자무늬 의자", 48, 60),
            new Decor("lights", "유리 풍경", SLOT_HANG, 4, "리본 달린 동그란 유리 풍경", 24, 58),
            new Decor("can", "물뿌리개", SLOT_RIGHT, 5, "꾸준한 정원사의 필수품", 30, 26),
            new Decor("window", "아치 창문", SLOT_WALL, 5, "꽃이 내다보이는 둥근 창", 40, 46),
            new Decor("balloon", "꽃 걸이 주머니", SLOT_HANG, 6, "꽃을 꽂아 걸어 둔 천 주머니", 36, 58),
            new Decor("cat", "토피어리 화분", SLOT_PET, 7, "동글게 다듬은 작은 나무", 34, 52),
            new Decor("sofa", "티 테이블", SLOT_LEFT, 8, "찻주전자와 찻잔이 놓인 둥근 탁자", 60, 56),
            new Decor("birdhouse", "잎 액자", SLOT_WALL, 8, "잎 그림을 넣은 작은 액자", 34, 44),
            new Decor("rug_flower", "레이스 러그", SLOT_RUG, 9, "꽃을 피운 정원사의 러그", 110, 40),
            new Decor("fountain", "버섯 의자", SLOT_RIGHT, 9, "노란 버섯 모양 의자 두 개", 58, 34),
            new Decor("star_lamp", "유리병 수경 화분", SLOT_HANG, 10, "물에 꽂아 기르는 덩굴 잎", 36, 58),
            new Decor("puppy", "유리 어항", SLOT_PET, 10, "금붕어가 헤엄치는 동그란 어항", 40, 36));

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
    // 참고 그림 규칙: 굵기 같은 갈색 외곽선 + 채도 낮은 파스텔 2톤 + 안쪽 흰 점선, 얼굴 없음.
    private static final float LW = 1.35f;

    public void draw(Canvas c, Paint p, Path path, RectF r) {
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.ROUND);
        switch (id) {
            case "rug_stripe": drawCloverRug(c, p, path, r); break;
            case "rug_flower": drawLaceRug(c, p, path, r); break;
            case "chair": drawRattanChair(c, p, path, r); break;
            case "sofa": drawTeaTable(c, p, path, r); break;
            case "lights": drawGlassChime(c, p, path, r); break;
            case "balloon": drawFlowerPouch(c, p, path, r); break;
            case "star_lamp": drawGlassVase(c, p, path, r); break;
            case "can": drawCan(c, p, path, r); break;
            case "fountain": drawMushrooms(c, p, path, r); break;
            case "window": drawArchWindow(c, p, path, r); break;
            case "birdhouse": drawLeafFrame(c, p, path, r); break;
            case "cat": drawTopiary(c, p, path, r); break;
            case "puppy": drawFishbowl(c, p, path, r); break;
            default: break;
        }
        Toon.fill(p, 0);
        p.setPathEffect(null);
    }

    private static final int CREAM = 0xFFFFFAEE, WHITE = 0xFFFFFDF7;

    /** 다리 아래 납작한 그림자 */
    private static void floorShadow(Canvas c, Paint p, RectF r, float l, float rr, float y) {
        r.set(l, y - 2.4f, rr, y + 2.4f);
        Toon.shadow(c, p, r);
    }

    /** 매다는 줄 (화면 위쪽 밖에서 내려온다) */
    private static void string(Canvas c, Paint p, float x, float y) {
        Toon.line(p, LW * 0.7f);
        p.setColor(Toon.LINE_SOFT);
        c.drawLine(x, -400, x, y, p);
    }

    /** 덩굴잎 몇 장을 한 줄기에 (라탄 가구에 감긴 아이비) */
    private static void ivy(Canvas c, Paint p, Path path, float[][] leaves, float size) {
        int[] greens = {Toon.LEAF, Toon.SAGE, 0xFFB5D492};
        for (int i = 0; i < leaves.length; i++) {
            Toon.heartLeaf(c, p, path, leaves[i][0], leaves[i][1], size * (leaves[i].length > 3 ? leaves[i][3] : 1f),
                    leaves[i][2], greens[i % greens.length], LW * 0.8f);
        }
    }

    // ── 러그 ──
    /** 클로버 러그: 네 잎이 겹친 연두 러그 (위에서 비스듬히 본 납작한 모양) */
    private void drawCloverRug(Canvas c, Paint p, Path path, RectF r) {
        float cx = w / 2f, cy = h / 2f;
        Path lobes = new Path();
        float[][] at = {{-24, 0}, {24, 0}, {0, -8.5f}, {0, 8.5f}};
        for (float[] a : at) {
            Path one = new Path();
            r.set(cx + a[0] - 27, cy + a[1] - 11.5f, cx + a[0] + 27, cy + a[1] + 11.5f);
            one.addOval(r, Path.Direction.CW);
            lobes.op(one, Path.Op.UNION);
        }
        Toon.shape(c, p, lobes, 0xFFC4DDA0, LW);
        // 잎마다 안쪽 밝은 면 + 가운데 잎맥
        Toon.fill(p, 0xFFD3E6B5);
        for (float[] a : at) {
            r.set(cx + a[0] * 1.15f - 13, cy + a[1] * 1.15f - 5.2f, cx + a[0] * 1.15f + 13, cy + a[1] * 1.15f + 5.2f);
            c.drawOval(r, p);
        }
        Toon.detailLine(p, LW * 0.8f, 0, 0x88);
        c.drawLine(cx - 40, cy, cx + 40, cy, p);
        c.drawLine(cx, cy - 15, cx, cy + 15, p);
        r.set(cx - 48, cy - 14.5f, cx + 48, cy + 14.5f);
        Toon.dashArc(c, p, r, 190, 70, LW);
        Toon.dashArc(c, p, r, 280, 70, LW);
    }

    /** 레이스 러그: 물결 테두리 크림 러그 + 작은 꽃 */
    private void drawLaceRug(Canvas c, Paint p, Path path, RectF r) {
        float cx = w / 2f, cy = h / 2f;
        Toon.line(p, LW);
        for (int i = 0; i < 26; i++) {
            double a = Math.PI * 2 * i / 26;
            c.drawCircle(cx + (float) Math.cos(a) * 50, cy + (float) Math.sin(a) * 15.5f, 4.2f, p);
        }
        Toon.fill(p, CREAM);
        for (int i = 0; i < 26; i++) {
            double a = Math.PI * 2 * i / 26;
            c.drawCircle(cx + (float) Math.cos(a) * 50, cy + (float) Math.sin(a) * 15.5f, 4.2f, p);
        }
        r.set(cx - 50, cy - 15.5f, cx + 50, cy + 15.5f);
        c.drawOval(r, p);
        r.set(cx - 40, cy - 11.5f, cx + 40, cy + 11.5f);
        Toon.oval(c, p, r, Toon.PINK, LW * 0.9f);
        r.set(cx - 34, cy - 8.8f, cx + 34, cy + 8.8f);
        Toon.oval(c, p, r, 0xFFFFF1EC, LW * 0.8f);
        r.set(cx - 37, cy - 10.2f, cx + 37, cy + 10.2f);
        Toon.dashArc(c, p, r, 0, 360, LW * 0.8f);
        int[] petals = {Toon.BUTTER, Toon.SKY, Toon.LAVENDER, Toon.PEACH};
        for (int i = 0; i < 4; i++) {
            float fx = cx - 21 + i * 14, fy = cy + (i % 2 == 0 ? -2 : 2);
            Toon.flower(c, p, fx, fy, 2.2f, petals[i], LW * 0.6f);
        }
    }

    // ── 라탄 가구 ──
    /** 라탄 의자: 둥근 등받이 나무틀 + 격자 판 + 덩굴 */
    private void drawRattanChair(Canvas c, Paint p, Path path, RectF r) {
        floorShadow(c, p, r, 4, 44, 58);
        // 뒷다리
        for (float lx : new float[]{10, 34}) {
            r.set(lx, 44, lx + 4.5f, 57);
            Toon.roundRect(c, p, r, 2, Toon.WOOD_SHADE, LW);
        }
        // 등받이 틀
        path.reset();
        path.moveTo(6, 40);
        path.lineTo(6, 14);
        path.cubicTo(6, 4, 14, 2, 24, 2);
        path.cubicTo(34, 2, 42, 4, 42, 14);
        path.lineTo(42, 40);
        path.close();
        Toon.shape(c, p, path, Toon.WOOD, LW);
        // 격자 판
        path.reset();
        path.moveTo(11, 38);
        path.lineTo(11, 15);
        path.cubicTo(11, 8.5f, 16, 7, 24, 7);
        path.cubicTo(32, 7, 37, 8.5f, 37, 15);
        path.lineTo(37, 38);
        path.close();
        Toon.fill(p, Toon.WOOD_LIGHT);
        c.drawPath(path, p);
        r.set(11, 7, 37, 38);
        Toon.lattice(c, p, path, r, 6.5f, LW * 0.75f);
        Toon.line(p, LW);
        c.drawPath(path, p);
        Toon.dashArc(c, p, new RectF(8.5f, 4.5f, 39.5f, 26), 200, 140, LW);
        // 앉는 판: 윗면 + 앞면
        r.set(3, 36, 45, 48);
        Toon.roundRect(c, p, r, 4, Toon.WOOD, LW);
        r.set(3, 36, 45, 43);
        Toon.roundRect(c, p, r, 3.5f, Toon.WOOD_LIGHT, LW);
        Toon.dashLine(c, p, 7, 39.5f, 41, 39.5f, LW);
        // 앞다리
        for (float lx : new float[]{6, 37.5f}) {
            r.set(lx, 46, lx + 4.8f, 58);
            Toon.roundRect(c, p, r, 2.2f, Toon.WOOD, LW);
        }
        // 덩굴: 등받이 위 왼쪽에서 오른쪽 아래로
        Toon.line(p, LW * 0.8f);
        p.setColor(0xFF8DB36A);
        path.reset();
        path.moveTo(4, 30);
        path.cubicTo(6, 8, 16, 3, 26, 5);
        path.moveTo(42, 22);
        path.cubicTo(45, 30, 44, 40, 41, 50);
        c.drawPath(path, p);
        ivy(c, p, path, new float[][]{{5, 28, 200}, {6, 18, 230}, {11, 8, 260, 1.1f}, {19, 4.5f, 300}, {26, 5, 60, 0.9f},
                {43, 24, 120}, {44.5f, 33, 100, 1.1f}, {42, 44, 140}}, 6.2f);
    }

    /** 티 테이블: 둥근 나무 탁자 + 찻주전자 + 찻잔 */
    private void drawTeaTable(Canvas c, Paint p, Path path, RectF r) {
        floorShadow(c, p, r, 6, 54, 54);
        // 다리
        for (float lx : new float[]{11, 45}) {
            r.set(lx, 38, lx + 4.6f, 53);
            Toon.roundRect(c, p, r, 2.2f, Toon.WOOD_SHADE, LW);
        }
        r.set(27.5f, 40, 32.5f, 55);
        Toon.roundRect(c, p, r, 2.2f, Toon.WOOD, LW);
        // 상판: 앞면 띠 + 윗면
        r.set(3, 25, 57, 45);
        Toon.oval(c, p, r, Toon.WOOD, LW);
        r.set(3, 22, 57, 40);
        Toon.oval(c, p, r, Toon.WOOD_LIGHT, LW);
        r.set(6.5f, 24, 53.5f, 38);
        Toon.dashArc(c, p, r, 180, 110, LW);
        // 찻잔 + 받침
        r.set(6, 28, 24, 34.5f);
        Toon.oval(c, p, r, WHITE, LW);
        path.reset();
        path.moveTo(9.5f, 23);
        path.lineTo(20.5f, 23);
        path.lineTo(19.5f, 29);
        path.quadTo(15, 32.5f, 10.5f, 29);
        path.close();
        Toon.shape(c, p, path, WHITE, LW);
        r.set(9.5f, 21.6f, 20.5f, 24.6f);
        Toon.oval(c, p, r, 0xFFD2E3A4, LW * 0.8f);
        r.set(19.2f, 24.2f, 23.6f, 28.4f);
        Toon.line(p, LW);
        c.drawArc(r, -90, 180, false, p);
        // 찻주전자: 흰 몸통 + 연두 띠 + 뚜껑 꼭지 + 주둥이 + 손잡이
        path.reset();
        path.moveTo(30, 22);
        path.quadTo(24, 18, 21.5f, 11.5f);
        path.lineTo(24.4f, 10.6f);
        path.quadTo(27, 15.5f, 32, 18);
        path.close();
        Toon.shape(c, p, path, WHITE, LW);
        r.set(46, 11, 55, 24);
        Toon.line(p, LW * 2.6f);
        c.drawArc(r, -80, 170, false, p);
        p.setStrokeWidth(LW * 1.1f);
        p.setColor(WHITE);
        c.drawArc(r, -80, 170, false, p);
        path.reset();
        r.set(28, 9, 50, 31);
        path.addOval(r, Path.Direction.CW);
        Toon.fill(p, WHITE);
        c.drawPath(path, p);
        int save = c.save();
        c.clipPath(path);
        Toon.fill(p, 0xFFF1ECE0);
        r.set(40, 14, 56, 34);
        c.drawOval(r, p);
        Toon.fill(p, 0xFFCFE3B2);
        c.drawRect(27, 18.5f, 51, 22.5f, p);
        Toon.detailLine(p, LW * 0.6f, 0, 0x66);
        c.drawLine(27, 18.5f, 51, 18.5f, p);
        c.drawLine(27, 22.5f, 51, 22.5f, p);
        c.restoreToCount(save);
        Toon.line(p, LW);
        c.drawPath(path, p);
        Toon.flower(c, p, 39, 20.5f, 1.4f, Toon.PINK, LW * 0.5f);
        r.set(31.5f, 7.5f, 46.5f, 12.5f);
        Toon.oval(c, p, r, WHITE, LW);
        Toon.circle(c, p, 39, 7, 2.2f, Toon.SAGE, LW * 0.9f);
        Toon.dashArc(c, p, new RectF(30.5f, 11.5f, 47.5f, 29), 190, 70, LW);
    }

    // ── 매다는 소품 ──
    /** 유리 풍경: 연두 리본 + 하늘빛 유리공 + 노란 술 */
    private void drawGlassChime(Canvas c, Paint p, Path path, RectF r) {
        string(c, p, 12, 18);
        // 유리공
        Toon.circle(c, p, 12, 29, 10, 0xFFDDEFF5, LW);
        Toon.detailLine(p, LW * 0.8f, 0, 0x55);
        r.set(4, 22, 20, 36);
        c.drawArc(r, 200, 140, false, p);
        Toon.fill(p, 0xFFB9D49A);
        r.set(5.5f, 29, 18.5f, 36.5f);
        c.drawOval(r, p);
        Toon.fill(p, 0xCCFFFFFF);
        r.set(6.4f, 23, 9.4f, 28);
        c.drawOval(r, p);
        Toon.line(p, LW);
        c.drawCircle(12, 29, 10, p);
        // 리본
        for (int k = -1; k <= 1; k += 2) {
            path.reset();
            path.moveTo(12, 18.5f);
            path.cubicTo(12 + k * 4, 13, 12 + k * 9, 15, 12 + k * 7.5f, 19.5f);
            path.cubicTo(12 + k * 6.5f, 21.5f, 12 + k * 3, 20.5f, 12, 18.5f);
            path.close();
            Toon.shape(c, p, path, Toon.SAGE, LW * 0.9f);
        }
        Toon.circle(c, p, 12, 18.6f, 2.2f, Toon.SAGE_SHADE, LW * 0.9f);
        // 술
        Toon.line(p, LW * 0.7f);
        c.drawLine(12, 39, 12, 42, p);
        Toon.circle(c, p, 12, 43, 2, Toon.BUTTER, LW * 0.9f);
        path.reset();
        path.moveTo(10, 44.5f);
        path.lineTo(14, 44.5f);
        path.lineTo(15.5f, 55);
        path.quadTo(12, 56.5f, 8.5f, 55);
        path.close();
        Toon.shape(c, p, path, Toon.BUTTER, LW * 0.9f);
        Toon.detailLine(p, LW * 0.6f, 0, 0x66);
        c.drawLine(11, 47, 10.5f, 54, p);
        c.drawLine(13, 47, 13.5f, 54, p);
    }

    /** 꽃 걸이 주머니: 나무 막대 + 크림색 천 주머니 + 꽂아 둔 꽃 */
    private void drawFlowerPouch(Canvas c, Paint p, Path path, RectF r) {
        string(c, p, 18, 4);
        Toon.line(p, LW * 0.7f);
        p.setColor(Toon.LINE_SOFT);
        c.drawLine(18, 4, 6, 15, p);
        c.drawLine(18, 4, 30, 15, p);
        // 꽃 (주머니 뒤에서 나온다)
        Toon.line(p, LW * 0.9f);
        p.setColor(0xFF8DB36A);
        c.drawLine(14, 22, 9, 10, p);
        c.drawLine(20, 22, 22, 9, p);
        c.drawLine(18, 22, 30, 12, p);
        ivy(c, p, path, new float[][]{{10, 16, 300, 0.9f}, {26, 16, 60}, {16, 17, 0, 0.8f}}, 6f);
        Toon.flower(c, p, 9, 10, 3, Toon.PEACH, LW * 0.8f);
        Toon.flower(c, p, 22, 8.5f, 3.2f, Toon.BUTTER, LW * 0.8f);
        Toon.flower(c, p, 30, 12.5f, 2.6f, Toon.PINK, LW * 0.8f);
        // 주머니
        path.reset();
        path.moveTo(5, 18);
        path.lineTo(31, 18);
        path.lineTo(30, 44);
        path.quadTo(30, 50, 24, 50);
        path.lineTo(12, 50);
        path.quadTo(6, 50, 6, 44);
        path.close();
        Toon.fill(p, CREAM);
        c.drawPath(path, p);
        r.set(22, 18, 40, 56);
        Toon.shade(c, p, path, r, 0xFFF3EAD6);
        Toon.line(p, LW);
        c.drawPath(path, p);
        Toon.dashLine(c, p, 9, 22, 9, 45, LW);
        // 가운데 꽃 자수
        Toon.flower(c, p, 18, 35, 2.4f, Toon.PINK, LW * 0.6f);
        // 막대
        r.set(2, 15, 34, 19.5f);
        Toon.roundRect(c, p, r, 2.2f, Toon.WOOD, LW);
    }

    /** 유리병 수경 화분: 둥근 유리병에 꽂은 덩굴 잎 */
    private void drawGlassVase(Canvas c, Paint p, Path path, RectF r) {
        string(c, p, 18, 24);
        Toon.line(p, LW * 0.7f);
        p.setColor(Toon.LINE_SOFT);
        c.drawLine(18, 24, 9, 33, p);
        c.drawLine(18, 24, 27, 33, p);
        // 줄기와 잎
        Toon.line(p, LW * 0.9f);
        p.setColor(0xFF8DB36A);
        c.drawLine(17, 46, 11, 22, p);
        c.drawLine(19, 46, 26, 20, p);
        c.drawLine(18, 46, 18, 14, p);
        ivy(c, p, path, new float[][]{{11, 22, 330, 1.1f}, {26, 20, 30, 1.2f}, {18, 14, 0, 1.15f}, {8, 30, 280, 0.9f}, {29, 29, 80, 0.9f}}, 8f);
        // 유리병
        path.reset();
        path.moveTo(11, 33);
        path.lineTo(25, 33);
        path.cubicTo(36, 36, 36, 55, 18, 55);
        path.cubicTo(0, 55, 0, 36, 11, 33);
        path.close();
        Toon.fill(p, 0x80E3F2F7);
        c.drawPath(path, p);
        int save = c.save();
        c.clipPath(path);
        Toon.fill(p, 0x99CDE6F0);
        c.drawRect(0, 41, 36, 56, p);
        Toon.line(p, LW * 0.8f);
        p.setColor(0xFF9DC07C);
        c.drawLine(17, 41, 15, 53, p);
        c.drawLine(19, 41, 21, 52, p);
        c.restoreToCount(save);
        Toon.line(p, LW);
        c.drawPath(path, p);
        Toon.detailLine(p, LW * 0.6f, 0, 0x55);
        c.drawLine(4.5f, 41, 31.5f, 41, p);
        r.set(10, 31.5f, 26, 35);
        Toon.oval(c, p, r, 0xFFEAF5F8, LW);
        Toon.fill(p, 0xCCFFFFFF);
        r.set(6, 40, 9, 47);
        c.drawOval(r, p);
    }

    // ── 벽 소품 ──
    /** 아치 창문: 노란 나무틀 + 두 칸 유리 + 아래 꽃덤불 */
    private void drawArchWindow(Canvas c, Paint p, Path path, RectF r) {
        int frame = 0xFFF6D08E;
        path.reset();
        path.moveTo(2, 44);
        path.lineTo(2, 16);
        path.cubicTo(2, 5, 10, 2, 20, 2);
        path.cubicTo(30, 2, 38, 5, 38, 16);
        path.lineTo(38, 44);
        path.close();
        Toon.shape(c, p, path, frame, LW);
        Toon.dashArc(c, p, new RectF(4.5f, 4, 35.5f, 26), 195, 150, LW);
        for (int side = 0; side < 2; side++) {
            float l = side == 0 ? 6.5f : 21.5f, rr = side == 0 ? 18.5f : 33.5f;
            path.reset();
            path.moveTo(l, 40);
            path.lineTo(l, 15);
            if (side == 0) path.cubicTo(l, 9, 12, 6.5f, rr, 6.5f);
            else path.cubicTo(l, 6.5f, 28, 6.5f, rr, 15);
            path.lineTo(rr, 40);
            path.close();
            if (side == 1) {
                path.reset();
                path.moveTo(l, 40);
                path.lineTo(l, 6.5f);
                path.cubicTo(28, 6.5f, rr, 9, rr, 15);
                path.lineTo(rr, 40);
                path.close();
            }
            Toon.fill(p, 0xFFF4F8EA);
            c.drawPath(path, p);
            int save = c.save();
            c.clipPath(path);
            // 꽃덤불
            Toon.fill(p, Toon.SAGE);
            for (float bx = l - 1; bx < rr + 3; bx += 4.2f) c.drawCircle(bx, 37, 4, p);
            Toon.fill(p, Toon.LEAF);
            for (float bx = l + 1; bx < rr + 3; bx += 5) c.drawCircle(bx, 40.5f, 3.6f, p);
            Toon.flower(c, p, l + 3.5f, 35, 1.5f, Toon.PEACH, LW * 0.5f);
            Toon.flower(c, p, l + 8.5f, 37.5f, 1.4f, Toon.BUTTER, LW * 0.5f);
            c.restoreToCount(save);
            Toon.line(p, LW);
            c.drawPath(path, p);
        }
        // 창턱
        r.set(0, 40.5f, 40, 45.5f);
        Toon.roundRect(c, p, r, 2, frame, LW);
    }

    /** 잎 액자: 못에 건 크림색 액자 + 큰 잎 한 장 */
    private void drawLeafFrame(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.7f);
        p.setColor(Toon.LINE_SOFT);
        c.drawLine(17, 3, 6, 12, p);
        c.drawLine(17, 3, 28, 12, p);
        Toon.circle(c, p, 17, 3, 1.6f, Toon.WOOD_SHADE, LW * 0.8f);
        r.set(3, 10, 31, 42);
        Toon.roundRect(c, p, r, 2.5f, Toon.WOOD_LIGHT, LW);
        r.set(7, 14, 27, 38);
        Toon.roundRect(c, p, r, 1.5f, CREAM, LW * 0.9f);
        Toon.dashLine(c, p, 5, 11.8f, 29, 11.8f, LW);
        // 큰 잎
        c.save();
        c.rotate(-18, 17, 26);
        path.reset();
        path.moveTo(17, 35);
        path.cubicTo(9, 31, 9, 20, 17, 16);
        path.cubicTo(25, 20, 25, 31, 17, 35);
        path.close();
        Toon.shape(c, p, path, Toon.SAGE, LW * 0.9f);
        Toon.detailLine(p, LW * 0.7f, 0, 0x77);
        c.drawLine(17, 34, 17, 18, p);
        c.drawLine(17, 28, 20.5f, 25, p);
        c.drawLine(17, 24, 13.5f, 21, p);
        c.restore();
    }

    // ── 바닥 소품 ──
    /** 물뿌리개: 연두 몸통 + 흰 띠 + 구멍 뚫린 꼭지 */
    private void drawCan(Canvas c, Paint p, Path path, RectF r) {
        int can = 0xFFC8DFB2;
        floorShadow(c, p, r, 6, 28, 25);
        r.set(11, 2.5f, 24, 15);
        Toon.line(p, LW * 3.2f);
        c.drawArc(r, 180, 180, false, p);
        p.setStrokeWidth(LW * 1.3f);
        p.setColor(can);
        c.drawArc(r, 180, 180, false, p);
        path.reset();
        path.moveTo(8, 17);
        path.lineTo(1.5f, 7.5f);
        path.lineTo(4.5f, 6);
        path.lineTo(10, 13.5f);
        path.close();
        Toon.shape(c, p, path, can, LW);
        c.save();
        c.rotate(-35, 1.5f, 5.5f);
        r.set(-2, 3.5f, 5, 7.5f);
        Toon.oval(c, p, r, 0xFFDDECCD, LW);
        c.restore();
        path.reset();
        r.set(6, 9, 28, 25);
        path.addRoundRect(r, 5, 5, Path.Direction.CW);
        Toon.fill(p, can);
        c.drawPath(path, p);
        r.set(19, 8, 34, 30);
        Toon.shade(c, p, path, r, 0xFFB4D29A);
        int save = c.save();
        c.clipPath(path);
        Toon.fill(p, WHITE);
        c.drawRect(5, 17.5f, 29, 20.5f, p);
        c.restoreToCount(save);
        Toon.line(p, LW);
        c.drawPath(path, p);
        Toon.dashLine(c, p, 9.5f, 12, 9.5f, 16, LW);
    }

    /** 버섯 의자 두 개: 노란 갓(흰 점) + 크림색 기둥 */
    private void drawMushrooms(Canvas c, Paint p, Path path, RectF r) {
        float[][] at = {{14, 1f}, {43, 0.92f}};
        for (float[] m : at) {
            float x = m[0], k = m[1];
            floorShadow(c, p, r, x - 11 * k, x + 11 * k, 32);
            r.set(x - 6 * k, 14, x + 6 * k, 32);
            Toon.roundRect(c, p, r, 4 * k, CREAM, LW);
            r.set(x - 13 * k, 4 + (1 - k) * 8, x + 13 * k, 20);
            Toon.oval(c, p, r, Toon.BUTTER, LW);
            path.reset();
            path.addOval(r, Path.Direction.CW);
            RectF sh = new RectF(x - 16 * k, 13, x + 16 * k, 26);
            Toon.shade(c, p, path, sh, Toon.BUTTER_SHADE);
            Toon.line(p, LW);
            c.drawOval(r, p);
            Toon.fill(p, WHITE);
            float cy = r.centerY();
            c.drawCircle(x - 6 * k, cy - 1.5f, 2.1f * k, p);
            c.drawCircle(x + 3 * k, cy - 3.2f, 1.7f * k, p);
            c.drawCircle(x + 7.5f * k, cy + 1.2f, 1.5f * k, p);
            c.drawCircle(x - 1 * k, cy + 2.4f, 1.3f * k, p);
            r.set(x - 10.5f * k, r.top + 2, x + 10.5f * k, cy + 3);
            Toon.dashArc(c, p, r, 200, 60, LW);
        }
    }

    /** 토피어리 화분: 동그랗게 다듬은 나무 + 리본 묶은 흰 천 화분 */
    private void drawTopiary(Canvas c, Paint p, Path path, RectF r) {
        floorShadow(c, p, r, 5, 29, 50.5f);
        // 줄기
        r.set(15.5f, 18, 18.5f, 36);
        Toon.roundRect(c, p, r, 1.5f, Toon.WOOD, LW);
        // 동그란 잎 덩어리 (가장자리가 몽글몽글)
        float cx = 17, cy = 14, rad = 11.5f;
        Toon.line(p, LW);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            c.drawCircle(cx + (float) Math.cos(a) * rad * 0.82f, cy + (float) Math.sin(a) * rad * 0.82f, 3.4f, p);
        }
        Toon.fill(p, 0xFFB2D28E);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            c.drawCircle(cx + (float) Math.cos(a) * rad * 0.82f, cy + (float) Math.sin(a) * rad * 0.82f, 3.4f, p);
        }
        c.drawCircle(cx, cy, rad * 0.86f, p);
        Toon.fill(p, 0xFF9DC47A);
        r.set(cx - 2, cy + 1, cx + 14, cy + 14);
        c.drawOval(r, p);
        Toon.fill(p, 0xFFB2D28E);
        c.drawCircle(cx - 1.5f, cy - 1.5f, rad * 0.7f, p);
        Toon.detailLine(p, LW * 0.7f, 0, 0x55);
        r.set(cx - 7, cy - 6, cx + 1, cy + 2);
        c.drawArc(r, 120, 120, false, p);
        r.set(cx, cy - 2, cx + 7, cy + 5);
        c.drawArc(r, -30, 120, false, p);
        Toon.dashArc(c, p, new RectF(cx - 9, cy - 9, cx + 5, cy + 5), 200, 70, LW);
        // 천 화분
        path.reset();
        path.moveTo(8, 34);
        path.quadTo(5, 42, 7, 48);
        path.quadTo(8, 51, 12, 51);
        path.lineTo(22, 51);
        path.quadTo(26, 51, 27, 48);
        path.quadTo(29, 42, 26, 34);
        path.quadTo(17, 37, 8, 34);
        path.close();
        Toon.shape(c, p, path, WHITE, LW);
        // 위 주름
        path.reset();
        path.moveTo(7, 34);
        path.lineTo(9, 29.5f);
        path.lineTo(12, 33);
        path.lineTo(15, 29);
        path.lineTo(17, 33);
        path.lineTo(19.5f, 29);
        path.lineTo(22, 33);
        path.lineTo(25, 29.5f);
        path.lineTo(27, 34);
        path.quadTo(17, 37.5f, 7, 34);
        path.close();
        Toon.shape(c, p, path, WHITE, LW);
        // 리본
        Toon.line(p, LW * 2.4f);
        c.drawLine(7.4f, 36.5f, 26.6f, 36.5f, p);
        p.setStrokeWidth(LW * 1.1f);
        p.setColor(Toon.PEACH);
        c.drawLine(7.4f, 36.5f, 26.6f, 36.5f, p);
        for (int k = -1; k <= 1; k += 2) {
            path.reset();
            path.moveTo(17, 36.5f);
            path.cubicTo(17 + k * 3, 32, 17 + k * 7.5f, 33.5f, 17 + k * 6, 37.5f);
            path.cubicTo(17 + k * 5, 39.5f, 17 + k * 2, 38.5f, 17, 36.5f);
            path.close();
            Toon.shape(c, p, path, Toon.PEACH, LW * 0.9f);
            path.reset();
            path.moveTo(17, 37);
            path.lineTo(17 + k * 4.5f, 43.5f);
            path.lineTo(17 + k * 2, 43);
            path.close();
            Toon.shape(c, p, path, Toon.PEACH, LW * 0.8f);
        }
        Toon.circle(c, p, 17, 36.8f, 1.6f, Toon.PEACH_SHADE, LW * 0.8f);
        Toon.dashLine(c, p, 9.5f, 40, 9.5f, 47, LW);
    }

    /** 유리 어항: 물 + 금붕어 + 조약돌 + 물풀 */
    private void drawFishbowl(Canvas c, Paint p, Path path, RectF r) {
        floorShadow(c, p, r, 6, 34, 34.5f);
        path.reset();
        path.moveTo(11, 4.5f);
        path.lineTo(29, 4.5f);
        path.cubicTo(42, 9, 41, 34, 20, 34);
        path.cubicTo(-1, 34, -2, 9, 11, 4.5f);
        path.close();
        Toon.fill(p, 0x99EFF8FB);
        c.drawPath(path, p);
        int save = c.save();
        c.clipPath(path);
        Toon.fill(p, 0xFFD3EAF3);
        c.drawRect(0, 11, 40, 36, p);
        Toon.detailLine(p, LW * 0.6f, 0, 0x44);
        c.drawLine(0, 11, 40, 11, p);
        // 조약돌
        int[] pebbles = {Toon.PINK, Toon.BUTTER, Toon.SAGE, Toon.SKY_SHADE, Toon.PEACH, Toon.LAVENDER};
        for (int i = 0; i < 9; i++) {
            float px = 7 + i * 3.4f, py = 31 + (i % 2) * 1.2f;
            r.set(px - 2, py - 1.5f, px + 2, py + 1.5f);
            Toon.oval(c, p, r, pebbles[i % pebbles.length], LW * 0.5f);
        }
        // 물풀
        Toon.line(p, LW * 0.9f);
        p.setColor(0xFF8DB36A);
        path.reset();
        path.moveTo(9, 31);
        path.quadTo(6, 24, 9.5f, 18);
        path.moveTo(11, 31);
        path.quadTo(13, 25, 11, 21);
        c.drawPath(path, p);
        c.restoreToCount(save);
        // 금붕어 (몸 + 꼬리 + 지느러미, 얼굴 없음)
        path.reset();
        path.moveTo(28.5f, 19);
        path.lineTo(33, 15.5f);
        path.quadTo(32, 19, 33, 22.5f);
        path.close();
        Toon.shape(c, p, path, 0xFFF7B48C, LW * 0.8f);
        r.set(17, 15.5f, 29.5f, 22.5f);
        Toon.oval(c, p, r, 0xFFF9C09C, LW * 0.8f);
        Toon.detailLine(p, LW * 0.5f, 0, 0x66);
        r.set(19.5f, 16.5f, 24.5f, 21.5f);
        c.drawArc(r, -60, 120, false, p);
        // 유리 테두리 + 입구
        Toon.line(p, LW);
        c.drawPath(bowlPath(path), p);
        r.set(10, 3, 30, 6.5f);
        Toon.oval(c, p, r, 0xFFEAF5F8, LW);
        Toon.fill(p, 0xCCFFFFFF);
        r.set(5, 13, 8, 22);
        c.drawOval(r, p);
    }

    private static Path bowlPath(Path path) {
        path.reset();
        path.moveTo(11, 4.5f);
        path.lineTo(29, 4.5f);
        path.cubicTo(42, 9, 41, 34, 20, 34);
        path.cubicTo(-1, 34, -2, 9, 11, 4.5f);
        path.close();
        return path;
    }
}
