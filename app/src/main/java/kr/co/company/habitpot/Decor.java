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
    private static final float LW = 1.3f;
    private static final float DW = 0.9f;   // 점선 하이라이트 굵기

    public void draw(Canvas c, Paint p, Path path, RectF r) {
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.ROUND);
        switch (id) {
            case "rug_stripe": drawRugStripe(c, p, r); break;
            case "rug_flower": drawRugFlower(c, p, r); break;
            case "chair": drawChair(c, p, path, r); break;
            case "sofa": drawSofa(c, p, r); break;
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

    // 러그: 위에서 내려다본 타원
    private void drawRugStripe(Canvas c, Paint p, RectF r) {
        tassels(c, p, 0xFFF0D49A);
        r.set(4, 2, w - 4, h - 2);
        Toon.oval(c, p, r, 0xFFF7E3B5, LW);
        r.set(12, 7, w - 12, h - 7);
        Toon.oval(c, p, r, Toon.SAGE, LW * 0.8f);
        r.set(19, 11, w - 19, h - 11);
        Toon.oval(c, p, r, 0xFFFFF1D2, LW * 0.8f);
        r.set(27, 15, w - 27, h - 15);
        Toon.oval(c, p, r, Toon.PEACH, LW * 0.8f);
        r.set(8, 4.6f, w - 8, h - 4.6f);
        Toon.dashArc(c, p, r, 0, 360, DW);
    }

    private void drawRugFlower(Canvas c, Paint p, RectF r) {
        tassels(c, p, 0xFFF3B7BC);
        r.set(4, 2, w - 4, h - 2);
        Toon.oval(c, p, r, Toon.PINK, LW);
        r.set(11, 6, w - 11, h - 6);
        Toon.oval(c, p, r, 0xFFFFF1E6, LW * 0.8f);
        r.set(8, 4.2f, w - 8, h - 4.2f);
        Toon.dashArc(c, p, r, 0, 360, DW);
        int[] petals = {Toon.BUTTER, Toon.SKY, Toon.PINK, Toon.LAVENDER, Toon.BUTTER, Toon.SKY};
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            float fx = w / 2f + (float) Math.cos(a) * (w / 2f - 26), fy = h / 2f + (float) Math.sin(a) * (h / 2f - 12);
            Toon.flower(c, p, fx, fy, 2.6f, petals[i], LW * 0.6f);
        }
        Toon.flower(c, p, w / 2f, h / 2f, 3.6f, Toon.PEACH, LW * 0.7f);
    }

    private void tassels(Canvas c, Paint p, int color) {
        Toon.line(p, LW * 0.8f);
        p.setColor(color);
        for (int i = -2; i <= 2; i++) {
            float y = h / 2f + i * 3.2f;
            c.drawLine(0.5f, y, 6, y, p);
            c.drawLine(w - 6, y, w - 0.5f, y, p);
        }
    }

    private void drawChair(Canvas c, Paint p, Path path, RectF r) {
        floorShadow(c, p, r, 4, 40, 50.5f);
        // 짧은 다리
        for (float lx : new float[]{7, 32}) {
            r.set(lx, 36, lx + 5, 51);
            Toon.roundRect(c, p, r, 2, Toon.WOOD_SHADE, LW);
        }
        // 등받이: 위가 둥근 판 + 세로 살
        path.reset();
        path.moveTo(7, 28);
        path.lineTo(7, 9);
        path.quadTo(7, 2, 14, 2);
        path.lineTo(30, 2);
        path.quadTo(37, 2, 37, 9);
        path.lineTo(37, 28);
        path.close();
        Toon.shape(c, p, path, Toon.WOOD, LW);
        r.set(11, 8, 33, 26);
        Toon.roundRect(c, p, r, 3, Toon.IVORY, LW * 0.8f);
        Toon.line(p, LW * 0.8f);
        p.setColor(Toon.LINE_SOFT);
        c.drawLine(18.3f, 9, 18.3f, 25, p);
        c.drawLine(25.7f, 9, 25.7f, 25, p);
        Toon.dashLine(c, p, 11, 4.6f, 33, 4.6f, DW);
        // 앉는 판: 윗면 + 앞면
        r.set(3, 27, 41, 40);
        Toon.roundRect(c, p, r, 4, Toon.WOOD_SHADE, LW);
        r.set(3, 27, 41, 35);
        Toon.roundRect(c, p, r, 4, Toon.WOOD_LIGHT, LW);
        // 방석
        r.set(9, 24.5f, 35, 33);
        Toon.roundRect(c, p, r, 4, Toon.SAGE, LW);
        Toon.dashLine(c, p, 13, 27, 31, 27, DW);
    }

    private void drawSofa(Canvas c, Paint p, RectF r) {
        floorShadow(c, p, r, 3, 51, 46.5f);
        for (float lx : new float[]{7, 42}) {
            r.set(lx, 38, lx + 5, 47);
            Toon.roundRect(c, p, r, 2, Toon.WOOD_SHADE, LW);
        }
        r.set(6, 4, 48, 28);
        Toon.roundRect(c, p, r, 9, Toon.SAGE, LW);                 // 등받이
        Toon.dashLine(c, p, 13, 8, 41, 8, DW);
        r.set(5, 24, 49, 41);
        Toon.roundRect(c, p, r, 5, Toon.SAGE_SHADE, LW);           // 앉는 부분 앞면
        r.set(9, 22, 27.5f, 33);
        Toon.roundRect(c, p, r, 4, 0xFFCDE2B2, LW);                // 방석 두 개
        r.set(26.5f, 22, 45, 33);
        Toon.roundRect(c, p, r, 4, 0xFFCDE2B2, LW);
        r.set(0, 17, 11, 41);
        Toon.roundRect(c, p, r, 5.5f, Toon.SAGE, LW);              // 팔걸이
        r.set(43, 17, 54, 41);
        Toon.roundRect(c, p, r, 5.5f, Toon.SAGE, LW);
        Toon.dashLine(c, p, 3.5f, 21, 7.5f, 21, DW);
        Toon.dashLine(c, p, 46.5f, 21, 50.5f, 21, DW);
        r.set(13, 12, 25, 24);
        Toon.roundRect(c, p, r, 4, Toon.BUTTER, LW);               // 쿠션
        Toon.fill(p, Toon.BUTTER_SHADE);
        c.drawCircle(19, 18, 1.2f, p);
    }

    private void drawLights(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW);
        p.setColor(Toon.LINE_SOFT);
        path.reset();
        path.moveTo(0, 3);
        path.quadTo(50, 18, 100, 3);
        path.quadTo(150, 18, 200, 3);
        c.drawPath(path, p);
        int[] colors = {Toon.BUTTER, Toon.PINK, Toon.SAGE, Toon.PEACH, Toon.SKY};
        int k = 0;
        for (int half = 0; half < 2; half++) {
            for (int i = 1; i <= 4; i++) {
                float t = i / 5f;
                float x = half * 100 + 100 * t;
                float y = (1 - t) * (1 - t) * 3 + 2 * (1 - t) * t * 18 + t * t * 3;  // 2차 베지어
                Toon.fill(p, 0x40FFF1B8);
                c.drawCircle(x, y + 6, 6.5f, p);
                Toon.circle(c, p, x, y + 6, 3.3f, colors[k++ % colors.length], LW);
                r.set(x - 1.8f, y, x + 1.8f, y + 3);
                Toon.roundRect(c, p, r, 0.8f, Toon.WOOD_SHADE, LW * 0.8f);
                Toon.fill(p, 0xCCFFFFFF);
                c.drawCircle(x - 1.1f, y + 5, 0.9f, p);
            }
        }
    }

    private void drawBalloon(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.8f);
        p.setColor(Toon.LINE_SOFT);
        path.reset();
        path.moveTo(14, 28);
        path.cubicTo(10, 34, 18, 38, 13, 46);
        c.drawPath(path, p);
        path.reset();
        path.moveTo(12, 26); path.lineTo(16, 26); path.lineTo(14, 29.5f); path.close();
        Toon.shape(c, p, path, Toon.SAGE_SHADE, LW * 0.8f);
        r.set(3, 1, 25, 27);
        Toon.oval(c, p, r, Toon.SAGE, LW);
        r.set(6, 4, 22, 22);
        Toon.dashArc(c, p, r, 190, 70, DW);
        Toon.fill(p, Toon.LINE);
        c.drawCircle(11, 14, 0.9f, p);
        c.drawCircle(17, 14, 0.9f, p);
        Toon.blush(c, p, 9, 19, 16.5f, 1.6f, 1f, r);
    }

    private void drawStarLamp(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.8f);
        p.setColor(Toon.LINE_SOFT);
        c.drawLine(12, 0, 12, 20, p);
        Toon.fill(p, 0x40FFE79A);
        c.drawCircle(12, 30, 12, p);
        roundStar(path, 12, 30, 10, 5f);
        Toon.shape(c, p, path, Toon.BUTTER, LW);
        Toon.fill(p, Toon.LINE);
        c.drawCircle(9.8f, 30, 0.8f, p);
        c.drawCircle(14.2f, 30, 0.8f, p);
        Toon.blush(c, p, 8.4f, 15.6f, 32, 1.2f, 0.8f, r);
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

    private void drawCan(Canvas c, Paint p, Path path, RectF r) {
        floorShadow(c, p, r, 3, 25, 25.5f);
        // 손잡이
        Toon.line(p, 4.2f);
        r.set(8, 2, 21, 16);
        c.drawArc(r, 180, 180, false, p);
        p.setStrokeWidth(2f);
        p.setColor(Toon.SKY_SHADE);
        c.drawArc(r, 180, 180, false, p);
        // 주둥이
        path.reset();
        path.moveTo(6, 15); path.lineTo(-1, 6); path.lineTo(1.6f, 4.6f); path.lineTo(8, 12); path.close();
        Toon.shape(c, p, path, Toon.SKY_SHADE, LW);
        r.set(-3.5f, 3, 3, 7.4f);
        Toon.oval(c, p, r, Toon.SKY, LW);
        // 몸통
        r.set(4, 9, 25, 26);
        Toon.roundRect(c, p, r, 5, Toon.SKY, LW);
        Toon.fill(p, Toon.SKY_SHADE);
        r.set(18, 10, 24, 25);
        c.drawRoundRect(r, 4, 4, p);
        Toon.line(p, LW);
        r.set(4, 9, 25, 26);
        c.drawRoundRect(r, 5, 5, p);
        Toon.dashLine(c, p, 7.5f, 12, 7.5f, 21, DW);
        // 잎 스티커
        Toon.circle(c, p, 13.5f, 18, 3.2f, Toon.CREAM, LW * 0.7f);
        Toon.fill(p, Toon.LEAF);
        r.set(12, 16.4f, 15, 19.6f);
        c.drawOval(r, p);
    }

    private void drawFountain(Canvas c, Paint p, Path path, RectF r) {
        floorShadow(c, p, r, 2, 42, 41f);
        // 물줄기
        Toon.line(p, 1.6f);
        p.setColor(Toon.SKY_SHADE);
        path.reset();
        path.moveTo(22, 10); path.quadTo(12, 4, 8, 27);
        path.moveTo(22, 10); path.quadTo(32, 4, 36, 27);
        c.drawPath(path, p);
        // 아래 수반: 앞면 + 윗면(물)
        r.set(2, 26, 42, 41);
        Toon.roundRect(c, p, r, 7, Toon.STONE_SHADE, LW);
        r.set(2, 24, 42, 34);
        Toon.oval(c, p, r, Toon.STONE, LW);
        r.set(6, 25.6f, 38, 32.4f);
        Toon.oval(c, p, r, Toon.SKY, LW * 0.7f);
        r.set(9, 26.8f, 35, 31.2f);
        Toon.dashArc(c, p, r, 200, 80, DW);
        // 기둥 + 위 그릇
        r.set(19, 13, 25, 29);
        Toon.roundRect(c, p, r, 2, Toon.STONE, LW);
        r.set(12, 11, 32, 17);
        Toon.oval(c, p, r, Toon.STONE, LW);
        Toon.circle(c, p, 22, 8.5f, 2.4f, Toon.SKY, LW * 0.8f);
    }

    private void drawWindow(Canvas c, Paint p, Path path, RectF r) {
        float cx = w / 2f, cy = h / 2f, rad = w / 2f - 1.5f;
        Toon.circle(c, p, cx, cy, rad, Toon.WOOD, LW);              // 나무 틀
        float in = rad - 3.2f;
        Toon.circle(c, p, cx, cy, in, Toon.SKY, LW * 0.8f);
        c.save();
        path.reset();
        path.addCircle(cx, cy, in, Path.Direction.CW);
        c.clipPath(path);
        Toon.circle(c, p, cx + 6.5f, cy - 6.5f, 3.6f, Toon.BUTTER, LW * 0.7f);
        Toon.fill(p, 0xFFFFFFFF);
        r.set(cx - 12, cy + 1.5f, cx + 3, cy + 7); c.drawRoundRect(r, 3, 3, p);
        c.drawCircle(cx - 6.5f, cy + 1.5f, 4, p);
        Toon.fill(p, Toon.SAGE);
        c.drawCircle(cx - 6, cy + in + 3, 9, p);
        c.drawCircle(cx + 8, cy + in + 5, 10, p);
        c.restore();
        Toon.line(p, 2.2f);
        p.setColor(Toon.WOOD);
        c.drawLine(cx, cy - in, cx, cy + in, p);
        c.drawLine(cx - in, cy, cx + in, cy, p);
        r.set(cx - rad + 1.6f, cy - rad + 1.6f, cx + rad - 1.6f, cy + rad - 1.6f);
        Toon.dashArc(c, p, r, 200, 70, DW);
    }

    private void drawBirdhouse(Canvas c, Paint p, Path path, RectF r) {
        Toon.line(p, LW * 0.8f);
        p.setColor(Toon.LINE_SOFT);
        c.drawLine(14, 0, 14, 6, p);
        r.set(5, 13, 23, 35);
        Toon.roundRect(c, p, r, 3, Toon.BUTTER, LW);                 // 몸통
        Toon.fill(p, Toon.BUTTER_SHADE);
        r.set(18, 14, 22.3f, 34.3f);
        c.drawRoundRect(r, 2, 2, p);
        Toon.line(p, LW);
        r.set(5, 13, 23, 35);
        c.drawRoundRect(r, 3, 3, p);
        path.reset();                                                // 둥근 지붕
        path.moveTo(1, 17);
        path.quadTo(0, 14.5f, 2.5f, 13);
        path.lineTo(12, 4.5f);
        path.quadTo(14, 3, 16, 4.5f);
        path.lineTo(25.5f, 13);
        path.quadTo(28, 14.5f, 27, 17);
        path.close();
        Toon.shape(c, p, path, Toon.PINK, LW);
        Toon.dashLine(c, p, 6, 13, 11.5f, 8.2f, DW);
        Toon.circle(c, p, 14, 22.5f, 3.3f, 0xFF8A6650, LW * 0.8f);   // 구멍
        Toon.line(p, LW);
        c.drawLine(14, 29, 14, 32, p);                                // 횃대
        r.set(3, 34.5f, 25, 38.5f);
        Toon.roundRect(c, p, r, 2, Toon.WOOD, LW);
        Toon.flower(c, p, 6.5f, 33.5f, 1.6f, Toon.PINK, LW * 0.5f);
    }

    private void drawCat(Canvas c, Paint p, Path path, RectF r) {
        floorShadow(c, p, r, 2, 26, 19.5f);
        // 꼬리
        Toon.line(p, 4.4f);
        path.reset();
        path.moveTo(22, 16); path.quadTo(27.5f, 10, 22.5f, 6.5f);
        c.drawPath(path, p);
        p.setStrokeWidth(2.2f);
        p.setColor(Toon.PEACH);
        c.drawPath(path, p);
        // 식빵처럼 웅크린 몸
        r.set(5, 7.5f, 25, 20);
        Toon.oval(c, p, r, Toon.PEACH, LW);
        Toon.fill(p, Toon.PEACH_SHADE);
        c.drawCircle(15, 9.5f, 1.4f, p);
        c.drawCircle(19, 9.8f, 1.4f, p);
        // 머리 + 귀
        path.reset();
        path.moveTo(2.2f, 9.5f); path.lineTo(2.6f, 3.5f); path.lineTo(6.8f, 6.6f); path.close();
        path.moveTo(8.4f, 6.4f); path.lineTo(12.2f, 3.4f); path.lineTo(12.8f, 9.4f); path.close();
        Toon.shape(c, p, path, Toon.PEACH, LW);
        Toon.circle(c, p, 7.5f, 12.2f, 6, Toon.PEACH, LW);
        Toon.fill(p, 0xFFFFE7D6);
        r.set(4.2f, 12.8f, 10.8f, 17.4f);
        c.drawOval(r, p);                                             // 하얀 주둥이
        // 감은 눈 + 볼
        Toon.line(p, 0.8f);
        r.set(3.6f, 10, 6.6f, 12.4f); c.drawArc(r, 20, 140, false, p);
        r.set(8.4f, 10, 11.4f, 12.4f); c.drawArc(r, 20, 140, false, p);
        Toon.blush(c, p, 3.6f, 11.4f, 14.2f, 1.2f, 0.8f, r);
        // zZ
        Toon.line(p, 0.7f);
        p.setColor(Toon.LINE_SOFT);
        path.reset();
        path.moveTo(13, 1); path.lineTo(15.5f, 1); path.lineTo(13, 3.5f); path.lineTo(15.5f, 3.5f);
        c.drawPath(path, p);
    }

    private void drawPuppy(Canvas c, Paint p, Path path, RectF r) {
        int body = 0xFFD5E8B0, shade = 0xFFB4D18A;
        floorShadow(c, p, r, 4, 20, 23.5f);
        r.set(5.5f, 13, 20.5f, 23.5f);
        Toon.oval(c, p, r, body, LW);                                // 몸
        r.set(7.5f, 20, 11.5f, 23.6f);
        Toon.oval(c, p, r, body, LW * 0.8f);                         // 앞발
        r.set(14.5f, 20, 18.5f, 23.6f);
        Toon.oval(c, p, r, body, LW * 0.8f);
        Toon.circle(c, p, 11, 9.5f, 7.6f, body, LW);                 // 머리
        r.set(1.2f, 3.5f, 6.4f, 13.5f);
        Toon.oval(c, p, r, shade, LW);                               // 귀
        r.set(15.6f, 3.5f, 20.8f, 13.5f);
        Toon.oval(c, p, r, shade, LW);
        Toon.fill(p, Toon.LINE);
        r.set(7.4f, 8, 9.2f, 10.6f); c.drawOval(r, p);
        r.set(12.8f, 8, 14.6f, 10.6f); c.drawOval(r, p);
        c.drawCircle(11, 11.4f, 0.9f, p);                            // 코
        Toon.blush(c, p, 6.6f, 15.4f, 12.4f, 1.5f, 1f, r);
        Toon.fill(p, 0xFFFFFFFF);
        c.drawCircle(8.6f, 8.6f, 0.45f, p);
        c.drawCircle(14, 8.6f, 0.45f, p);
        Toon.dashLine(c, p, 7, 4.2f, 10, 3, DW * 0.8f);
    }
}
