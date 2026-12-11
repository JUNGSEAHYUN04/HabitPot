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
            new Decor("rug_stripe", "줄무늬 러그", SLOT_RUG, 2, "화분 아래 깔아 두는 포근한 러그", 46, 70, 100, 44),
            new Decor("chair", "나무 의자", SLOT_LEFT, 3, "물 주고 잠깐 쉬어 가는 의자", 8, 44, 44, 52),
            new Decor("lights", "전구 줄 조명", SLOT_HANG, 4, "베란다 위에 반짝이는 전구", 0, 0, 200, 22),
            new Decor("can", "물뿌리개", SLOT_RIGHT, 5, "꾸준한 정원사의 필수품", 168, 70, 28, 26),
            new Decor("window", "동그란 창문", SLOT_WALL, 5, "맑은 하늘이 보이는 창", 82, 4, 36, 36),
            new Decor("balloon", "초록 풍선", SLOT_HANG, 6, "기분 좋은 날 띄우는 풍선", 160, 2, 28, 46),
            new Decor("cat", "낮잠 고양이", SLOT_PET, 7, "햇볕 아래서 꾸벅꾸벅", 146, 76, 26, 20),
            new Decor("sofa", "초록 소파", SLOT_LEFT, 8, "푹신한 연두색 소파", 2, 48, 54, 48),
            new Decor("birdhouse", "새집", SLOT_WALL, 8, "작은 새가 놀러 오는 집", 86, 2, 28, 40),
            new Decor("rug_flower", "꽃무늬 러그", SLOT_RUG, 9, "꽃을 피운 정원사의 러그", 46, 70, 100, 44),
            new Decor("fountain", "작은 분수", SLOT_RIGHT, 9, "졸졸 흐르는 물소리", 154, 54, 44, 42),
            new Decor("star_lamp", "별 조명", SLOT_HANG, 10, "밤에도 빛나는 별", 166, 0, 24, 42),
            new Decor("puppy", "연두 강아지", SLOT_PET, 10, "베란다를 지키는 친구", 146, 72, 24, 24));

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
    /** 지역 좌표 기준 외곽선 굵기 */
    private static final float LW = 0.95f;
    private static final float DW = 0.9f;   // 점선 하이라이트 굵기

    public void draw(Canvas c, Paint p, Path path, RectF r) {
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.ROUND);
        switch (id) {
            case "rug_stripe": drawRugStripe(c, p, path, r); break;
            case "rug_flower": drawRugFlower(c, p, path, r); break;
            case "chair": drawChair(c, p, path, r); break;
            case "sofa": drawSofa(c, p, path, r); break;
            case "lights": drawLights(c, p, path, r); break;
            case "balloon": drawBalloon(c, p, path, r); break;
            case "star_lamp": drawStarLamp(c, p, path, r); break;
            case "can": drawCan(c, p, path, r); break;
            case "fountain": drawFountain(c, p, path, r); break;
            case "window": drawWindow(c, p, path, r); break;
            case "birdhouse": drawBirdhouse(c, p, path, r); break;
            case "cat": drawCat(c, p, path, r); break;
            case "puppy": drawPuppy(c, p, path, r); break;
            default: break;
        }
        Toon.fill(p, 0);
        p.setPathEffect(null);
    }

    /** 다리 아래 납작한 그림자 */
    private void floorShadow(Canvas c, Paint p, RectF r, float l, float rr, float y) {
        r.set(l, y - 2.2f, rr, y + 2.2f);
        Toon.shadow(c, p, r);
    }

    // ── 공통 잔디테일 ──
    /** 나뭇결: 가로로 짧게 끊긴 반투명 진한 선 몇 줄 */
    private static void grainH(Canvas c, Paint p, float l, float t, float rr, float b, int wood) {
        Toon.detailLine(p, LW * 0.6f, wood, 0x80);
        float h = b - t;
        c.drawLine(l + (rr - l) * 0.12f, t + h * 0.35f, l + (rr - l) * 0.45f, t + h * 0.35f, p);
        c.drawLine(l + (rr - l) * 0.55f, t + h * 0.62f, l + (rr - l) * 0.86f, t + h * 0.62f, p);
    }

    /** 나뭇결: 세로 */
    private static void grainV(Canvas c, Paint p, float l, float t, float rr, float b, int wood) {
        Toon.detailLine(p, LW * 0.6f, wood, 0x80);
        float w = rr - l;
        c.drawLine(l + w * 0.4f, t + (b - t) * 0.15f, l + w * 0.4f, t + (b - t) * 0.45f, p);
        c.drawLine(l + w * 0.65f, t + (b - t) * 0.55f, l + w * 0.65f, t + (b - t) * 0.85f, p);
    }

    /** 바느질 점선 (진한 톤) */
    private static void stitch(Canvas c, Paint p, Path path, int color) {
        Toon.detailLine(p, LW * 0.55f, color, 0x99);
        p.setPathEffect(new android.graphics.DashPathEffect(new float[]{1.2f, 1.1f}, 0));
        c.drawPath(path, p);
        p.setPathEffect(null);
    }

    // 러그: 위에서 내려다본 타원 + 술
    private void drawRugStripe(Canvas c, Paint p, Path path, RectF r) {
        int base = 0xFFF6E2B6;
        tassels(c, p, base);
        r.set(4, 2, w - 4, h - 2);
        Toon.oval(c, p, r, base, LW);
        int[] rings = {Toon.SAGE, 0xFFFFF3D8, Toon.PEACH, 0xFFFFF3D8, Toon.BUTTER};
        for (int i = 0; i < rings.length; i++) {
            float in = 7 + i * 5.2f, inY = 3.2f + i * 2.9f;
            r.set(4 + in, 2 + inY, w - 4 - in, h - 2 - inY);
            Toon.fill(p, rings[i]);
            c.drawOval(r, p);
        }
        // 짠 결: 작은 V 무늬가 한 바퀴
        Toon.detailLine(p, LW * 0.5f, Toon.SAGE, 0x99);
        for (int i = 0; i < 22; i++) {
            double a = Math.PI * 2 * i / 22;
            float cx = w / 2f + (float) Math.cos(a) * (w / 2f - 14.5f), cy = h / 2f + (float) Math.sin(a) * (h / 2f - 7.2f);
            c.drawLine(cx - 0.9f, cy - 0.6f, cx, cy + 0.4f, p);
            c.drawLine(cx, cy + 0.4f, cx + 0.9f, cy - 0.6f, p);
        }
        r.set(8, 4.2f, w - 8, h - 4.2f);
        path.reset();
        path.addOval(r, Path.Direction.CW);
        stitch(c, p, path, base);
    }

    private void drawRugFlower(Canvas c, Paint p, Path path, RectF r) {
        int base = 0xFFF4B9BC;
        tassels(c, p, base);
        r.set(4, 2, w - 4, h - 2);
        Toon.oval(c, p, r, base, LW);
        // 물결 테두리 (작은 원 반쪽이 한 바퀴)
        Toon.fill(p, 0xFFFBD3D3);
        for (int i = 0; i < 30; i++) {
            double a = Math.PI * 2 * i / 30;
            c.drawCircle(w / 2f + (float) Math.cos(a) * (w / 2f - 9), h / 2f + (float) Math.sin(a) * (h / 2f - 5), 2.1f, p);
        }
        r.set(13, 7, w - 13, h - 7);
        Toon.oval(c, p, r, 0xFFFFF4EA, LW * 0.8f);
        r.set(16, 8.6f, w - 16, h - 8.6f);
        path.reset();
        path.addOval(r, Path.Direction.CW);
        stitch(c, p, path, base);
        int[] petals = {Toon.BUTTER, Toon.SKY, Toon.PINK, Toon.LAVENDER, Toon.PEACH, Toon.SKY};
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            float fx = w / 2f + (float) Math.cos(a) * (w / 2f - 27), fy = h / 2f + (float) Math.sin(a) * (h / 2f - 14);
            leafPair(c, p, fx, fy + 1.6f, 1.6f);
            Toon.flower(c, p, fx, fy, 1.9f, petals[i], LW * 0.55f);
        }
        leafPair(c, p, w / 2f, h / 2f + 2.2f, 2.2f);
        Toon.flower(c, p, w / 2f, h / 2f, 2.6f, Toon.PINK, LW * 0.6f);
    }

    private static void leafPair(Canvas c, Paint p, float x, float y, float s) {
        RectF r = new RectF();
        for (int k = -1; k <= 1; k += 2) {
            r.set(x + k * s * 0.3f - s * 0.9f, y - s * 0.4f, x + k * s * 0.3f + s * 0.9f, y + s * 0.4f);
            c.save();
            c.rotate(k * 25, x, y);
            c.translate(k * s * 0.8f, 0);
            Toon.oval(c, p, r, Toon.LEAF, LW * 0.5f);
            c.restore();
        }
    }

    private void tassels(Canvas c, Paint p, int color) {
        Toon.line(p, LW * 1.1f, color);
        for (int i = -3; i <= 3; i++) {
            float y = h / 2f + i * 2.6f;
            float k = 1f - Math.abs(i) * 0.08f;
            c.drawLine(1, y, 6, y, p);
            c.drawLine(w - 6, y, w - 1, y, p);
            Toon.fill(p, color);
            c.drawCircle(1.2f * k, y, 0.9f, p);
            c.drawCircle(w - 1.2f * k, y, 0.9f, p);
            Toon.line(p, LW * 1.1f, color);
        }
    }

    /** 나무 의자: 둥근 등받이 살 + 꽃 조각 + 체크무늬 방석 */
    private void drawChair(Canvas c, Paint p, Path path, RectF r) {
        int wood = 0xFFC9A07C, woodD = 0xFFAD8462, woodL = 0xFFDEBF9C;
        floorShadow(c, p, r, 4, 40, 50.5f);
        // 뒷다리
        for (float lx : new float[]{9, 30}) {
            r.set(lx, 30, lx + 4.5f, 49);
            Toon.roundRect(c, p, r, 2, woodD, LW);
        }
        // 등받이 기둥 2개 + 위 가로대
        for (float lx : new float[]{6.5f, 33}) {
            r.set(lx, 6, lx + 4.5f, 31);
            Toon.roundRect(c, p, r, 2.2f, wood, LW);
            grainV(c, p, lx, 6, lx + 4.5f, 31, wood);
        }
        r.set(4.5f, 2.5f, 39.5f, 10.5f);
        Toon.roundRect(c, p, r, 4, wood, LW);
        grainH(c, p, 4.5f, 2.5f, 39.5f, 10.5f, wood);
        Toon.dashLine(c, p, 8, 4.4f, 16, 4.4f, LW);
        // 가운데 꽃 조각
        Toon.circle(c, p, 22, 6.5f, 2.6f, woodL, LW * 0.7f);
        Toon.flower(c, p, 22, 6.5f, 1.2f, Toon.PINK, LW * 0.45f);
        // 세로 살 3개
        for (float sx : new float[]{14, 20.3f, 26.6f}) {
            r.set(sx, 10, sx + 3.4f, 26);
            Toon.roundRect(c, p, r, 1.6f, woodL, LW * 0.85f);
        }
        // 앉는 판: 앞면 + 윗면
        r.set(3, 26, 41, 36);
        Toon.roundRect(c, p, r, 3.5f, woodD, LW);
        r.set(3, 26, 41, 32);
        Toon.roundRect(c, p, r, 3.5f, woodL, LW);
        grainH(c, p, 3, 32, 41, 36, woodD);
        // 앞다리
        for (float lx : new float[]{5.5f, 34}) {
            r.set(lx, 34, lx + 4.6f, 51);
            Toon.roundRect(c, p, r, 2, wood, LW);
            grainV(c, p, lx, 34, lx + 4.6f, 51, wood);
        }
        // 방석: 세이지 체크무늬 + 단추
        path.reset();
        r.set(8, 22.5f, 36, 31);
        path.addRoundRect(r, 4, 4, Path.Direction.CW);
        Toon.fill(p, Toon.SAGE);
        c.drawPath(path, p);
        c.save();
        c.clipPath(path);
        Toon.fill(p, 0x55FFFFFF);
        for (float x = 10; x < 36; x += 4.5f) c.drawRect(x, 22, x + 1.8f, 32, p);
        Toon.fill(p, 0x22FFFFFF);
        for (float y = 24; y < 31; y += 3.5f) c.drawRect(8, y, 36, y + 1.4f, p);
        c.restore();
        Toon.line(p, LW, Toon.SAGE);
        c.drawPath(path, p);
        r.set(10, 24.3f, 34, 29.2f);
        path.reset();
        path.addRoundRect(r, 2.6f, 2.6f, Path.Direction.CW);
        stitch(c, p, path, Toon.SAGE);
        Toon.circle(c, p, 22, 26.7f, 0.9f, Toon.SAGE_SHADE, LW * 0.6f);
    }

    /** 세이지 소파: 단추 박힌 등받이 + 둥근 팔걸이 + 꽃무늬 쿠션 */
    private void drawSofa(Canvas c, Paint p, Path path, RectF r) {
        int sofa = 0xFFBBD49C, sofaD = 0xFF9DBC7D, sofaL = 0xFFD2E4B6;
        floorShadow(c, p, r, 3, 51, 46.5f);
        for (float lx : new float[]{8, 41.5f}) {
            r.set(lx, 37, lx + 4.5f, 47);
            Toon.roundRect(c, p, r, 2, 0xFFAD8462, LW);
        }
        // 등받이
        r.set(6, 4, 48, 29);
        Toon.roundRect(c, p, r, 9, sofa, LW);
        r.set(8, 6, 46, 27);
        path.reset();
        path.addRoundRect(r, 7.5f, 7.5f, Path.Direction.CW);
        stitch(c, p, path, sofa);
        Toon.detailLine(p, LW * 0.6f, sofa, 0x77);               // 세로 주름 (채널 등받이)
        for (float bx : new float[]{17, 27, 37}) c.drawLine(bx, 9, bx, 21, p);
        Toon.dashLine(c, p, 13, 7.6f, 24, 7.2f, LW);
        // 앉는 부분 앞면 + 방석 두 개
        r.set(5, 26, 49, 40);
        Toon.roundRect(c, p, r, 5, sofaD, LW);
        r.set(9, 22.5f, 27.6f, 33);
        Toon.roundRect(c, p, r, 4.2f, sofaL, LW);
        r.set(26.4f, 22.5f, 45, 33);
        Toon.roundRect(c, p, r, 4.2f, sofaL, LW);
        Toon.dashLine(c, p, 12, 24.8f, 20, 24.8f, LW);
        Toon.dashLine(c, p, 29.4f, 24.8f, 37.4f, 24.8f, LW);
        // 팔걸이 (말린 모양)
        for (int side = 0; side < 2; side++) {
            float l = side == 0 ? 0 : 43;
            r.set(l, 16, l + 11, 41);
            Toon.roundRect(c, p, r, 5.5f, sofa, LW);
            r.set(l + 1.6f, 17, l + 9.4f, 24.6f);
            Toon.oval(c, p, r, sofaL, LW * 0.8f);
            Toon.detailLine(p, LW * 0.6f, sofa, 0x88);
            r.set(l + 3.4f, 18.8f, l + 7.6f, 22.8f);
            c.drawArc(r, 120, 260, false, p);
        }
        // 쿠션: 버터색, 작은 꽃무늬
        path.reset();
        path.moveTo(13, 12.5f);
        path.quadTo(19, 10.5f, 25, 12.5f);
        path.quadTo(26.5f, 18, 25, 23.5f);
        path.quadTo(19, 25.5f, 13, 23.5f);
        path.quadTo(11.5f, 18, 13, 12.5f);
        path.close();
        Toon.shape(c, p, path, Toon.BUTTER, LW);
        Toon.flower(c, p, 19, 18, 1.4f, Toon.PINK, LW * 0.45f);
        Toon.fill(p, Toon.detail(Toon.BUTTER, 0x77));
        c.drawCircle(15.4f, 15, 0.5f, p);
        c.drawCircle(22.8f, 21.4f, 0.5f, p);
    }

    /** 전구 줄: 늘어진 줄 + 유리 전구(빛 번짐, 필라멘트, 반사) */
    private void drawLights(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.8f);
        p.setColor(0xFF8A6A55);
        path.reset();
        path.moveTo(0, 3);
        path.quadTo(50, 18, 100, 3);
        path.quadTo(150, 18, 200, 3);
        c.drawPath(path, p);
        int[] colors = {0xFFFFE08F, 0xFFF9B9C4, 0xFFC5E0A8, 0xFFFFC9A0, 0xFFBFDDF0};
        int k = 0;
        for (int half = 0; half < 2; half++) {
            for (int i = 1; i <= 4; i++) {
                float t = i / 5f;
                float x = half * 100 + 100 * t;
                float y = (1 - t) * (1 - t) * 3 + 2 * (1 - t) * t * 18 + t * t * 3;
                int col = colors[k++ % colors.length];
                Toon.fill(p, (col & 0xFFFFFF) | 0x30000000);
                c.drawCircle(x, y + 7, 7.5f, p);
                Toon.fill(p, (col & 0xFFFFFF) | 0x40000000);
                c.drawCircle(x, y + 7, 5, p);
                path.reset();                                    // 물방울 모양 전구
                path.moveTo(x - 2.4f, y + 3.4f);
                path.lineTo(x + 2.4f, y + 3.4f);
                path.cubicTo(x + 4.4f, y + 6, x + 3.6f, y + 10.2f, x, y + 10.4f);
                path.cubicTo(x - 3.6f, y + 10.2f, x - 4.4f, y + 6, x - 2.4f, y + 3.4f);
                path.close();
                Toon.shape(c, p, path, col, LW * 0.8f);
                Toon.detailLine(p, LW * 0.5f, col, 0x99);
                c.drawLine(x - 0.8f, y + 5, x - 0.8f, y + 7.4f, p);
                c.drawLine(x + 0.8f, y + 5, x + 0.8f, y + 7.4f, p);
                c.drawLine(x - 0.8f, y + 7.4f, x + 0.8f, y + 7.4f, p);
                Toon.fill(p, 0xE6FFFFFF);
                r.set(x - 2.6f, y + 5.4f, x - 1.4f, y + 8);
                c.drawOval(r, p);
                r.set(x - 1.9f, y + 0.6f, x + 1.9f, y + 3.8f);
                Toon.roundRect(c, p, r, 0.7f, 0xFFB79A82, LW * 0.7f);
                Toon.detailLine(p, LW * 0.45f, 0xFFB79A82, 0x99);
                c.drawLine(x - 1.4f, y + 2.2f, x + 1.4f, y + 2.2f, p);
            }
        }
    }

    /** 풍선: 광택 + 묶은 매듭 + 리본 */
    private void drawBalloon(Canvas c, Paint p, Path path, RectF r) {
        int col = 0xFFB9D79A;
        Toon.line(p, LW * 0.8f);
        p.setColor(0xFF9C8470);
        path.reset();
        path.moveTo(14, 29);
        path.cubicTo(10, 34, 18, 38, 13, 46);
        c.drawPath(path, p);
        path.reset();
        path.moveTo(14, 1);
        path.cubicTo(22, 1, 25.5f, 8, 25, 14);
        path.cubicTo(24.4f, 21, 19, 26.4f, 14, 27);
        path.cubicTo(9, 26.4f, 3.6f, 21, 3, 14);
        path.cubicTo(2.5f, 8, 6, 1, 14, 1);
        path.close();
        Toon.fill(p, col);
        c.drawPath(path, p);
        r.set(10, 9, 32, 34);
        Toon.shade(c, p, path, r, 0xFFA2C682);
        Toon.line(p, LW, col);
        c.drawPath(path, p);
        Toon.fill(p, 0xCCFFFFFF);
        r.set(6.4f, 5.2f, 10.4f, 11.6f);
        c.save();
        c.rotate(-25, 8.4f, 8.4f);
        c.drawOval(r, p);
        c.restore();
        c.drawCircle(9.6f, 13.6f, 0.9f, p);
        path.reset();                                            // 매듭
        path.moveTo(12, 26.4f); path.lineTo(16, 26.4f); path.lineTo(15, 29.4f); path.lineTo(13, 29.4f); path.close();
        Toon.shape(c, p, path, 0xFFA2C682, LW * 0.8f);
        path.reset();                                            // 리본
        path.moveTo(14, 31);
        path.lineTo(10.5f, 29); path.lineTo(10.5f, 33); path.close();
        path.moveTo(14, 31);
        path.lineTo(17.5f, 29); path.lineTo(17.5f, 33); path.close();
        Toon.shape(c, p, path, Toon.PINK, LW * 0.7f);
        Toon.circle(c, p, 14, 31, 0.9f, Toon.PINK, LW * 0.6f);
    }

    /** 별 조명: 둥근 별 + 안쪽 바느질 + 빛 번짐 + 구슬 */
    private void drawStarLamp(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.8f);
        p.setColor(0xFF9C8470);
        c.drawLine(12, 0, 12, 19, p);
        Toon.circle(c, p, 12, 12, 1.1f, Toon.PINK, LW * 0.5f);
        Toon.circle(c, p, 12, 15.5f, 1.1f, Toon.SKY, LW * 0.5f);
        Toon.fill(p, 0x33FFE08F);
        c.drawCircle(12, 30, 13, p);
        Toon.fill(p, 0x40FFE08F);
        c.drawCircle(12, 30, 9.5f, p);
        roundStar(path, 12, 30, 10, 5f);
        Toon.fill(p, 0xFFFFDE85);
        c.drawPath(path, p);
        r.set(12, 30, 26, 44);
        Toon.shade(c, p, path, r, 0xFFF6C95C);
        Toon.line(p, LW, 0xFFFFDE85);
        c.drawPath(path, p);
        roundStar(path, 12, 30.3f, 7, 3.5f);
        stitch(c, p, path, 0xFFFFDE85);
        Toon.fill(p, 0xCCFFFFFF);
        c.drawCircle(9.4f, 26.4f, 0.9f, p);
        c.drawCircle(10.8f, 25.2f, 0.5f, p);
    }

    /** 끝이 둥근 별 */
    private static void roundStar(Path path, float cx, float cy, float outer, float inner) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5;
            float rr = i % 2 == 0 ? outer : inner;
            float x = cx + (float) (Math.cos(a) * rr), y = cy - (float) (Math.sin(a) * rr);
            if (i == 0) path.moveTo(x, y);
            else {
                double pa = Math.PI / 2 + (i - 0.5) * Math.PI / 5;
                float pr = (i % 2 == 0 ? inner : outer) * 0.95f + (i % 2 == 0 ? outer : inner) * 0.05f;
                path.quadTo(cx + (float) (Math.cos(pa) * pr * 0.92f), cy - (float) (Math.sin(pa) * pr * 0.92f), x, y);
            }
        }
        path.close();
    }

    /** 물뿌리개: 하늘색 몸통 + 띠 + 구멍 뚫린 꼭지 + 잎 스티커 + 물방울 */
    private void drawCan(Canvas c, Paint p, Path path, RectF r) {
        int can = 0xFFB4D6EC, canD = 0xFF94BEDB, band = 0xFFF4E6C8;
        floorShadow(c, p, r, 3, 25, 25.5f);
        // 손잡이 (두 겹 선)
        r.set(9, 2.5f, 22, 16);
        Toon.line(p, 4.4f, can);
        c.drawArc(r, 180, 180, false, p);
        p.setStrokeWidth(2.4f);
        p.setColor(can);
        c.drawArc(r, 180, 180, false, p);
        // 주둥이
        path.reset();
        path.moveTo(6, 16.5f); path.lineTo(0, 7.5f); path.lineTo(2.4f, 6.2f); path.lineTo(8, 13.4f); path.close();
        Toon.shape(c, p, path, canD, LW);
        c.save();
        c.rotate(-35, -0.4f, 5.6f);
        r.set(-3.4f, 3.6f, 2.6f, 7.6f);
        Toon.oval(c, p, r, can, LW);
        Toon.fill(p, Toon.detail(can, 0xAA));
        c.drawCircle(-1.8f, 5f, 0.4f, p);
        c.drawCircle(-0.4f, 5.6f, 0.4f, p);
        c.drawCircle(1f, 5f, 0.4f, p);
        c.drawCircle(-0.4f, 4.3f, 0.4f, p);
        c.restore();
        // 몸통
        path.reset();
        r.set(4, 9, 25, 26);
        path.addRoundRect(r, 5, 5, Path.Direction.CW);
        Toon.fill(p, can);
        c.drawPath(path, p);
        r.set(17, 8, 30, 30);
        Toon.shade(c, p, path, r, canD);
        c.save();
        c.clipPath(path);
        Toon.fill(p, band);
        c.drawRect(3, 19, 26, 22, p);
        Toon.detailLine(p, LW * 0.6f, band, 0x99);
        c.drawLine(3, 19, 26, 19, p);
        c.drawLine(3, 22, 26, 22, p);
        c.restore();
        Toon.line(p, LW, can);
        c.drawPath(path, p);
        r.set(10, 7.6f, 19, 10.6f);
        Toon.oval(c, p, r, canD, LW * 0.8f);
        Toon.dashLine(c, p, 7, 12, 7, 17, LW);
        // 잎 스티커
        Toon.circle(c, p, 14.5f, 15, 2.6f, 0xFFFFF8EA, LW * 0.6f);
        r.set(13.2f, 13.8f, 15.8f, 16.2f);
        c.save();
        c.rotate(-35, 14.5f, 15);
        Toon.oval(c, p, r, Toon.LEAF, LW * 0.4f);
        c.restore();
        // 물방울
        path.reset();
        path.moveTo(-1.2f, 9.4f);
        path.quadTo(0.4f, 11.8f, -1.2f, 12.4f);
        path.quadTo(-2.8f, 11.8f, -1.2f, 9.4f);
        Toon.shape(c, p, path, can, LW * 0.5f);
    }

    /** 작은 분수: 돌 수반(돌 무늬) + 물결 + 물방울 + 연잎 */
    private void drawFountain(Canvas c, Paint p, Path path, RectF r) {
        int stone = 0xFFDCD8CE, stoneD = 0xFFC4BEB0, water = 0xFFB9DCEE;
        floorShadow(c, p, r, 2, 42, 41f);
        Toon.line(p, 1.6f, water);
        path.reset();
        path.moveTo(22, 10); path.quadTo(12, 3.5f, 8.4f, 27);
        path.moveTo(22, 10); path.quadTo(32, 3.5f, 35.6f, 27);
        c.drawPath(path, p);
        p.setStrokeWidth(0.8f);
        p.setColor(0xFFE6F3FA);
        c.drawPath(path, p);
        r.set(2, 26, 42, 41);
        Toon.roundRect(c, p, r, 7, stoneD, LW);
        Toon.fill(p, Toon.detail(stone, 0x55));                  // 돌 무늬
        r.set(7, 34, 12, 36.4f); c.drawOval(r, p);
        r.set(30, 35.4f, 34, 37.6f); c.drawOval(r, p);
        r.set(19, 37, 22, 38.8f); c.drawOval(r, p);
        r.set(2, 23.5f, 42, 34);
        Toon.oval(c, p, r, stone, LW);
        r.set(6, 25.2f, 38, 32.4f);
        Toon.oval(c, p, r, water, LW * 0.7f);
        Toon.detailLine(p, LW * 0.6f, water, 0x88);              // 물결
        r.set(14, 27.2f, 22, 30.4f); c.drawArc(r, 200, 140, false, p);
        r.set(24, 28, 30, 30.6f); c.drawArc(r, 200, 140, false, p);
        r.set(30, 26.2f, 36.4f, 29.2f);                           // 연잎
        Toon.oval(c, p, r, Toon.LEAF, LW * 0.6f);
        Toon.flower(c, p, 32, 27.4f, 0.9f, Toon.PINK, LW * 0.4f);
        r.set(19, 13, 25, 29);
        Toon.roundRect(c, p, r, 2, stone, LW);
        r.set(12, 10.5f, 32, 17);
        Toon.oval(c, p, r, stone, LW);
        r.set(14.5f, 11.6f, 29.5f, 14.6f);
        Toon.oval(c, p, r, water, LW * 0.6f);
        Toon.circle(c, p, 22, 8, 2.4f, water, LW * 0.8f);
        Toon.fill(p, 0xE6FFFFFF);
        c.drawCircle(21.2f, 7.2f, 0.7f, p);
        for (float[] d : new float[][]{{6.4f, 20}, {37.6f, 21}, {10.4f, 14}}) {
            path.reset();
            path.moveTo(d[0], d[1] - 1.6f);
            path.quadTo(d[0] + 1.2f, d[1] + 0.2f, d[0], d[1] + 0.6f);
            path.quadTo(d[0] - 1.2f, d[1] + 0.2f, d[0], d[1] - 1.6f);
            Toon.shape(c, p, path, water, LW * 0.45f);
        }
    }

    /** 동그란 창문: 나무 틀(나뭇결) + 하늘·구름·언덕 + 아래 작은 꽃상자 */
    private void drawWindow(Canvas c, Paint p, Path path, RectF r) {
        int wood = 0xFFC9A07C;
        float cx = w / 2f, cy = h / 2f - 2f, rad = w / 2f - 2.5f;
        Toon.circle(c, p, cx, cy, rad, wood, LW);
        Toon.detailLine(p, LW * 0.6f, wood, 0x80);
        r.set(cx - rad + 1.4f, cy - rad + 1.4f, cx + rad - 1.4f, cy + rad - 1.4f);
        c.drawArc(r, 20, 40, false, p);
        c.drawArc(r, 150, 30, false, p);
        float in = rad - 3.2f;
        Toon.circle(c, p, cx, cy, in, Toon.SKY, LW * 0.8f);
        c.save();
        path.reset();
        path.addCircle(cx, cy, in, Path.Direction.CW);
        c.clipPath(path);
        Toon.circle(c, p, cx + 6, cy - 6, 3.2f, Toon.BUTTER, LW * 0.6f);
        Toon.fill(p, 0xFFFFFFFF);
        r.set(cx - 11, cy - 1.4f, cx + 1, cy + 3.4f); c.drawRoundRect(r, 2.4f, 2.4f, p);
        c.drawCircle(cx - 6, cy - 1.4f, 3.2f, p);
        c.drawCircle(cx - 2.6f, cy - 0.4f, 2.2f, p);
        Toon.circle(c, p, cx - 7, cy + in + 4, 9.4f, Toon.SAGE, LW * 0.6f);
        Toon.circle(c, p, cx + 8, cy + in + 6, 10.4f, 0xFFA9C98A, LW * 0.6f);
        c.restore();
        Toon.line(p, 2.4f, wood);
        c.drawLine(cx, cy - in, cx, cy + in, p);
        c.drawLine(cx - in, cy, cx + in, cy, p);
        p.setStrokeWidth(1.2f);
        p.setColor(wood);
        c.drawLine(cx, cy - in, cx, cy + in, p);
        c.drawLine(cx - in, cy, cx + in, cy, p);
        r.set(cx - in + 1.6f, cy - in + 1.6f, cx + in - 1.6f, cy + in - 1.6f);
        Toon.dashArc(c, p, r, 200, 60, LW);
        // 꽃상자
        float bt = cy + rad - 2.5f;
        r.set(cx - 11, bt, cx + 11, bt + 5.5f);
        Toon.roundRect(c, p, r, 1.6f, 0xFFAD8462, LW);
        grainH(c, p, cx - 11, bt, cx + 11, bt + 5.5f, 0xFFAD8462);
        Toon.flower(c, p, cx - 6, bt - 0.8f, 1.5f, Toon.PINK, LW * 0.45f);
        Toon.flower(c, p, cx + 0.5f, bt - 1.6f, 1.6f, Toon.BUTTER, LW * 0.45f);
        Toon.flower(c, p, cx + 6.5f, bt - 0.6f, 1.4f, Toon.LAVENDER, LW * 0.45f);
    }

    /** 새집: 비늘 지붕 + 나뭇결 몸통 + 둥근 구멍 + 횃대 + 잎 줄기 */
    private void drawBirdhouse(Canvas c, Paint p, Path path, RectF r) {
        int body = 0xFFFFE1A0, roof = 0xFFF2A9AE;
        Toon.line(p, LW * 0.8f);
        p.setColor(0xFF9C8470);
        c.drawLine(14, 0, 14, 6, p);
        path.reset();
        r.set(5, 13, 23, 35);
        path.addRoundRect(r, 3, 3, Path.Direction.CW);
        Toon.fill(p, body);
        c.drawPath(path, p);
        r.set(17, 10, 30, 40);
        Toon.shade(c, p, path, r, 0xFFF5CC7C);
        Toon.line(p, LW, body);
        c.drawPath(path, p);
        Toon.detailLine(p, LW * 0.55f, body, 0x77);               // 판자 이음새
        c.drawLine(11, 15, 11, 34, p);
        c.drawLine(17, 15, 17, 34, p);
        path.reset();                                                // 둥근 지붕
        path.moveTo(1, 17.5f);
        path.quadTo(0, 15, 2.5f, 13.4f);
        path.lineTo(12, 4.5f);
        path.quadTo(14, 3, 16, 4.5f);
        path.lineTo(25.5f, 13.4f);
        path.quadTo(28, 15, 27, 17.5f);
        path.close();
        Toon.shape(c, p, path, roof, LW);
        c.save();
        c.clipPath(path);
        Toon.detailLine(p, LW * 0.55f, roof, 0x88);                // 기와 비늘
        for (int row = 0; row < 3; row++) {
            float y = 8.5f + row * 3.6f;
            for (float x = 2 + (row % 2) * 1.8f; x < 27; x += 3.6f) {
                r.set(x, y - 1.8f, x + 3.6f, y + 1.8f);
                c.drawArc(r, 0, 180, false, p);
            }
        }
        c.restore();
        Toon.dashLine(c, p, 5.5f, 13.6f, 11.5f, 8, LW);
        Toon.circle(c, p, 14, 22.5f, 3.4f, 0xFF9A7258, LW * 0.8f);   // 구멍
        Toon.fill(p, 0x33FFFFFF);
        c.drawCircle(13, 21.5f, 1.2f, p);
        r.set(12.8f, 28.4f, 15.2f, 32.6f);
        Toon.roundRect(c, p, r, 1, 0xFFAD8462, LW * 0.7f);            // 횃대
        r.set(3, 34.5f, 25, 38.5f);
        Toon.roundRect(c, p, r, 2, 0xFFC9A07C, LW);
        grainH(c, p, 3, 34.5f, 25, 38.5f, 0xFFC9A07C);
        // 지붕 위 잎 줄기
        Toon.line(p, LW * 0.8f, Toon.LEAF);
        path.reset();
        path.moveTo(20, 9); path.quadTo(25, 4, 27.5f, 6.5f);
        c.drawPath(path, p);
        for (float[] l : new float[][]{{23, 5.8f, -20}, {26.2f, 5.2f, 30}}) {
            c.save();
            c.rotate(l[2], l[0], l[1]);
            r.set(l[0] - 1.6f, l[1] - 0.9f, l[0] + 1.6f, l[1] + 0.9f);
            Toon.oval(c, p, r, Toon.LEAF, LW * 0.5f);
            c.restore();
        }
    }

    /** 낮잠 고양이: 줄무늬 + 하얀 발·주둥이 + 귀 안쪽 분홍 */
    private void drawCat(Canvas c, Paint p, Path path, RectF r) {
        int fur = 0xFFF5B77E, furD = 0xFFE59B63, white = 0xFFFFF1E2;
        floorShadow(c, p, r, 2, 26, 19.5f);
        // 꼬리 (줄무늬)
        path.reset();
        path.moveTo(22, 16.5f); path.quadTo(28, 10, 22.5f, 6);
        Toon.line(p, 4.6f, fur);
        c.drawPath(path, p);
        p.setStrokeWidth(2.6f);
        p.setColor(fur);
        c.drawPath(path, p);
        Toon.detailLine(p, 1.1f, fur, 0xAA);
        c.drawLine(24.4f, 10.4f, 26, 11.6f, p);
        c.drawLine(23.4f, 7.4f, 24.6f, 8.6f, p);
        // 몸
        path.reset();
        r.set(5, 7.5f, 25, 20);
        path.addOval(r, Path.Direction.CW);
        Toon.fill(p, fur);
        c.drawPath(path, p);
        r.set(12, 14, 30, 26);
        Toon.shade(c, p, path, r, furD);
        Toon.line(p, LW, fur);
        c.drawPath(path, p);
        Toon.detailLine(p, 1f, fur, 0xAA);                         // 등 줄무늬
        c.drawLine(14, 8, 14.6f, 10.6f, p);
        c.drawLine(17.4f, 7.9f, 17.6f, 10.6f, p);
        c.drawLine(20.6f, 8.6f, 20.2f, 11.2f, p);
        // 앞발
        r.set(8.6f, 17.4f, 12.6f, 20.4f);
        Toon.oval(c, p, r, white, LW * 0.8f);
        r.set(12.4f, 17.6f, 16.4f, 20.6f);
        Toon.oval(c, p, r, white, LW * 0.8f);
        // 귀 + 머리
        path.reset();
        path.moveTo(2.2f, 9.5f); path.lineTo(2.8f, 3.4f); path.lineTo(6.8f, 6.6f); path.close();
        path.moveTo(8.4f, 6.4f); path.lineTo(12.2f, 3.4f); path.lineTo(12.8f, 9.5f); path.close();
        Toon.shape(c, p, path, fur, LW);
        Toon.fill(p, 0xFFF7B3B6);
        path.reset();
        path.moveTo(3.4f, 8f); path.lineTo(3.6f, 5.2f); path.lineTo(5.6f, 6.9f); path.close();
        path.moveTo(9.6f, 6.8f); path.lineTo(11.6f, 5.2f); path.lineTo(11.8f, 8); path.close();
        c.drawPath(path, p);
        Toon.circle(c, p, 7.5f, 12.2f, 6, fur, LW);
        Toon.detailLine(p, 0.9f, fur, 0xAA);                       // 이마 무늬
        c.drawLine(6.4f, 6.8f, 6.6f, 8.6f, p);
        c.drawLine(8.6f, 6.8f, 8.4f, 8.6f, p);
        r.set(4.4f, 13, 10.6f, 17.4f);
        Toon.fill(p, white);
        c.drawOval(r, p);
        // 감은 눈 + 코 + 볼 (동물이라 얼굴은 있다)
        Toon.line(p, 0.7f, fur);
        r.set(3.6f, 10.2f, 6.4f, 12.4f); c.drawArc(r, 20, 140, false, p);
        r.set(8.6f, 10.2f, 11.4f, 12.4f); c.drawArc(r, 20, 140, false, p);
        Toon.fill(p, 0xFFE99096);
        c.drawCircle(7.5f, 13.9f, 0.55f, p);
        Toon.blush(c, p, 3.6f, 11.4f, 14.4f, 1.1f, 0.7f, r);
        Toon.dashLine(c, p, 11, 8.4f, 16, 8.2f, LW);
        // zZ
        Toon.line(p, 0.7f);
        p.setColor(0xFF9C8470);
        path.reset();
        path.moveTo(13, 1); path.lineTo(15.5f, 1); path.lineTo(13, 3.5f); path.lineTo(15.5f, 3.5f);
        c.drawPath(path, p);
    }

    /** 연두 강아지: 늘어진 귀(안쪽 분홍) + 목줄 방울 + 발가락 선 */
    private void drawPuppy(Canvas c, Paint p, Path path, RectF r) {
        int body = 0xFFD8EAB5, shade = 0xFFBBD694;
        floorShadow(c, p, r, 4, 20, 23.5f);
        path.reset();
        r.set(5.5f, 13, 20.5f, 23.5f);
        path.addOval(r, Path.Direction.CW);
        Toon.fill(p, body);
        c.drawPath(path, p);
        r.set(13, 17, 24, 28);
        Toon.shade(c, p, path, r, shade);
        Toon.line(p, LW, body);
        c.drawPath(path, p);
        for (float px : new float[]{7.5f, 14.5f}) {
            r.set(px, 20, px + 4, 23.6f);
            Toon.oval(c, p, r, body, LW * 0.8f);
            Toon.detailLine(p, 0.5f, body, 0x99);
            c.drawLine(px + 1.4f, 22.2f, px + 1.4f, 23.4f, p);
            c.drawLine(px + 2.6f, 22.2f, px + 2.6f, 23.4f, p);
        }
        Toon.circle(c, p, 11, 9.5f, 7.6f, body, LW);
        Toon.dashLine(c, p, 6.4f, 5.4f, 9.4f, 3.4f, LW);
        for (int side = 0; side < 2; side++) {
            float l = side == 0 ? 1.2f : 15.6f;
            r.set(l, 3.5f, l + 5.2f, 13.5f);
            Toon.oval(c, p, r, shade, LW);
            r.set(l + 1.4f, 5.4f, l + 3.8f, 11.6f);
            Toon.fill(p, 0x80F7B3B6);
            c.drawOval(r, p);
        }
        // 목줄 + 방울
        r.set(6.4f, 15.2f, 15.6f, 17.4f);
        Toon.roundRect(c, p, r, 1.1f, Toon.PINK, LW * 0.7f);
        Toon.circle(c, p, 11, 18.4f, 1.3f, Toon.BUTTER, LW * 0.6f);
        // 얼굴 (동물)
        Toon.fill(p, 0xFF6E5140);
        r.set(7.6f, 8.2f, 9.2f, 10.4f); c.drawOval(r, p);
        r.set(12.8f, 8.2f, 14.4f, 10.4f); c.drawOval(r, p);
        r.set(10.1f, 11, 11.9f, 12.2f); c.drawOval(r, p);
        Toon.blush(c, p, 6.8f, 15.2f, 12.2f, 1.4f, 0.9f, r);
        Toon.fill(p, 0xFFFFFFFF);
        c.drawCircle(8.7f, 8.8f, 0.4f, p);
        c.drawCircle(13.9f, 8.8f, 0.4f, p);
    }
}
