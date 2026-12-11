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
 * - 화분 종류(plantType)마다 식물 모양과 화분이 다르다 (해바라기·튤립·벚꽃 나무·장미·라벤더).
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

    /** 화분 종류 수 (strings.xml plant_types 순서: 해바라기, 튤립, 벚꽃, 장미, 라벤더) */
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
    // 참고 그림 규칙 (DESIGN.md 8장): 굵기 같은 갈색 외곽선 + 파스텔 2톤 + 흰 점선 하이라이트.
    // 화분 종류마다 식물 모양과 화분이 다르다.
    //  0 해바라기: 노란 둥근 화분, 키 큰 줄기 + 넓은 잎 + 큰 노란 꽃
    //  1 튤립: 노란 테두리 흰 원통 화분, 길쭉한 잎 + 컵 모양 꽃
    //  2 벚꽃: 흰 사각 분재 화분, 작은 나무 + 몽글몽글 꽃구름
    //  3 장미: 살구색 토분, 동글동글 잎 덤불 + 둥글게 말린 꽃
    //  4 라벤더: 흰 둥근 화분, 가는 잎 + 보라 꽃이삭
    private float X(float x) { return ox + x * u; }
    private float Y(float y) { return oy + y * u; }

    private float soilY = 73.5f;   // 줄기가 나오는 흙 가운데 (화분마다 다름)

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        u = Math.min(w, h) / 100f;
        ox = (w - 100 * u) / 2f;
        oy = (h - 100 * u) / 2f;

        drawPot(canvas);

        canvas.save();
        canvas.rotate(wiggle, X(50), Y(soilY));
        int stage = stageOf(growth);
        if (stage == 0) drawSeed(canvas);
        else {
            switch (plantType) {
                case 1: drawTulip(canvas, stage); break;
                case 2: drawBlossomTree(canvas, stage); break;
                case 3: drawRose(canvas, stage); break;
                case 4: drawLavender(canvas, stage); break;
                default: drawSunflower(canvas, stage); break;
            }
        }
        canvas.restore();

        if (waterProgress > 0f && waterProgress < 1f) drawWater(canvas);
    }

    private float lw() { return 1.9f * u; }

    // ───────────── 화분 ─────────────
    private static final int WHITE = 0xFFFFFDF7, WHITE_SHADE = 0xFFF0EADC;

    private void drawPot(Canvas c) {
        switch (plantType) {
            case 1: potCylinder(c); break;
            case 2: potPlanter(c); break;
            case 3: potRound(c, 0xFFF6CDB2, 0xFFEBB592, 0xFFF9DCC7); break;
            case 4: potBowl(c); break;
            default: potRound(c, 0xFFFFE7A6, 0xFFF5D384, 0xFFFFF0C9); break;
        }
    }

    private int soilColor() {
        return health == HEALTH_OK ? 0xFF9C7A60 : health == HEALTH_THIRSTY ? 0xFFB29274 : 0xFFC4A98C;
    }

    private void soil(Canvas c, float l, float t, float r, float b) {
        int s = soilColor();
        rect.set(X(l), Y(t), X(r), Y(b));
        Toon.oval(c, paint, rect, s, lw() * 0.8f);
        Toon.fill(paint, 0x33FFFFFF);
        dot(c, l + (r - l) * 0.22f, t + (b - t) * 0.5f, 0.7f);
        dot(c, l + (r - l) * 0.7f, t + (b - t) * 0.62f, 0.6f);
        soilY = (t + b) / 2f;
    }

    private void dot(Canvas c, float x, float y, float r) {
        c.drawCircle(X(x), Y(y), r * u, paint);
    }

    /** 둥근 사다리꼴 화분 + 테두리 띠 */
    private void potRound(Canvas c, int body, int shadeC, int rim) {
        path.reset();
        path.moveTo(X(28), Y(76));
        path.lineTo(X(72), Y(76));
        path.cubicTo(X(71), Y(86), X(69.5f), Y(95), X(63.5f), Y(97.5f));
        path.lineTo(X(36.5f), Y(97.5f));
        path.cubicTo(X(30.5f), Y(95), X(29), Y(86), X(28), Y(76));
        path.close();
        Toon.fill(paint, body);
        c.drawPath(path, paint);
        rect.set(X(52), Y(74), X(84), Y(104));
        Toon.shade(c, paint, path, rect, shadeC);
        Toon.line(paint, lw());
        c.drawPath(path, paint);
        rect.set(X(23.5f), Y(68.5f), X(76.5f), Y(79));
        Toon.roundRect(c, paint, rect, 5f * u, rim, lw());
        soil(c, 28, 69.8f, 72, 75.4f);
        Toon.dashLine(c, paint, X(26.5f), Y(77), X(45), Y(77), 1.1f * u);
        Toon.dashLine(c, paint, X(33), Y(82), X(34), Y(92), 1.1f * u);
    }

    /** 흰 원통 화분 + 노란 입술 (참고 그림의 칼라 화분) */
    private void potCylinder(Canvas c) {
        path.reset();
        path.moveTo(X(31), Y(75));
        path.lineTo(X(69), Y(75));
        path.lineTo(X(67), Y(95.5f));
        path.quadTo(X(66.6f), Y(97.5f), X(64.5f), Y(97.5f));
        path.lineTo(X(35.5f), Y(97.5f));
        path.quadTo(X(33.4f), Y(97.5f), X(33), Y(95.5f));
        path.close();
        Toon.fill(paint, WHITE);
        c.drawPath(path, paint);
        rect.set(X(56), Y(72), X(82), Y(104));
        Toon.shade(c, paint, path, rect, WHITE_SHADE);
        int save = c.save();
        c.clipPath(path);
        Toon.fill(paint, 0xFFFFE6A8);
        c.drawRect(X(20), Y(93), X(80), Y(100), paint);
        Toon.line(paint, lw() * 0.8f);
        c.drawLine(X(20), Y(93), X(80), Y(93), paint);
        c.restoreToCount(save);
        Toon.line(paint, lw());
        c.drawPath(path, paint);
        rect.set(X(28), Y(68.5f), X(72), Y(77.5f));
        Toon.roundRect(c, paint, rect, 4f * u, 0xFFFFE6A8, lw());
        soil(c, 31.5f, 69.6f, 68.5f, 74.8f);
        Toon.dashLine(c, paint, X(36), Y(80), X(36), Y(90), 1.1f * u);
    }

    /** 흰 사각 분재 화분 + 나무 받침 다리 */
    private void potPlanter(Canvas c) {
        for (float fx : new float[]{25, 69}) {
            rect.set(X(fx), Y(92), X(fx + 6), Y(98.5f));
            Toon.roundRect(c, paint, rect, 1.5f * u, Toon.WOOD, lw());
        }
        path.reset();
        rect.set(X(20), Y(78), X(80), Y(95.5f));
        path.addRoundRect(rect, 3f * u, 3f * u, Path.Direction.CW);
        Toon.fill(paint, WHITE);
        c.drawPath(path, paint);
        rect.set(X(20), Y(90), X(84), Y(104));
        Toon.shade(c, paint, path, rect, WHITE_SHADE);
        Toon.line(paint, lw());
        c.drawPath(path, paint);
        rect.set(X(17.5f), Y(74), X(82.5f), Y(81.5f));
        Toon.roundRect(c, paint, rect, 3f * u, 0xFFF3EDE0, lw());
        soil(c, 22, 74.8f, 78, 79.6f);
        Toon.dashLine(c, paint, X(24), Y(84), X(52), Y(84), 1.1f * u);
        Toon.flower(c, paint, X(66), Y(87), 1.6f * u, Toon.PINK, lw() * 0.5f);
    }

    /** 흰 둥근 사발 화분 + 연보라 테두리 */
    private void potBowl(Canvas c) {
        path.reset();
        path.moveTo(X(26), Y(75));
        path.cubicTo(X(26), Y(91), X(36), Y(98), X(50), Y(98));
        path.cubicTo(X(64), Y(98), X(74), Y(91), X(74), Y(75));
        path.close();
        Toon.fill(paint, WHITE);
        c.drawPath(path, paint);
        rect.set(X(54), Y(76), X(86), Y(106));
        Toon.shade(c, paint, path, rect, WHITE_SHADE);
        Toon.line(paint, lw());
        c.drawPath(path, paint);
        rect.set(X(23.5f), Y(68.5f), X(76.5f), Y(77.5f));
        Toon.roundRect(c, paint, rect, 4.5f * u, 0xFFE8DFF6, lw());
        soil(c, 28, 69.6f, 72, 75);
        Toon.dashLine(c, paint, X(31), Y(81), X(35), Y(90), 1.1f * u);
    }

    private void drawSeed(Canvas c) {
        rect.set(X(46), Y(soilY - 2.6f), X(54), Y(soilY + 1.6f));
        Toon.oval(c, paint, rect, 0xFFE3C08E, 1.2f * u);
    }

    // ───────────── 공통 붓 ─────────────
    private int leafBack() {
        if (health == HEALTH_WILTED) return 0xFFCDBA8E;
        if (health == HEALTH_THIRSTY) return 0xFFA9C27E;
        return 0xFF97C072;
    }

    private int leafFront() {
        if (health == HEALTH_WILTED) return 0xFFDDCDA3;
        if (health == HEALTH_THIRSTY) return 0xFFC5D898;
        return 0xFFB8D78E;
    }

    /** 목마르면 잎·줄기가 처지는 각도 */
    private float droop() {
        return health == HEALTH_WILTED ? 34f : health == HEALTH_THIRSTY ? 14f : 0f;
    }

    private int faded(int color) {
        if (health != HEALTH_WILTED) return color;
        int r = (Color.red(color) + 0xDD) / 2;
        int g = (Color.green(color) + 0xCD) / 2;
        int b = (Color.blue(color) + 0xA3) / 2;
        return Color.rgb(r, g, b);
    }

    /** 줄기 (갈색 선 + 연두 속) */
    private void stem(Canvas c, float x0, float y0, float x1, float y1, float width) {
        path.reset();
        path.moveTo(X(x0), Y(y0));
        path.quadTo(X((x0 + x1) / 2f + (x1 - x0) * 0.15f), Y((y0 + y1) / 2f), X(x1), Y(y1));
        Toon.line(paint, (width + 2.2f) * u);
        c.drawPath(path, paint);
        paint.setStrokeWidth(width * u);
        paint.setColor(leafBack());
        c.drawPath(path, paint);
        Toon.fill(paint, 0);
    }

    /** 물방울 모양 넓은 잎: (px,py) 꼭지에서 angle 방향(0=위) */
    private void leaf(Canvas c, float px, float py, float angle, float len, float wr, int color) {
        c.save();
        c.translate(X(px), Y(py));
        c.rotate(angle);
        float L = len * u, W = len * wr * 0.5f * u;
        path.reset();
        path.moveTo(0, 0);
        path.cubicTo(-W * 1.3f, -L * 0.25f, -W * 1.1f, -L * 0.85f, 0, -L);
        path.cubicTo(W * 1.1f, -L * 0.85f, W * 1.3f, -L * 0.25f, 0, 0);
        path.close();
        Toon.fill(paint, color);
        c.drawPath(path, paint);
        rect.set(W * 0.1f, -L * 1.1f, W * 1.8f, L * 0.1f);
        Toon.shade(c, paint, path, rect, Toon.detail(0, 0x14));
        Toon.line(paint, 1.5f * u);
        c.drawPath(path, paint);
        Toon.detailLine(paint, 1f * u, 0, 0x66);
        c.drawLine(0, -L * 0.15f, 0, -L * 0.75f, paint);
        Toon.fill(paint, 0);
        c.restore();
    }

    /** 길고 가는 잎 (튤립·라벤더): 아래 (px,py)에서 angle 방향, 끝이 살짝 휜다 */
    private void strap(Canvas c, float px, float py, float angle, float len, float wid, int color) {
        c.save();
        c.translate(X(px), Y(py));
        c.rotate(angle);
        float L = len * u, W = wid * u, bend = (angle >= 0 ? 1 : -1) * L * 0.12f;
        path.reset();
        path.moveTo(-W, 0);
        path.cubicTo(-W * 1.2f, -L * 0.5f, bend - W * 0.4f, -L * 0.85f, bend, -L);
        path.cubicTo(bend + W * 0.5f, -L * 0.8f, W * 1.2f, -L * 0.45f, W, 0);
        path.close();
        Toon.shape(c, paint, path, color, 1.5f * u);
        Toon.detailLine(paint, 0.9f * u, 0, 0x55);
        c.drawLine(0, -L * 0.1f, bend * 0.5f, -L * 0.7f, paint);
        Toon.fill(paint, 0);
        c.restore();
    }

    /** 떡잎 두 장 (모든 종류 공통 새싹) */
    private void sprout(Canvas c, float size) {
        float d = droop();
        stem(c, 50, soilY, 50, soilY - size * 0.45f, 1.6f);
        leaf(c, 50, soilY - size * 0.45f, -58 - d, size, 0.95f, leafFront());
        leaf(c, 50, soilY - size * 0.45f, 58 + d, size, 0.95f, leafFront());
    }

    // ───────────── 0 해바라기 ─────────────
    private void drawSunflower(Canvas c, int stage) {
        if (stage == 1) { sprout(c, 8 + growth * 22); return; }
        float d = droop();
        float height = stage == 2 ? 20 + (growth - 0.2f) * 30 : stage == 3 ? 38 : 44;
        float tx = 50 + d * 0.35f, ty = soilY - height + d * 0.35f;
        stem(c, 50, soilY, tx, ty, 2.6f);
        int n = stage == 2 ? 2 : 4;
        for (int i = 0; i < n; i++) {
            float t = 0.22f + i * (0.5f / Math.max(1, n - 1));
            float lx = 50 + (tx - 50) * t, ly = soilY + (ty - soilY) * t;
            int side = i % 2 == 0 ? -1 : 1;
            leaf(c, lx, ly, side * (64 + d), stage == 2 ? 13 : 17 - i * 1.5f, 0.95f, i < 2 ? leafBack() : leafFront());
        }
        if (stage == 4) {
            Toon.circle(c, paint, X(tx), Y(ty), 5f * u, leafFront(), 1.5f * u);
            for (int i = 0; i < 6; i++) {
                c.save();
                c.rotate(i * 60, X(tx), Y(ty));
                path.reset();
                path.moveTo(X(tx - 1.6f), Y(ty - 4));
                path.lineTo(X(tx), Y(ty - 7.5f));
                path.lineTo(X(tx + 1.6f), Y(ty - 4));
                path.close();
                Toon.shape(c, paint, path, leafBack(), 1.2f * u);
                c.restore();
            }
            Toon.circle(c, paint, X(tx), Y(ty), 3.4f * u, faded(0xFFFFE597), 1.2f * u);
        } else if (stage == 5) {
            int petal = faded(0xFFFFDA6B);
            for (int i = 0; i < 14; i++) {
                c.save();
                c.rotate(i * (360f / 14), X(tx), Y(ty));
                rect.set(X(tx - 3.4f), Y(ty - 18f), X(tx + 3.4f), Y(ty - 6));
                Toon.oval(c, paint, rect, petal, 1.4f * u);
                c.restore();
            }
            Toon.circle(c, paint, X(tx), Y(ty), 8.5f * u, faded(0xFFC39A6E), 1.5f * u);
            Toon.fill(paint, Toon.detail(0, 0x55));
            for (int i = 0; i < 7; i++) {
                double a = i * Math.PI * 2 / 7;
                c.drawCircle(X(tx + (float) Math.cos(a) * 4f), Y(ty + (float) Math.sin(a) * 4f), 0.75f * u, paint);
            }
            c.drawCircle(X(tx), Y(ty), 0.8f * u, paint);
            rect.set(X(tx - 5.5f), Y(ty - 5.5f), X(tx + 5.5f), Y(ty + 5.5f));
            Toon.dashArc(c, paint, rect, 200, 70, 1f * u);
        }
    }

    // ───────────── 1 튤립 ─────────────
    private void drawTulip(Canvas c, int stage) {
        float d = droop();
        if (stage == 1) {
            float s = 8 + growth * 30;
            strap(c, 48.5f, soilY, -14 - d, s, 2.4f, leafFront());
            strap(c, 51.5f, soilY, 16 + d, s * 0.85f, 2.4f, leafBack());
            return;
        }
        float len = stage == 2 ? 20 : 27;
        if (stage >= 4) {
            float[][] fl = stage == 4 ? new float[][]{{-6, 46}, {7, 40}} : new float[][]{{-11, 40}, {0, 50}, {11, 42}};
            for (float[] f : fl) {
                float fx = 50 + f[0] + d * 0.4f, fy = soilY - f[1] + d * 0.5f;
                stem(c, 50 + f[0] * 0.25f, soilY, fx, fy, 2f);
                if (stage == 4) tulipBud(c, fx, fy);
                else tulipCup(c, fx, fy, 7.2f);
            }
        }
        strap(c, 45, soilY, -34 - d, len * 0.85f, 3.4f, leafBack());
        strap(c, 55, soilY, 32 + d, len * 0.9f, 3.4f, leafBack());
        strap(c, 47.5f, soilY, -12 - d * 0.6f, len, 3.6f, leafFront());
        strap(c, 52.5f, soilY, 14 + d * 0.6f, len * 0.95f, 3.6f, leafFront());
    }

    private void tulipBud(Canvas c, float x, float y) {
        rect.set(X(x - 3.6f), Y(y - 9), X(x + 3.6f), Y(y + 1));
        Toon.oval(c, paint, rect, faded(0xFFD9E6AE), 1.4f * u);
        Toon.detailLine(paint, 0.9f * u, 0, 0x55);
        c.drawLine(X(x), Y(y - 7.5f), X(x), Y(y - 0.5f), paint);
        Toon.fill(paint, 0);
    }

    /** 컵 모양 튤립: 뾰족한 꽃잎 세 개 + 안쪽 줄무늬 */
    private void tulipCup(Canvas c, float x, float y, float s) {
        int col = faded(0xFFFFC79E), dark = faded(0xFFF5AE82);
        path.reset();
        path.moveTo(X(x - s), Y(y - s * 0.35f));
        path.lineTo(X(x - s * 0.82f), Y(y - s * 1.2f));
        path.quadTo(X(x - s * 0.45f), Y(y - s * 0.8f), X(x - s * 0.25f), Y(y - s * 0.7f));
        path.lineTo(X(x), Y(y - s * 1.4f));
        path.lineTo(X(x + s * 0.25f), Y(y - s * 0.7f));
        path.quadTo(X(x + s * 0.45f), Y(y - s * 0.8f), X(x + s * 0.82f), Y(y - s * 1.2f));
        path.lineTo(X(x + s), Y(y - s * 0.35f));
        path.cubicTo(X(x + s), Y(y + s * 0.55f), X(x - s), Y(y + s * 0.55f), X(x - s), Y(y - s * 0.35f));
        path.close();
        Toon.fill(paint, col);
        c.drawPath(path, paint);
        rect.set(X(x + s * 0.1f), Y(y - s * 1.6f), X(x + s * 1.6f), Y(y + s));
        Toon.shade(c, paint, path, rect, dark);
        Toon.line(paint, 1.5f * u);
        c.drawPath(path, paint);
        Toon.detailLine(paint, 0.9f * u, 0, 0x66);
        c.drawLine(X(x - s * 0.25f), Y(y - s * 0.62f), X(x - s * 0.2f), Y(y + s * 0.15f), paint);
        c.drawLine(X(x + s * 0.25f), Y(y - s * 0.62f), X(x + s * 0.2f), Y(y + s * 0.15f), paint);
        Toon.dashLine(c, paint, X(x - s * 0.7f), Y(y - s * 0.6f), X(x - s * 0.6f), Y(y), 0.9f * u);
    }

    // ───────────── 2 벚꽃 나무 ─────────────
    private void drawBlossomTree(Canvas c, int stage) {
        float d = droop();
        if (stage == 1) { sprout(c, 8 + growth * 22); return; }
        if (stage == 2) {
            float top = soilY - 16 - (growth - 0.2f) * 24;
            trunk(c, 50, soilY, 50 + d * 0.2f, top, 2.2f);
            leaf(c, 50, top + 6, -60 - d, 9, 0.9f, leafBack());
            leaf(c, 50, top + 3, 55 + d, 9, 0.9f, leafFront());
            leaf(c, 50 + d * 0.2f, top, -10 + d, 10, 0.9f, leafFront());
            return;
        }
        float k = stage == 3 ? 0.82f : stage == 4 ? 0.92f : 1f;
        float top = soilY - 40 * k + d * 0.3f;
        trunk(c, 50, soilY, 50, top + 8, 3.2f);
        trunk(c, 50, soilY - 12, 38, top + 14, 2f);
        trunk(c, 50, soilY - 15, 62, top + 12, 2f);
        // 꽃구름: 위쪽이 둥근 덩어리 다섯 개
        float[][] puffs = {{38, 16, 9}, {62, 14, 9}, {44, 7, 9.5f}, {57, 5, 9.5f}, {50, 15, 10}};
        int body = stage == 5 ? faded(0xFFFBD3DD) : leafFront();
        int under = stage == 5 ? faded(0xFFF4BCCB) : leafBack();
        Toon.line(paint, lw());
        for (float[] p : puffs) c.drawCircle(X(p[0]), Y(top + p[1] * k), p[2] * k * u, paint);
        Toon.fill(paint, under);
        for (float[] p : puffs) c.drawCircle(X(p[0]), Y(top + p[1] * k), p[2] * k * u, paint);
        Toon.fill(paint, body);
        for (float[] p : puffs) c.drawCircle(X(p[0] - 1.2f), Y(top + (p[1] - 1.6f) * k), p[2] * k * 0.8f * u, paint);
        rect.set(X(36), Y(top - 3 * k), X(56), Y(top + 12 * k));
        Toon.dashArc(c, paint, rect, 200, 80, 1f * u);
        if (stage == 4) {
            Toon.fill(paint, faded(0xFFF7BACB));
            float[][] buds = {{40, 14}, {47, 6}, {56, 4}, {63, 13}, {52, 16}, {36, 19}};
            for (float[] b : buds) Toon.circle(c, paint, X(b[0]), Y(top + b[1] * k), 1.4f * u, faded(0xFFF7BACB), 1f * u);
        } else if (stage == 5) {
            float[][] fl = {{39, 13}, {48, 4}, {58, 2}, {64, 12}, {52, 14}, {42, 21}, {58, 20}};
            for (float[] f : fl) Toon.flower(c, paint, X(f[0]), Y(top + f[1]), 1.9f * u, faded(WHITE), 1f * u);
        }
    }

    private void trunk(Canvas c, float x0, float y0, float x1, float y1, float width) {
        path.reset();
        path.moveTo(X(x0), Y(y0));
        path.quadTo(X((x0 + x1) / 2f - (x1 - x0) * 0.2f), Y((y0 + y1) / 2f), X(x1), Y(y1));
        Toon.line(paint, (width + 2.2f) * u);
        c.drawPath(path, paint);
        paint.setStrokeWidth(width * u);
        paint.setColor(Toon.WOOD);
        c.drawPath(path, paint);
        Toon.fill(paint, 0);
    }

    // ───────────── 3 장미 ─────────────
    private void drawRose(Canvas c, int stage) {
        float d = droop();
        if (stage == 1) { sprout(c, 8 + growth * 22); return; }
        float k = stage == 2 ? 0.7f : stage == 3 ? 0.9f : 1f;
        float cy = soilY - 2;
        // 작고 동그란 잎이 겹겹이 (뒤 → 앞)
        float[][] back = {{-80, 13}, {80, 13}, {-45, 17}, {45, 17}, {-15, 20}, {15, 20}};
        float[][] front = {{-62, 12}, {62, 12}, {-28, 15}, {28, 15}, {0, 16}};
        for (float[] l : back) leaf(c, 50, cy, l[0] + Math.signum(l[0]) * d, l[1] * k, 0.85f, leafBack());
        if (stage >= 4) {
            float[][] at = stage == 4 ? new float[][]{{40, 24}, {60, 26}} : new float[][]{{38, 22}, {62, 24}, {50, 32}};
            for (float[] a : at) {
                float fx = a[0] + d * 0.3f, fy = soilY - a[1] + d * 0.4f;
                stem(c, 50, cy, fx, fy, 1.8f);
            }
            for (float[] l : front) leaf(c, 50, cy, l[0] + Math.signum(l[0]) * d, l[1] * k, 0.85f, leafFront());
            for (float[] a : at) {
                float fx = a[0] + d * 0.3f, fy = soilY - a[1] + d * 0.4f;
                if (stage == 4) {
                    rect.set(X(fx - 3), Y(fy - 6), X(fx + 3), Y(fy + 1));
                    Toon.oval(c, paint, rect, faded(0xFFF6AFAE), 1.3f * u);
                    path.reset();
                    path.moveTo(X(fx - 3.2f), Y(fy - 1.5f));
                    path.quadTo(X(fx), Y(fy + 3), X(fx + 3.2f), Y(fy - 1.5f));
                    path.quadTo(X(fx), Y(fy), X(fx - 3.2f), Y(fy - 1.5f));
                    path.close();
                    Toon.shape(c, paint, path, leafBack(), 1.1f * u);
                } else rose(c, fx, fy, a[1] > 30 ? 7.4f : 6.6f);
            }
        } else {
            for (float[] l : front) leaf(c, 50, cy, l[0] + Math.signum(l[0]) * d, l[1] * k, 0.85f, leafFront());
        }
    }

    /** 둥글게 말린 장미: 바깥 원 + 안쪽 소용돌이 */
    private void rose(Canvas c, float x, float y, float r) {
        int col = faded(0xFFF7AFAE), dark = faded(0xFFEE9897);
        path.reset();
        path.addCircle(X(x), Y(y), r * u, Path.Direction.CW);
        Toon.fill(paint, col);
        c.drawPath(path, paint);
        rect.set(X(x), Y(y), X(x + r * 1.4f), Y(y + r * 1.4f));
        Toon.shade(c, paint, path, rect, dark);
        Toon.line(paint, 1.5f * u);
        c.drawPath(path, paint);
        Toon.detailLine(paint, 1f * u, 0, 0x88);
        rect.set(X(x - r * 0.6f), Y(y - r * 0.6f), X(x + r * 0.6f), Y(y + r * 0.6f));
        c.drawArc(rect, 180, 250, false, paint);
        rect.set(X(x - r * 0.3f), Y(y - r * 0.3f), X(x + r * 0.3f), Y(y + r * 0.3f));
        c.drawArc(rect, 0, 260, false, paint);
        rect.set(X(x - r * 0.85f), Y(y - r * 0.85f), X(x + r * 0.85f), Y(y + r * 0.85f));
        c.drawArc(rect, 20, 100, false, paint);
        Toon.dashArc(c, paint, new RectF(X(x - r * 0.8f), Y(y - r * 0.8f), X(x + r * 0.8f), Y(y + r * 0.8f)), 200, 60, 0.9f * u);
    }

    // ───────────── 4 라벤더 ─────────────
    private void drawLavender(Canvas c, int stage) {
        float d = droop();
        if (stage == 1) {
            float s = 8 + growth * 26;
            strap(c, 48.5f, soilY, -20 - d, s, 1.6f, leafFront());
            strap(c, 51.5f, soilY, 22 + d, s * 0.9f, 1.6f, leafBack());
            return;
        }
        float[][] spikes = {{-10, 46}, {0, 54}, {10, 48}, {-17, 38}, {17, 40}};
        int n = stage == 2 ? 0 : stage == 3 ? 3 : 5;
        for (int i = 0; i < n; i++) {
            float fx = 50 + spikes[i][0] + d * 0.5f, fy = soilY - spikes[i][1] * (stage == 3 ? 0.8f : 1f) + d * 0.6f;
            stem(c, 50 + spikes[i][0] * 0.2f, soilY, fx, fy, 1.4f);
            if (stage == 4) {
                rect.set(X(fx - 2.2f), Y(fy - 11), X(fx + 2.2f), Y(fy + 1));
                Toon.oval(c, paint, rect, leafFront(), 1.2f * u);
            } else if (stage == 5) {
                lavenderSpike(c, fx, fy);
            }
        }
        float len = stage == 2 ? 16 : 22;
        float[][] tuft = {{-42, 0.8f, 0}, {40, 0.8f, 0}, {-24, 1f, 1}, {22, 1f, 1}, {-6, 0.9f, 1}, {8, 0.95f, 0}};
        for (float[] t : tuft) {
            strap(c, 50 + t[0] * 0.1f, soilY, t[0] + Math.signum(t[0]) * d, len * t[1], 1.7f, t[2] == 0 ? leafBack() : leafFront());
        }
    }

    /** 보라 꽃이삭: 작은 꽃송이가 좌우로 번갈아 */
    private void lavenderSpike(Canvas c, float x, float y) {
        int light = faded(0xFFD9C9F2), dark = faded(0xFFC0A8E8);
        for (int i = 0; i < 6; i++) {
            float fy = y - i * 2.6f, side = i % 2 == 0 ? -1.6f : 1.6f;
            float r = 2.8f - i * 0.2f;
            Toon.circle(c, paint, X(x + side), Y(fy), r * u, i % 2 == 0 ? dark : light, 1.2f * u);
        }
        Toon.circle(c, paint, X(x), Y(y - 15.5f), 1.7f * u, light, 1.1f * u);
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
            path.quadTo(X(xs[i] + 3.2f), Y(y - 0.5f), X(xs[i]), Y(y + 2.6f));
            path.quadTo(X(xs[i] - 3.2f), Y(y - 0.5f), X(xs[i]), Y(y - 6));
            path.close();
            Toon.fill(paint, Toon.SKY_SHADE);
            paint.setAlpha(alpha);
            canvas.drawPath(path, paint);
            Toon.line(paint, 1f * u);
            paint.setAlpha(alpha);
            canvas.drawPath(path, paint);
            paint.setAlpha(255);
        }
    }
}
