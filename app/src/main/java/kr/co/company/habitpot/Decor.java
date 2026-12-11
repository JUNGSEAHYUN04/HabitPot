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
            new Decor("rug_stripe", "줄무늬 러그", SLOT_RUG, 2, "화분 아래 깔아 두는 포근한 러그", 46, 87, 108, 12),
            new Decor("chair", "나무 의자", SLOT_LEFT, 3, "물 주고 잠깐 쉬어 가는 의자", 8, 44, 44, 52),
            new Decor("lights", "전구 줄 조명", SLOT_HANG, 4, "베란다 위에 반짝이는 전구", 0, 0, 200, 22),
            new Decor("can", "물뿌리개", SLOT_RIGHT, 5, "꾸준한 정원사의 필수품", 168, 70, 28, 26),
            new Decor("window", "동그란 창문", SLOT_WALL, 5, "맑은 하늘이 보이는 창", 82, 4, 36, 36),
            new Decor("balloon", "초록 풍선", SLOT_HANG, 6, "기분 좋은 날 띄우는 풍선", 160, 2, 28, 46),
            new Decor("cat", "낮잠 고양이", SLOT_PET, 7, "햇볕 아래서 꾸벅꾸벅", 146, 76, 26, 20),
            new Decor("sofa", "초록 소파", SLOT_LEFT, 8, "푹신한 연두색 소파", 2, 48, 54, 48),
            new Decor("birdhouse", "새집", SLOT_WALL, 8, "작은 새가 놀러 오는 집", 86, 2, 28, 40),
            new Decor("rug_flower", "꽃무늬 러그", SLOT_RUG, 9, "꽃을 피운 정원사의 러그", 46, 87, 108, 12),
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
    public void draw(Canvas c, Paint p, Path path, RectF r) {
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.ROUND);
        switch (id) {
            case "rug_stripe": drawRug(c, p, r, 0xFFE6D3A8, 0xFFF4E8C8, 0xFF8DBF7B); break;
            case "rug_flower": drawRug(c, p, r, 0xFFF0C3CC, 0xFFFBE4E8, 0xFFE8587A); break;
            case "chair": drawChair(c, p, r); break;
            case "sofa": drawSofa(c, p, r); break;
            case "lights": drawLights(c, p, path); break;
            case "balloon": drawBalloon(c, p, path, r); break;
            case "star_lamp": drawStarLamp(c, p, path); break;
            case "can": drawCan(c, p, path, r); break;
            case "fountain": drawFountain(c, p, path, r); break;
            case "window": drawWindow(c, p, r); break;
            case "birdhouse": drawBirdhouse(c, p, path, r); break;
            case "cat": drawCat(c, p, path, r); break;
            case "puppy": drawPuppy(c, p, path, r); break;
            default: break;
        }
        p.setStyle(Paint.Style.FILL);
    }

    private static void stroke(Paint p, int color, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(width);
    }

    private static void fill(Paint p, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    private void drawRug(Canvas c, Paint p, RectF r, int base, int inner, int dot) {
        fill(p, base);
        r.set(0, 0, w, h);
        c.drawOval(r, p);
        fill(p, inner);
        r.set(7, 2.2f, w - 7, h - 2.2f);
        c.drawOval(r, p);
        fill(p, dot);
        for (int i = 0; i < 7; i++) {
            float cx = 24 + i * (w - 48) / 6f;
            c.drawCircle(cx, h / 2f, 1.5f, p);
        }
    }

    private void drawChair(Canvas c, Paint p, RectF r) {
        int wood = 0xFFC98C58, dark = 0xFFA96F40;
        fill(p, dark);
        r.set(8, 28, 11.5f, 52); c.drawRoundRect(r, 1.5f, 1.5f, p);
        r.set(32.5f, 28, 36, 52); c.drawRoundRect(r, 1.5f, 1.5f, p);
        fill(p, wood);
        r.set(6, 2, 38, 8); c.drawRoundRect(r, 3, 3, p);          // 등받이 위
        r.set(8, 6, 11.5f, 30); c.drawRect(r, p);
        r.set(32.5f, 6, 36, 30); c.drawRect(r, p);
        r.set(14, 8, 16.5f, 26); c.drawRect(r, p);                // 살
        r.set(20.75f, 8, 23.25f, 26); c.drawRect(r, p);
        r.set(27.5f, 8, 30, 26); c.drawRect(r, p);
        fill(p, 0xFFDDA572);
        r.set(3, 26, 41, 32); c.drawRoundRect(r, 2.5f, 2.5f, p);  // 앉는 판
        fill(p, 0xFFB5DA98);
        r.set(9, 21, 35, 27); c.drawRoundRect(r, 3, 3, p);        // 방석
    }

    private void drawSofa(Canvas c, Paint p, RectF r) {
        fill(p, 0xFF8A6A4A);
        r.set(8, 40, 11, 48); c.drawRect(r, p);
        r.set(43, 40, 46, 48); c.drawRect(r, p);
        fill(p, 0xFF94C57A);
        r.set(6, 6, 48, 30); c.drawRoundRect(r, 8, 8, p);          // 등받이
        fill(p, 0xFFB7DA9C);
        r.set(5, 24, 49, 40); c.drawRoundRect(r, 5, 5, p);         // 방석
        fill(p, 0xFF7FB463);
        r.set(0, 18, 11, 42); c.drawRoundRect(r, 5, 5, p);         // 팔걸이
        r.set(43, 18, 54, 42); c.drawRoundRect(r, 5, 5, p);
        fill(p, 0x33FFFFFF);
        r.set(10, 9, 44, 14); c.drawRoundRect(r, 3, 3, p);
        fill(p, 0xFFF6D36B);
        r.set(14, 16, 24, 26); c.drawRoundRect(r, 3, 3, p);        // 쿠션
    }

    private void drawLights(Canvas c, Paint p, Path path) {
        stroke(p, 0xFF5E6B5F, 0.8f);
        path.reset();
        path.moveTo(0, 3);
        path.quadTo(50, 20, 100, 3);
        path.quadTo(150, 20, 200, 3);
        c.drawPath(path, p);
        int[] colors = {0xFFF6CF57, 0xFFF29BB0, 0xFF9AD4B0, 0xFFF6B26B};
        int k = 0;
        for (int half = 0; half < 2; half++) {
            for (int i = 1; i <= 4; i++) {
                float t = i / 5f;
                float x = half * 100 + 100 * t;
                float y = (1 - t) * (1 - t) * 3 + 2 * (1 - t) * t * 20 + t * t * 3;  // 2차 베지어
                fill(p, 0x33FFF3B0);
                c.drawCircle(x, y + 4, 5.5f, p);
                fill(p, colors[k++ % colors.length]);
                c.drawCircle(x, y + 4, 2.8f, p);
                fill(p, 0xFF5E6B5F);
                c.drawRect(x - 0.9f, y, x + 0.9f, y + 1.8f, p);
            }
        }
    }

    private void drawBalloon(Canvas c, Paint p, Path path, RectF r) {
        stroke(p, 0xFF9AA39B, 0.7f);
        path.reset();
        path.moveTo(14, 28);
        path.cubicTo(10, 34, 18, 38, 13, 46);
        c.drawPath(path, p);
        fill(p, 0xFF6DBB72);
        r.set(3, 1, 25, 27); c.drawOval(r, p);
        fill(p, 0xFF5AA45F);
        path.reset();
        path.moveTo(12, 26.5f); path.lineTo(16, 26.5f); path.lineTo(14, 29.5f); path.close();
        c.drawPath(path, p);
        fill(p, 0x55FFFFFF);
        r.set(8, 5, 13, 12); c.drawOval(r, p);
    }

    private void drawStarLamp(Canvas c, Paint p, Path path) {
        stroke(p, 0xFF5E6B5F, 0.8f);
        c.drawLine(12, 0, 12, 20, p);
        fill(p, 0x40FFE79A);
        c.drawCircle(12, 30, 12, p);
        fill(p, 0xFFF6CF57);
        star(path, 12, 30, 10, 4.3f);
        c.drawPath(path, p);
    }

    private static void star(Path path, float cx, float cy, float outer, float inner) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5;
            float rr = i % 2 == 0 ? outer : inner;
            float x = cx + (float) (Math.cos(a) * rr), y = cy - (float) (Math.sin(a) * rr);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }

    private void drawCan(Canvas c, Paint p, Path path, RectF r) {
        stroke(p, 0xFF5B95BD, 2.2f);
        r.set(7, 2, 21, 16);
        c.drawArc(r, 180, 180, false, p);                          // 손잡이
        p.setStrokeWidth(2.6f);
        c.drawLine(4, 16, -1, 7, p);                               // 주둥이
        fill(p, 0xFF7DB3D8);
        r.set(4, 9, 24, 26); c.drawRoundRect(r, 4, 4, p);
        fill(p, 0xFF5B95BD);
        r.set(-3, 5, 2, 8); c.drawOval(r, p);
        fill(p, 0x44FFFFFF);
        r.set(7, 12, 10, 22); c.drawRoundRect(r, 1.5f, 1.5f, p);
    }

    private void drawFountain(Canvas c, Paint p, Path path, RectF r) {
        stroke(p, 0xFF7FC0E6, 1.4f);
        path.reset();
        path.moveTo(22, 12); path.quadTo(12, 6, 8, 26);
        path.moveTo(22, 12); path.quadTo(32, 6, 36, 26);
        c.drawPath(path, p);
        fill(p, 0xFFBFC9C3);
        r.set(19, 14, 25, 34); c.drawRect(r, p);
        r.set(12, 12, 32, 17); c.drawRoundRect(r, 2.5f, 2.5f, p);
        fill(p, 0xFFAEB9B2);
        r.set(2, 28, 42, 42); c.drawRoundRect(r, 6, 6, p);
        fill(p, 0xFF9CCFEF);
        r.set(6, 29, 38, 34); c.drawOval(r, p);
        fill(p, 0xFF9CCFEF);
        c.drawCircle(22, 9, 2.2f, p);
    }

    private void drawWindow(Canvas c, Paint p, RectF r) {
        float cx = w / 2f, cy = h / 2f, rad = w / 2f - 1.5f;
        fill(p, 0xFFCFE8F7);
        c.drawCircle(cx, cy, rad, p);
        fill(p, 0xFFF6D36B);
        c.drawCircle(cx + 7, cy - 7, 4, p);
        fill(p, 0xFFFFFFFF);
        r.set(cx - 12, cy + 1, cx + 2, cy + 7); c.drawRoundRect(r, 3, 3, p);
        c.drawCircle(cx - 7, cy + 1, 4, p);
        stroke(p, 0xFFFFFFFF, 1.6f);
        c.drawLine(cx, cy - rad, cx, cy + rad, p);
        c.drawLine(cx - rad, cy, cx + rad, cy, p);
        stroke(p, 0xFFC9A27A, 3f);
        c.drawCircle(cx, cy, rad, p);
    }

    private void drawBirdhouse(Canvas c, Paint p, Path path, RectF r) {
        stroke(p, 0xFF8A6A4A, 1f);
        c.drawLine(14, 0, 14, 6, p);
        fill(p, 0xFFF2D49B);
        r.set(4, 14, 24, 36); c.drawRect(r, p);
        fill(p, 0xFFC96F4A);
        path.reset();
        path.moveTo(0, 16); path.lineTo(14, 4); path.lineTo(28, 16); path.close();
        c.drawPath(path, p);
        fill(p, 0xFF5A3E2B);
        c.drawCircle(14, 23, 3.4f, p);
        stroke(p, 0xFF8A6A4A, 1.4f);
        c.drawLine(14, 30, 14, 33, p);
        fill(p, 0xFF8DBF7B);
        r.set(2, 36, 26, 39); c.drawRoundRect(r, 1.5f, 1.5f, p);
    }

    private void drawCat(Canvas c, Paint p, Path path, RectF r) {
        int fur = 0xFFF0B46A, dark = 0xFFD99547;
        stroke(p, dark, 2.6f);
        path.reset();
        path.moveTo(23, 16); path.quadTo(27, 8, 21, 6);
        c.drawPath(path, p);                                       // 꼬리
        fill(p, fur);
        r.set(6, 7, 25, 20); c.drawOval(r, p);                     // 몸
        c.drawCircle(7.5f, 12, 6, p);                              // 머리
        path.reset();
        path.moveTo(2.5f, 9); path.lineTo(3, 3.5f); path.lineTo(7, 7); path.close();
        path.moveTo(8, 6.5f); path.lineTo(11.5f, 3.5f); path.lineTo(12.5f, 9); path.close();
        c.drawPath(path, p);                                       // 귀
        stroke(p, 0xFF5A3E2B, 0.7f);
        r.set(3.5f, 11, 6.5f, 13.5f); c.drawArc(r, 20, 140, false, p);
        r.set(8.5f, 11, 11.5f, 13.5f); c.drawArc(r, 20, 140, false, p);
        fill(p, 0x66F29BB0);
        c.drawCircle(4, 14.5f, 1.3f, p);
        c.drawCircle(11, 14.5f, 1.3f, p);
        stroke(p, dark, 0.8f);
        c.drawLine(15, 10, 15, 14, p);
        c.drawLine(18.5f, 9.5f, 18.5f, 13.5f, p);
    }

    private void drawPuppy(Canvas c, Paint p, Path path, RectF r) {
        int body = 0xFFA8CF7A, ear = 0xFF8DBB60;
        fill(p, body);
        r.set(6, 14, 20, 24); c.drawOval(r, p);                    // 몸
        c.drawCircle(11, 10, 8, p);                                // 머리
        fill(p, ear);
        r.set(1.5f, 4, 6.5f, 13); c.drawOval(r, p);
        r.set(15.5f, 4, 20.5f, 13); c.drawOval(r, p);
        fill(p, 0xFF2E3A2F);
        c.drawCircle(8, 9.5f, 1.1f, p);
        c.drawCircle(14, 9.5f, 1.1f, p);
        fill(p, 0x8890B868);
        c.drawCircle(6.2f, 12, 1.8f, p);
        c.drawCircle(15.8f, 12, 1.8f, p);
        stroke(p, 0xFF2E3A2F, 0.8f);
        r.set(9, 9.5f, 13, 13.2f); c.drawArc(r, 20, 140, false, p);
    }
}
