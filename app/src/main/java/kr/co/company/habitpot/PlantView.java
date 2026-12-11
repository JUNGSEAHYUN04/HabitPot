package kr.co.company.habitpot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * 화분과 식물을 Canvas 로 직접 그리는 커스텀 뷰.
 * - growth(0~1)에 따라 씨앗 → 새싹 → 떡잎 → 줄기 → 꽃봉오리 → 개화 로 자란다.
 * - health(건강/목마름/시듦)에 따라 줄기와 잎이 처지고 색이 바랜다.
 * - waterProgress(0~1)가 0보다 크면 물방울이 떨어지는 모습을 그린다.
 * - onTouchEvent 를 재정의해 화분을 터치하면 식물이 살랑 흔들린다. (4장: 뷰의 이벤트 메소드 재정의)
 *
 * 모든 좌표는 100 x 100 가상 좌표계에서 계산한 뒤 실제 뷰 크기에 맞춰 늘린다.
 */
public class PlantView extends View {
    public static final int HEALTH_OK = 0;
    public static final int HEALTH_THIRSTY = 1;
    public static final int HEALTH_WILTED = 2;

    // 식물 종류 (strings.xml plant_types 순서): 0 해바라기, 1 튤립, 2 벚꽃, 3 장미, 4 라벤더
    // 종류마다 화분·잎 모양·꽃이 모두 다르다.
    public static final int TYPE_COUNT = 5;

    private float growth = 0f;
    private int health = HEALTH_OK;
    private int plantType = 0;
    private float waterProgress = 0f;
    private float wiggle = 0f;          // 흔들림 각도(도)

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    // 터치 흔들림 애니메이션용
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long wiggleStart = 0;

    private float u, ox, oy;            // 단위 길이, 가상 좌표계 원점
    private boolean touchWiggle = true; // 목록 안에서는 꺼서 칸 클릭을 방해하지 않게

    public PlantView(Context context) {
        super(context);
    }

    public PlantView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    // ───────────── 외부에서 상태 지정 ─────────────
    public void setPlant(float growth, int health, int plantType) {
        this.growth = Math.max(0f, Math.min(1f, growth));
        this.health = health;
        this.plantType = Math.max(0, Math.min(TYPE_COUNT - 1, plantType));
        invalidate();   // 다시 그려 달라고 요청 → onDraw 호출
    }

    public void setGrowth(float growth) {
        this.growth = Math.max(0f, Math.min(1f, growth));
        invalidate();
    }

    public void setHealth(int health) {
        this.health = health;
        invalidate();
    }

    public void setWaterProgress(float p) {
        this.waterProgress = p;
        invalidate();
    }

    public void setTouchWiggle(boolean enabled) {
        this.touchWiggle = enabled;
    }

    public float getGrowth() {
        return growth;
    }

    /** 성장 단계: 0 씨앗, 1 새싹, 2 떡잎, 3 줄기, 4 꽃봉오리, 5 개화 */
    public static int stageOf(float g) {
        if (g <= 0f) return 0;
        if (g < 0.2f) return 1;
        if (g < 0.45f) return 2;
        if (g < 0.75f) return 3;
        if (g < 1f) return 4;
        return 5;
    }

    // ───────────── 4장: 터치 이벤트 재정의 ─────────────
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!touchWiggle) return false;   // 터치를 부모(GridView 칸)에게 넘김
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            startWiggle();
            return true;
        } else if (event.getAction() == MotionEvent.ACTION_UP) {
            performClick();   // 접근성: 클릭으로도 인식되도록
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void startWiggle() {
        wiggleStart = System.currentTimeMillis();
        handler.removeCallbacks(wiggleFrame);
        handler.post(wiggleFrame);
    }

    /** 약 0.8초 동안 감쇠 진동: Handler 로 16ms 마다 다음 프레임을 예약 */
    private final Runnable wiggleFrame = new Runnable() {
        @Override
        public void run() {
            float t = (System.currentTimeMillis() - wiggleStart) / 800f;
            if (t >= 1f) {
                wiggle = 0f;
                invalidate();
                return;
            }
            wiggle = (float) (Math.sin(t * Math.PI * 6) * 9 * (1 - t));
            invalidate();
            handler.postDelayed(this, 16);
        }
    };

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacks(wiggleFrame);
    }

    // ───────────── 그리기 ─────────────
    // 레퍼런스 분석 (DESIGN.md 8장): 굵고 일정한 진갈색 선, 바랜 파스텔 단색 면 + 아래 그늘 띠,
    // 흰 점선 하이라이트, 단순하고 통통한 형태. 얼굴 없음. 종류마다 화분·잎·꽃이 전부 다르다.
    private float X(float x) { return ox + x * u; }
    private float Y(float y) { return oy + y * u; }
    private float lw() { return 2.0f * u; }

    private static final float[] BASE = {70f, 70f, 79f, 70f, 69.5f};   // 종류별 흙 높이
    private static final float[] MAX_SCALE = {1f, 1.1f, 1.1f, 1.15f, 1.15f};

    // 팔레트
    private static final int LEAF = 0xFFBEDB9A, LEAF_D = 0xFFA3C783, LEAF_L = 0xFFD6EAB8;
    private static final int SOIL = 0xFFB8977C;
    private static final int CREAM = 0xFFFFFAEF, CREAM_D = 0xFFEDE3CD;

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        u = Math.min(w, h) / 100f;
        ox = (w - 100 * u) / 2f;
        oy = (h - 100 * u) / 2f;

        drawPot(canvas);

        float by = BASE[plantType];
        int stage = stageOf(growth);
        canvas.save();
        float tilt = health == HEALTH_WILTED ? 16f : health == HEALTH_THIRSTY ? 6f : 0f;
        canvas.rotate(wiggle + tilt, X(50), Y(by));
        if (stage == 0) {
            drawSeed(canvas, by);
        } else if (stage == 1) {
            for (int pass = 0; pass < 2; pass++) {
                Toon.mode = pass == 0 ? Toon.MODE_OUTLINE : Toon.MODE_FILL;
                drawSprout(canvas, by, 0.75f + growth * 1.5f);
            }
            Toon.mode = Toon.MODE_BOTH;
        } else {
            float big = MAX_SCALE[plantType];
            float k = (stage == 2 ? 0.62f : stage == 3 ? 0.85f : 1f) * big;
            canvas.scale(k, k, X(50), Y(by));
            // 두 번 그린다: 바깥선만 → 채우기만. 잎·꽃 하나하나의 선은 덮이고 식물 전체 실루엣 선만 남는다
            for (int pass = 0; pass < 2; pass++) {
                Toon.mode = pass == 0 ? Toon.MODE_OUTLINE : Toon.MODE_FILL;
                switch (plantType) {
                    case 0: drawSunflower(canvas, by, stage); break;
                    case 1: drawTulip(canvas, by, stage); break;
                    case 2: drawCherry(canvas, by, stage); break;
                    case 3: drawRose(canvas, by, stage); break;
                    default: drawLavender(canvas, by, stage); break;
                }
            }
            Toon.mode = Toon.MODE_BOTH;
        }
        canvas.restore();

        if (waterProgress > 0f && waterProgress < 1f) drawWater(canvas);
    }

    // ── 공통 붓 ──
    /** 색이 바랜 정도: 목마르면 조금, 시들면 많이 베이지 쪽으로 */
    private int faded(int color) {
        float t = health == HEALTH_WILTED ? 0.55f : health == HEALTH_THIRSTY ? 0.22f : 0f;
        if (t == 0f) return color;
        int r = (int) (Color.red(color) * (1 - t) + 0xD8 * t);
        int g = (int) (Color.green(color) * (1 - t) + 0xC9 * t);
        int b = (int) (Color.blue(color) * (1 - t) + 0xA0 * t);
        return Color.rgb(r, g, b);
    }

    private void shape(Canvas c, int color) {
        Toon.shape(c, paint, path, color, lw());
    }

    /** 채우고 → y 아래를 진한 띠로 → 선 */
    private void shapeBand(Canvas c, int color, float fromY, int shadeColor) {
        if (Toon.mode != Toon.MODE_OUTLINE) {
            Toon.fillPath(c, paint, path, color, lw());
            int save = c.save();
            c.clipPath(path);
            Toon.fill(paint, shadeColor);
            c.drawRect(X(-20), Y(fromY), X(120), Y(120), paint);
            c.restoreToCount(save);
        }
        if (Toon.mode != Toon.MODE_FILL) Toon.outlinePath(c, paint, path, lw());
    }

    private void oval(Canvas c, float l, float t, float r, float b, int color) {
        rect.set(X(l), Y(t), X(r), Y(b));
        Toon.oval(c, paint, rect, color, lw());
    }

    private void stitch(Canvas c, float x1, float y1, float x2, float y2) {
        Toon.dashLine(c, paint, X(x1), Y(y1), X(x2), Y(y2), 1.1f * u);
        paint.setPathEffect(null);
    }

    /** 굵은 줄기: 선 색 한 번, 초록 한 번 */
    private void stemPath(Canvas c, float width, int color) {
        if (Toon.mode != Toon.MODE_FILL) {
            Toon.line(paint, (width + 4f) * u);
            c.drawPath(path, paint);
        }
        if (Toon.mode != Toon.MODE_OUTLINE) {
            Toon.line(paint, width * u);
            paint.setColor(color);
            c.drawPath(path, paint);
        }
    }

    private void stemLine(Canvas c, float x0, float y0, float x1, float y1, float bend, float width) {
        path.reset();
        path.moveTo(X(x0), Y(y0));
        path.quadTo(X((x0 + x1) / 2f + bend), Y((y0 + y1) / 2f), X(x1), Y(y1));
        stemPath(c, width, faded(LEAF_D));
    }

    /** 잎 하나: (px,py)에서 angle 방향(0=위)으로 길이 len, 너비 wid. 가운데 잎맥은 진한 초록 */
    private void leaf(Canvas c, float px, float py, float angle, float len, float wid, int color) {
        c.save();
        c.translate(X(px), Y(py));
        c.rotate(angle);
        float L = len * u, W = wid * 0.5f * u;
        path.reset();
        path.moveTo(0, 0);
        path.cubicTo(-W * 1.35f, -L * 0.2f, -W * 1.2f, -L * 0.8f, 0, -L);
        path.cubicTo(W * 1.2f, -L * 0.8f, W * 1.35f, -L * 0.2f, 0, 0);
        path.close();
        Toon.shape(c, paint, path, faded(color), lw() * 0.9f);
        if (Toon.mode != Toon.MODE_OUTLINE) {          // 잎맥: 선 대신 진한 초록 한 줄
            Toon.line(paint, lw() * 0.5f);
            paint.setColor(faded(LEAF_D));
            c.drawLine(0, -L * 0.18f, 0, -L * 0.68f, paint);
        }
        c.restore();
    }

    // ── 화분 (종류마다 다름) ──
    private void drawPot(Canvas c) {
        switch (plantType) {
            case 0: {   // 버터색 화분 + 흰 물방울 무늬
                int body = 0xFFFCE3A0, shade = 0xFFF2CF7C;
                path.reset();
                path.moveTo(X(29), Y(73)); path.lineTo(X(71), Y(73));
                path.lineTo(X(66.5f), Y(97)); path.quadTo(X(66), Y(98.5f), X(64), Y(98.5f));
                path.lineTo(X(36), Y(98.5f)); path.quadTo(X(34), Y(98.5f), X(33.5f), Y(97));
                path.close();
                shapeBand(c, body, 91, shade);
                rect.set(X(24), Y(65.5f), X(76), Y(75.5f));
                Toon.roundRect(c, paint, rect, 3 * u, body, lw());
                soil(c, 28.5f, 67, 71.5f, 72.5f);
                Toon.fill(paint, 0xFFFFFFFF);
                c.drawCircle(X(42), Y(81), 1.3f * u, paint);
                c.drawCircle(X(55), Y(85), 1.3f * u, paint);
                c.drawCircle(X(61), Y(79), 1.1f * u, paint);
                c.drawCircle(X(47), Y(90), 1.1f * u, paint);
                stitch(c, 36.5f, 78, 38, 92);
                break;
            }
            case 1: {   // 동그란 분홍 화분
                int body = 0xFFF9CDD3, shade = 0xFFF0B3BC;
                path.reset();
                path.moveTo(X(24), Y(70));
                path.lineTo(X(76), Y(70));
                path.cubicTo(X(77), Y(88), X(68), Y(98.5f), X(50), Y(98.5f));
                path.cubicTo(X(32), Y(98.5f), X(23), Y(88), X(24), Y(70));
                path.close();
                shapeBand(c, body, 90, shade);
                Toon.fill(paint, 0x40FFFFFF);
                c.drawCircle(X(36), Y(84), 1.3f * u, paint);
                c.drawCircle(X(62), Y(80), 1.1f * u, paint);
                c.drawCircle(X(56), Y(89), 1f * u, paint);
                oval(c, 24, 66, 76, 75, 0xFFFBDDE1);
                soil(c, 28.5f, 67.5f, 71.5f, 73.5f);
                stitch(c, 29.5f, 80, 33, 90);
                break;
            }
            case 2: {   // 낮고 넓은 민트 분재 화분
                int body = 0xFFD5EEE0, shade = 0xFFBCDFCB;
                rect.set(X(27), Y(92), X(33), Y(97));
                Toon.roundRect(c, paint, rect, 1.5f * u, 0xFFF9CDD3, lw());
                rect.set(X(67), Y(92), X(73), Y(97));
                Toon.roundRect(c, paint, rect, 1.5f * u, 0xFFF9CDD3, lw());
                path.reset();
                path.moveTo(X(17), Y(80)); path.lineTo(X(83), Y(80));
                path.lineTo(X(78), Y(93.5f)); path.lineTo(X(22), Y(93.5f));
                path.close();
                shapeBand(c, body, 89.5f, shade);
                Toon.line(paint, lw() * 0.8f);
                paint.setColor(0xFFF5B8C4);
                c.drawLine(X(21), Y(85), X(79), Y(85), paint);
                rect.set(X(15), Y(76), X(85), Y(82));
                Toon.roundRect(c, paint, rect, 2.5f * u, body, lw());
                soil(c, 20, 76.8f, 80, 81.2f);
                stitch(c, 25, 88, 40, 88);
                break;
            }
            case 3: {   // 분홍 띠 흰 화분
                path.reset();
                path.moveTo(X(27), Y(69));
                path.lineTo(X(73), Y(69));
                path.lineTo(X(71), Y(93));
                path.quadTo(X(70.5f), Y(98.5f), X(65), Y(98.5f));
                path.lineTo(X(35), Y(98.5f));
                path.quadTo(X(29.5f), Y(98.5f), X(29), Y(93));
                path.close();
                shapeBand(c, CREAM, 92, CREAM_D);
                int save = c.save();
                c.clipPath(path);
                Toon.fill(paint, 0xFFF9CDD3);
                c.drawRect(X(20), Y(69), X(80), Y(77), paint);
                c.restoreToCount(save);
                Toon.line(paint, lw());
                c.drawPath(path, paint);
                c.drawLine(X(27.6f), Y(77), X(72.4f), Y(77), paint);
                soil(c, 29, 66.5f, 71, 72.5f);
                stitch(c, 33, 80.5f, 34.5f, 92);
                break;
            }
            default: {  // 리본 묶은 연보라 자루 화분
                int body = 0xFFE9E0F7, shade = 0xFFD7CAF0;
                path.reset();
                path.moveTo(X(29), Y(69));
                path.quadTo(X(36), Y(66), X(42), Y(69));
                path.quadTo(X(50), Y(65.5f), X(58), Y(69));
                path.quadTo(X(64), Y(66), X(71), Y(69));
                path.lineTo(X(68), Y(77));
                path.cubicTo(X(78), Y(84), X(76), Y(98.5f), X(50), Y(98.5f));
                path.cubicTo(X(24), Y(98.5f), X(22), Y(84), X(32), Y(77));
                path.close();
                shapeBand(c, body, 91.5f, shade);
                soil(c, 31, 67, 69, 72);
                // 리본
                Toon.line(paint, lw() * 1.6f);
                paint.setColor(0xFFF9C0CB);
                c.drawLine(X(31.5f), Y(77), X(68.5f), Y(77), paint);
                path.reset();
                path.moveTo(X(50), Y(77)); path.lineTo(X(42), Y(73)); path.lineTo(X(42), Y(81)); path.close();
                shape(c, 0xFFF9C0CB);
                path.reset();
                path.moveTo(X(50), Y(77)); path.lineTo(X(58), Y(73)); path.lineTo(X(58), Y(81)); path.close();
                shape(c, 0xFFF9C0CB);
                rect.set(X(47.8f), Y(75), X(52.2f), Y(79));
                Toon.oval(c, paint, rect, 0xFFF2A5B4, lw() * 0.8f);
                stitch(c, 32, 84, 35, 92);
                break;
            }
        }
    }

    private void soil(Canvas c, float l, float t, float r, float b) {
        int s = health == HEALTH_OK ? SOIL : health == HEALTH_THIRSTY ? 0xFFB59478 : 0xFFC5AA8C;
        oval(c, l, t, r, b, s);
    }

    private void drawSeed(Canvas c, float by) {
        oval(c, 46, by - 2.5f, 54, by + 1.5f, 0xFFDDB98A);
    }

    private void drawSprout(Canvas c, float by, float k) {
        stemLine(c, 50, by, 50, by - 6 * k, 0, 2.2f);
        leaf(c, 50, by - 6 * k, -55, 8 * k, 6 * k, LEAF);
        leaf(c, 50, by - 6 * k, 55, 8 * k, 6 * k, LEAF_L);
    }

    // ── 0 해바라기: 키 큰 줄기, 넓은 잎, 노란 큰 꽃 ──
    private void drawSunflower(Canvas c, float by, int stage) {
        float top = by - 50;
        stemLine(c, 50, by, 50, top + 4, 2, 3.4f);
        leaf(c, 50, by - 12, -62, 17, 15, LEAF_D);
        leaf(c, 50.5f, by - 22, 60, 17, 15, LEAF);
        leaf(c, 50.5f, by - 33, -55, 14, 13, LEAF_L);
        if (stage == 4) {
            oval(c, 44.5f, top - 5, 55.5f, top + 6, faded(LEAF));
            Toon.fill(paint, faded(0xFFF7D978));
            c.drawCircle(X(50), Y(top - 4), 2 * u, paint);
        } else if (stage == 5) {
            int petal = faded(0xFFFCDB86);
            for (int i = 0; i < 12; i++) {
                c.save();
                c.rotate(i * 30, X(50), Y(top));
                rect.set(X(45.5f), Y(top - 17), X(54.5f), Y(top - 5));
                Toon.oval(c, paint, rect, petal, lw() * 0.9f);
                c.restore();
            }
            Toon.fill(paint, petal);
            c.drawCircle(X(50), Y(top), 9.5f * u, paint);
            Toon.circle(c, paint, X(50), Y(top), 8 * u, faded(0xFFC9A07E), lw());
            Toon.fill(paint, 0x55FFFFFF);
            c.drawCircle(X(47.5f), Y(top - 2.5f), 1.2f * u, paint);
            c.drawCircle(X(52.5f), Y(top + 1), 1f * u, paint);
            c.drawCircle(X(49), Y(top + 3), 0.9f * u, paint);
        }
    }

    // ── 1 튤립: 곧은 넓은 잎 세 장, 컵 모양 분홍 꽃 ──
    private void drawTulip(Canvas c, float by, int stage) {
        float top = by - 40;
        if (stage >= 4) stemLine(c, 50, by, 50, top + 6, -1.5f, 2.8f);
        leaf(c, 47, by, -22, 30, 11, LEAF_D);
        leaf(c, 53, by, 24, 27, 11, LEAF);
        leaf(c, 50, by, -4, 22, 10, LEAF_L);
        int petal = faded(0xFFF4B3BF), shade = faded(0xFFE597A6);
        if (stage == 4) {
            oval(c, 45, top - 4, 55, top + 8, faded(0xFFD5E2B0));
        } else if (stage == 5) {
            path.reset();
            path.moveTo(X(41), Y(top - 6));
            path.lineTo(X(45.5f), Y(top - 1.5f));
            path.lineTo(X(50), Y(top - 8));
            path.lineTo(X(54.5f), Y(top - 1.5f));
            path.lineTo(X(59), Y(top - 6));
            path.cubicTo(X(60.5f), Y(top + 4), X(57), Y(top + 9), X(50), Y(top + 9));
            path.cubicTo(X(43), Y(top + 9), X(39.5f), Y(top + 4), X(41), Y(top - 6));
            path.close();
            shapeBand(c, petal, top + 5, shade);
            Toon.line(paint, lw() * 0.7f);
            c.drawLine(X(50), Y(top - 3), X(50), Y(top + 5), paint);
            stitch(c, 43.5f, top - 1, 44, top + 4);
        }
    }

    // ── 2 벚꽃 분재: 굽은 줄기 + 구름 모양 잎덩이, 피면 분홍 ──
    private void drawCherry(Canvas c, float by, int stage) {
        int trunk = faded(0xFFCDAE92);
        path.reset();
        path.moveTo(X(50), Y(by));
        path.cubicTo(X(43), Y(by - 10), X(58), Y(by - 18), X(51), Y(by - 30));
        stemPath(c, 4.2f, trunk);
        path.reset();
        path.moveTo(X(52), Y(by - 20));
        path.quadTo(X(60), Y(by - 24), X(65), Y(by - 30));
        stemPath(c, 2.6f, trunk);
        path.reset();
        path.moveTo(X(49), Y(by - 14));
        path.quadTo(X(41), Y(by - 17), X(36), Y(by - 24));
        stemPath(c, 2.4f, trunk);
        boolean bloom = stage == 5;
        int canopy = faded(bloom ? 0xFFF7CBD2 : LEAF), canopyD = faded(bloom ? 0xFFEBAEB9 : LEAF_D);
        float[][] blobs = {{35, by - 27, 8.5f}, {65, by - 33, 9}, {50, by - 38, 11}, {42, by - 42, 7.5f}, {58, by - 44, 7}};
        Path clouds = new Path(), one = new Path();
        for (float[] b : blobs) {
            one.reset();
            one.addCircle(X(b[0]), Y(b[1]), b[2] * u, Path.Direction.CW);
            clouds.op(one, Path.Op.UNION);
        }
        path.set(clouds);
        shapeBand(c, canopy, by - 31, canopyD);
        Toon.fill(paint, bloom ? 0xFFFFFFFF : faded(0xFFF7CBD2));
        float[][] dots = {{33, by - 28}, {40, by - 40}, {48, by - 34}, {55, by - 41}, {63, by - 34}, {67, by - 31}, {52, by - 45}, {44, by - 30}};
        if (stage >= 4) for (float[] d : dots) c.drawCircle(X(d[0]), Y(d[1]), (bloom ? 1.1f : 1.4f) * u, paint);
        stitch(c, 43, by - 46, 46.5f, by - 48);
    }

    // ── 3 장미: 둥근 잎 덤불 + 겹꽃 ──
    private void drawRose(Canvas c, float by, int stage) {
        stemLine(c, 50, by, 41, by - 26, -2, 2.4f);
        stemLine(c, 50, by, 60, by - 28, 2, 2.4f);
        stemLine(c, 50, by, 50, by - 36, 0, 2.6f);
        float[][] lv = {{50, by, -70, 15}, {50, by, 70, 15}, {46, by - 12, -55, 14}, {54, by - 14, 55, 14},
                {44, by - 22, -30, 12}, {57, by - 23, 35, 12}, {50, by - 27, -8, 11}};
        for (int i = 0; i < lv.length; i++) leaf(c, lv[i][0], lv[i][1], lv[i][2], lv[i][3], lv[i][3] * 0.75f, i % 2 == 0 ? LEAF : LEAF_L);
        int petal = faded(0xFFF9BFC6), shade = faded(0xFFF0A4AF);
        float[][] heads = {{40, by - 27, 1.05f}, {61, by - 29, 1.05f}, {50, by - 39, 1.3f}};
        for (float[] hd : heads) {
            float x = hd[0], y = hd[1], k = hd[2];
            if (stage == 4) {
                oval(c, x - 3 * k, y - 6 * k, x + 3 * k, y + 1, petal);
                leaf(c, x, y + 1, -35, 4 * k, 3 * k, LEAF);
                leaf(c, x, y + 1, 35, 4 * k, 3 * k, LEAF);
            } else if (stage == 5) {
                path.reset();
                path.addCircle(X(x), Y(y), 6.5f * k * u, Path.Direction.CW);
                shapeBand(c, petal, y + 2.5f * k, shade);
                Toon.line(paint, lw() * 0.7f);
                rect.set(X(x - 3.8f * k), Y(y - 3.8f * k), X(x + 3.8f * k), Y(y + 3.8f * k));
                c.drawArc(rect, 200, 250, false, paint);
                rect.set(X(x - 1.8f * k), Y(y - 1.8f * k), X(x + 1.8f * k), Y(y + 1.8f * k));
                c.drawArc(rect, 20, 250, false, paint);
            }
        }
    }

    // ── 4 라벤더: 가는 잎 다발 + 보라 꽃대 ──
    private void drawLavender(Canvas c, float by, int stage) {
        float[] angles = {-38, -24, -10, 6, 20, 34};
        for (int i = 0; i < angles.length; i++) leaf(c, 50 + angles[i] * 0.1f, by, angles[i], 18 + (i % 2) * 5, 5.6f, i % 2 == 0 ? LEAF_D : LEAF);
        if (stage < 4) return;
        int flower = faded(stage == 5 ? 0xFFDCCDF4 : 0xFFD3E6BE), flowerD = faded(stage == 5 ? 0xFFC6B2EC : 0xFFBBD4A3);
        float[][] spikes = {{40, by - 34, -14}, {50, by - 42, 0}, {60, by - 35, 14}};
        for (float[] s : spikes) {
            float tx = s[0], ty = s[1];
            stemLine(c, 50, by - 2, tx, ty + 10, s[2] * 0.1f, 1.8f);
            for (int j = 0; j < 4; j++) {
                float yy = ty + 9 - j * 4.6f, rw = 4.4f - j * 0.5f;
                oval(c, tx - rw, yy - 3, tx + rw, yy + 2.4f, j % 2 == 0 ? flower : flowerD);
            }
        }
    }

    private void drawWater(Canvas canvas) {
        float[] xs = {40, 50, 60};
        for (int i = 0; i < xs.length; i++) {
            float local = (waterProgress - i * 0.15f) / 0.7f;
            if (local <= 0f || local >= 1f) continue;
            float y = 5 + local * 60;
            int alpha = (int) (255 * Math.min(1f, (1f - local) * 3f));
            path.reset();
            path.moveTo(X(xs[i]), Y(y - 6));
            path.quadTo(X(xs[i] + 3.4f), Y(y - 0.5f), X(xs[i]), Y(y + 2.8f));
            path.quadTo(X(xs[i] - 3.4f), Y(y - 0.5f), X(xs[i]), Y(y - 6));
            path.close();
            Toon.fill(paint, 0xFFBFDCE6);
            paint.setAlpha(alpha);
            canvas.drawPath(path, paint);
            Toon.line(paint, lw() * 0.8f);
            paint.setAlpha(alpha);
            canvas.drawPath(path, paint);
            paint.setAlpha(255);
        }
    }
}
