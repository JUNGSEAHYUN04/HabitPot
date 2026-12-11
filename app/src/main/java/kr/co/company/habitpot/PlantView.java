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

    // 화분 종류별 꽃잎 색 / 꽃 중심 색 / 꽃잎 수
    private static final int[] PETAL = {0xFFFFD35E, 0xFFF59AAE, 0xFFFAC8D5, 0xFFF08A8A, 0xFFC1A9E8};
    private static final int[] CENTER = {0xFFB98455, 0xFFFFE4A0, 0xFFF4A3B9, 0xFFD96A70, 0xFF9E86D4};
    private static final int[] PETAL_COUNT = {12, 5, 5, 8, 6};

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
        this.plantType = Math.max(0, Math.min(PETAL.length - 1, plantType));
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
    // 몽글 파스텔 스타일 (DESIGN.md 8장): 갈색 외곽선 + 2톤 단색 + 흰 점선 하이라이트.
    // 화분은 살짝 위에서 내려다본 3/4 시점이라 흙 윗면이 타원으로 보인다.
    private float X(float x) { return ox + x * u; }
    private float Y(float y) { return oy + y * u; }

    private static final float BASE_Y = 73.5f;   // 줄기가 나오는 흙 가운데

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        u = Math.min(w, h) / 100f;
        ox = (w - 100 * u) / 2f;
        oy = (h - 100 * u) / 2f;

        drawPot(canvas);

        canvas.save();
        canvas.rotate(wiggle, X(50), Y(BASE_Y));
        int stage = stageOf(growth);
        if (stage == 0) {
            drawSeed(canvas);
        } else {
            drawPlant(canvas, stage);
        }
        canvas.restore();

        if (waterProgress > 0f && waterProgress < 1f) drawWater(canvas);
    }

    /** 둥근 사다리꼴 몸통 + 테두리 띠 + 흙 윗면 */
    private void drawPot(Canvas canvas) {
        int body = 0xFFF2A983, shadeC = 0xFFE08E69, rim = 0xFFF7BE9C;
        // 몸통: 아래로 살짝 좁아지는 둥근 화분
        path.reset();
        path.moveTo(X(27.5f), Y(76));
        path.lineTo(X(72.5f), Y(76));
        path.cubicTo(X(71.5f), Y(86), X(70), Y(95), X(64), Y(97.5f));
        path.lineTo(X(36), Y(97.5f));
        path.cubicTo(X(30), Y(95), X(28.5f), Y(86), X(27.5f), Y(76));
        path.close();
        Toon.fill(paint, body);
        canvas.drawPath(path, paint);
        rect.set(X(52), Y(74), X(84), Y(104));
        Toon.shade(canvas, paint, path, rect, shadeC);               // 오른쪽 아래 그늘
        Toon.line(paint, lw(), body);
        canvas.drawPath(path, paint);
        // 몸통 무늬: 작은 점 세 개
        Toon.fill(paint, Toon.detail(body, 0x55));
        canvas.drawCircle(X(34), Y(93), 0.7f * u, paint);
        canvas.drawCircle(X(66), Y(92.5f), 0.7f * u, paint);
        canvas.drawCircle(X(63.5f), Y(94.5f), 0.55f * u, paint);

        // 테두리 띠 + 위에서 보이는 흙
        rect.set(X(23), Y(68.5f), X(77), Y(79));
        Toon.roundRect(canvas, paint, rect, 5f * u, rim, lw());
        Toon.fill(paint, 0x33E08E69);
        rect.set(X(24), Y(75.5f), X(76), Y(78.5f));
        canvas.drawRoundRect(rect, 3f * u, 3f * u, paint);
        int soil = health == HEALTH_OK ? 0xFF8E6A52 : health == HEALTH_THIRSTY ? 0xFFA88566 : 0xFFBA9C7E;
        rect.set(X(27.5f), Y(70), X(72.5f), Y(75.6f));
        Toon.oval(canvas, paint, rect, soil, lw() * 0.7f);
        Toon.fill(paint, Toon.detail(soil, 0x66));
        canvas.drawCircle(X(36), Y(72.6f), 0.7f * u, paint);
        canvas.drawCircle(X(62), Y(73.6f), 0.6f * u, paint);
        canvas.drawCircle(X(56), Y(71.6f), 0.5f * u, paint);
        // 하이라이트 획
        Toon.dashLine(canvas, paint, X(27), Y(71.8f), X(37), Y(70.3f), 1.2f * u);
        Toon.dashLine(canvas, paint, X(31.2f), Y(81), X(32.4f), Y(87), 1.2f * u);
    }

    private float lw() { return 1.25f * u; }

    private void drawSeed(Canvas canvas) {
        rect.set(X(46.5f), Y(70.4f), X(53.5f), Y(74.6f));
        Toon.oval(canvas, paint, rect, 0xFFD9AE7A, 0.9f * u);
        Toon.dashLine(canvas, paint, X(48), Y(71.6f), X(50.5f), Y(71.4f), 0.8f * u);
    }

    // 잎 색: 뒤쪽 잎(진한)과 앞쪽 잎(밝은) 두 겹
    private int leafBack() {
        if (health == HEALTH_WILTED) return 0xFFC9B486;
        if (health == HEALTH_THIRSTY) return 0xFF9DB672;
        return 0xFF86AE62;
    }

    private int leafFront() {
        if (health == HEALTH_WILTED) return 0xFFDCCB9C;
        if (health == HEALTH_THIRSTY) return 0xFFBDD08A;
        return 0xFFB2CF78;
    }

    /** 잎이 수북한 덤불로 자란다: 단계마다 잎 수·크기가 늘고 꽃봉오리 → 꽃이 위에 얹힌다 */
    private void drawPlant(Canvas canvas, int stage) {
        float bx = 50, by = BASE_Y;
        float droop = health == HEALTH_WILTED ? 38f : health == HEALTH_THIRSTY ? 16f : 0f;
        float g = growth;
        // {각도(위=0, 오른쪽 +), 길이, 너비비, 뒤(0)/앞(1)}
        float[][] leaves;
        float scale;
        if (stage == 1) {
            leaves = new float[][]{{-38, 9, 0.62f, 1}, {38, 9, 0.62f, 1}};
            scale = 0.8f + g * 1.5f;
        } else if (stage == 2) {
            leaves = new float[][]{{-55, 11, 0.55f, 0}, {55, 11, 0.55f, 0}, {-18, 12.5f, 0.55f, 1}, {20, 12, 0.55f, 1}};
            scale = 0.95f + (g - 0.2f) * 0.6f;
        } else if (stage == 3) {
            leaves = new float[][]{{-70, 13, 0.5f, 0}, {70, 13, 0.5f, 0}, {-30, 17, 0.5f, 0}, {30, 17, 0.5f, 0},
                    {0, 19, 0.5f, 0}, {-50, 14, 0.5f, 1}, {50, 14, 0.5f, 1}, {-14, 15, 0.52f, 1}, {16, 15, 0.52f, 1}};
            scale = 0.95f + (g - 0.45f) * 0.4f;
        } else {
            leaves = new float[][]{{-78, 15, 0.48f, 0}, {78, 15, 0.48f, 0}, {-44, 21, 0.46f, 0}, {44, 21, 0.46f, 0},
                    {-14, 25, 0.44f, 0}, {14, 25, 0.44f, 0}, {-62, 16, 0.5f, 1}, {62, 16, 0.5f, 1},
                    {-30, 19, 0.48f, 1}, {30, 19, 0.48f, 1}, {0, 20, 0.48f, 1}};
            scale = 1.05f;
        }
        // 꽃대: 잎보다 먼저 그려 덤불 속에서 올라오게
        float dyb = droop * 0.35f;
        if (stage == 4) {
            stem(canvas, bx, by - 8, bx - 12 + droop * 0.2f, by - 36 + dyb);
            stem(canvas, bx, by - 8, bx + 11 + droop * 0.2f, by - 39 + dyb);
        } else if (stage == 5) {
            stem(canvas, bx, by - 8, bx - 14, by - 32);
            stem(canvas, bx, by - 8, bx + 14, by - 34);
            stem(canvas, bx, by - 8, bx, by - 44);
        }
        for (int layer = 0; layer < 2; layer++) {
            for (float[] lf : leaves) {
                if ((int) lf[3] != layer) continue;
                float a = lf[0];
                a += (a >= 0 ? 1 : -1) * droop + (a == 0 ? droop : 0);
                drawLeaf(canvas, bx, by - 0.5f, a, lf[1] * scale * 1.55f, lf[2] + 0.14f, layer == 0 ? leafBack() : leafFront());
            }
        }
        if (stage == 4) {
            float dy = droop * 0.35f;
            drawBud(canvas, bx - 12 + droop * 0.2f, by - 36 + dy);
            drawBud(canvas, bx + 11 + droop * 0.2f, by - 39 + dy);
        } else if (stage == 5) {
            drawFlower(canvas, bx - 14, by - 32, 1.15f);
            drawFlower(canvas, bx + 14, by - 34, 1.2f);
            drawFlower(canvas, bx, by - 44, 1.4f);
        }
    }

    private void stem(Canvas canvas, float x0, float y0, float x1, float y1) {
        path.reset();
        path.moveTo(X(x0), Y(y0));
        path.quadTo(X((x0 + x1) / 2f + (x1 - x0) * 0.1f), Y((y0 + y1) / 2f), X(x1), Y(y1));
        Toon.line(paint, 2.6f * u, leafBack());
        canvas.drawPath(path, paint);
        paint.setStrokeWidth(1.2f * u);
        paint.setColor(leafBack());
        canvas.drawPath(path, paint);
        Toon.fill(paint, 0);
    }

    /** 둥근 물방울 잎 하나: 바탕 + 안쪽 밝은 면 + 잎맥 */
    private void drawLeaf(Canvas canvas, float px, float py, float angle, float len, float wr, int color) {
        canvas.save();
        canvas.translate(X(px), Y(py));
        canvas.rotate(angle);
        float L = len * u, W = len * wr * 0.5f * u;
        path.reset();
        path.moveTo(0, 0);
        path.cubicTo(-W * 1.3f, -L * 0.25f, -W * 1.15f, -L * 0.85f, 0, -L);
        path.cubicTo(W * 1.15f, -L * 0.85f, W * 1.3f, -L * 0.25f, 0, 0);
        path.close();
        Toon.fill(paint, color);
        canvas.drawPath(path, paint);
        rect.set(-W * 1.6f, -L * 1.1f, -W * 0.05f, L * 0.1f);
        Toon.shade(canvas, paint, path, rect, 0x26FFFFFF);          // 왼쪽 밝은 면
        Toon.line(paint, 0.95f * u, color);
        canvas.drawPath(path, paint);
        Toon.detailLine(paint, 0.7f * u, color, 0x99);
        canvas.drawLine(0, -L * 0.12f, 0, -L * 0.72f, paint);        // 잎맥
        canvas.drawLine(0, -L * 0.42f, W * 0.45f, -L * 0.58f, paint);
        canvas.drawLine(0, -L * 0.3f, -W * 0.45f, -L * 0.46f, paint);
        Toon.fill(paint, 0);
        canvas.restore();
    }

    private int faded(int color) {
        if (health != HEALTH_WILTED) return color;
        // 시들면 바랜 베이지(#C9B78A)와 반씩 섞음
        int r = (Color.red(color) + 0xC9) / 2;
        int g = (Color.green(color) + 0xB7) / 2;
        int b = (Color.blue(color) + 0x8A) / 2;
        return Color.rgb(r, g, b);
    }

    private void drawBud(Canvas canvas, float tx, float ty) {
        rect.set(X(tx - 4f), Y(ty - 8f), X(tx + 4f), Y(ty + 0.4f));
        Toon.oval(canvas, paint, rect, faded(PETAL[plantType]), 0.9f * u);
        path.reset();
        path.moveTo(X(tx - 3.6f), Y(ty - 2.4f));
        path.quadTo(X(tx - 1.8f), Y(ty + 2f), X(tx), Y(ty + 1.2f));
        path.quadTo(X(tx + 1.8f), Y(ty + 2f), X(tx + 3.6f), Y(ty - 2.4f));
        path.quadTo(X(tx), Y(ty - 0.6f), X(tx - 3.6f), Y(ty - 2.4f));
        path.close();
        Toon.shape(canvas, paint, path, leafFront(), 0.9f * u);
        Toon.dashLine(canvas, paint, X(tx - 1.6f), Y(ty - 5f), X(tx - 1.9f), Y(ty - 3f), 0.7f * u);
    }

    /** 꽃 한 송이: 종류별 꽃잎 수, 꽃잎마다 선, 가운데 점 */
    private void drawFlower(Canvas canvas, float tx, float ty, float k) {
        int n = PETAL_COUNT[plantType];
        float dist = (plantType == 0 ? 5.6f : 4.6f) * k;
        float pr = (plantType == 0 ? 2.8f : 3.6f) * k;
        int petal = faded(PETAL[plantType]);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n - Math.PI / 2;
            float px = X(tx + (float) Math.cos(a) * dist), py = Y(ty + (float) Math.sin(a) * dist);
            Toon.line(paint, 1.8f * u, petal);
            canvas.drawCircle(px, py, pr * u, paint);
        }
        Toon.fill(paint, petal);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n - Math.PI / 2;
            canvas.drawCircle(X(tx + (float) Math.cos(a) * dist), Y(ty + (float) Math.sin(a) * dist), pr * u, paint);
        }
        Toon.fill(paint, 0x40FFFFFF);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n - Math.PI / 2;
            canvas.drawCircle(X(tx + (float) Math.cos(a) * dist * 1.1f - 0.6f * k), Y(ty + (float) Math.sin(a) * dist * 1.1f - 0.6f * k), pr * 0.4f * u, paint);
        }
        float cr = (plantType == 0 ? 4.2f : 2.6f) * k * u;
        Toon.circle(canvas, paint, X(tx), Y(ty), cr, faded(CENTER[plantType]), 0.9f * u);
        Toon.fill(paint, Toon.detail(CENTER[plantType], 0x88));
        canvas.drawCircle(X(tx) + cr * 0.3f, Y(ty) + cr * 0.25f, cr * 0.22f, paint);
        canvas.drawCircle(X(tx) - cr * 0.25f, Y(ty) + cr * 0.35f, cr * 0.18f, paint);
        Toon.fill(paint, 0xCCFFFFFF);
        canvas.drawCircle(X(tx) - cr * 0.35f, Y(ty) - cr * 0.35f, cr * 0.22f, paint);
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
