package kr.co.company.habitpot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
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

        drawFace(canvas);
        if (waterProgress > 0f && waterProgress < 1f) drawWater(canvas);
    }

    private float lw() { return 1.9f * u; }

    /** 둥근 사다리꼴 몸통 + 테두리 띠 + 흙 윗면 */
    private void drawPot(Canvas canvas) {
        // 몸통
        path.reset();
        path.moveTo(X(27), Y(76));
        path.lineTo(X(73), Y(76));
        path.lineTo(X(68.5f), Y(93));
        path.quadTo(X(67.5f), Y(97.5f), X(63), Y(97.5f));
        path.lineTo(X(37), Y(97.5f));
        path.quadTo(X(32.5f), Y(97.5f), X(31.5f), Y(93));
        path.close();
        Toon.fill(paint, Toon.PEACH);
        canvas.drawPath(path, paint);
        // 오른쪽 그늘 (같은 모양 안에서만)
        canvas.save();
        canvas.clipPath(path);
        Toon.fill(paint, Toon.PEACH_SHADE);
        rect.set(X(60), Y(70), X(80), Y(100));
        canvas.drawRect(rect, paint);
        rect.set(X(20), Y(94), X(80), Y(100));
        canvas.drawRect(rect, paint);
        canvas.restore();
        Toon.line(paint, lw());
        canvas.drawPath(path, paint);

        // 테두리 띠 (둥근 막대) + 위에서 보이는 흙
        rect.set(X(22), Y(68), X(78), Y(79));
        Toon.roundRect(canvas, paint, rect, 5.5f * u, 0xFFF9C6A6, lw());
        int soil = health == HEALTH_OK ? 0xFF9A7154 : health == HEALTH_THIRSTY ? 0xFFB08B68 : 0xFFC0A283;
        rect.set(X(27), Y(69.6f), X(73), Y(75.8f));
        Toon.fill(paint, soil);
        canvas.drawOval(rect, paint);
        Toon.line(paint, 1.2f * u);
        paint.setColor(Toon.LINE_SOFT);
        canvas.drawOval(rect, paint);
        // 흙 알갱이
        Toon.fill(paint, 0x33FFFFFF);
        canvas.drawCircle(X(36), Y(72.5f), 0.8f * u, paint);
        canvas.drawCircle(X(63), Y(73.4f), 0.7f * u, paint);
        // 띠 앞쪽 흰 점선 하이라이트
        Toon.dashLine(canvas, paint, X(26), Y(77.2f), X(55), Y(77.2f), 1.1f * u);
        // 몸통 왼쪽 세로 하이라이트
        Toon.dashLine(canvas, paint, X(31.5f), Y(81), X(33.2f), Y(90), 1.1f * u);
    }

    /** 화분 얼굴: 건강하면 웃고, 목마르면 입을 동그랗게 + 땀방울, 시들면 눈을 감고 시무룩 */
    private void drawFace(Canvas canvas) {
        float ey = 86f;
        Toon.blush(canvas, paint, X(38.5f), X(61.5f), Y(89.6f), 3f * u, 1.7f * u, rect);
        paint.setStrokeCap(Paint.Cap.ROUND);
        if (health == HEALTH_WILTED) {
            Toon.line(paint, 1.4f * u);
            rect.set(X(41.5f), Y(ey - 1.5f), X(46.5f), Y(ey + 1.5f));
            canvas.drawArc(rect, 200, 140, false, paint);              // 감은 눈 (∩)
            rect.set(X(53.5f), Y(ey - 1.5f), X(58.5f), Y(ey + 1.5f));
            canvas.drawArc(rect, 200, 140, false, paint);
            rect.set(X(47), Y(91), X(53), Y(94.5f));
            canvas.drawArc(rect, 200, 140, false, paint);              // 시무룩한 입
        } else {
            Toon.fill(paint, Toon.LINE);
            rect.set(X(42.4f), Y(ey - 2f), X(45.6f), Y(ey + 2f));
            canvas.drawOval(rect, paint);                              // 세로로 긴 콩 눈
            rect.set(X(54.4f), Y(ey - 2f), X(57.6f), Y(ey + 2f));
            canvas.drawOval(rect, paint);
            Toon.fill(paint, 0xFFFFFFFF);
            canvas.drawCircle(X(44.5f), Y(ey - 0.9f), 0.6f * u, paint);
            canvas.drawCircle(X(56.5f), Y(ey - 0.9f), 0.6f * u, paint);
            Toon.line(paint, 1.3f * u);
            if (health == HEALTH_THIRSTY) {
                canvas.drawCircle(X(50), Y(91), 1.3f * u, paint);      // "오" 입
                path.reset();                                           // 땀방울
                path.moveTo(X(67), Y(79.5f));
                path.quadTo(X(70), Y(84), X(67), Y(84.6f));
                path.quadTo(X(64), Y(84), X(67), Y(79.5f));
                Toon.shape(canvas, paint, path, Toon.SKY, 0.9f * u);
            } else {
                rect.set(X(47.4f), Y(88), X(52.6f), Y(91.6f));
                canvas.drawArc(rect, 20, 140, false, paint);           // 웃는 입 (작게)
            }
        }
        Toon.fill(paint, 0);
    }

    private void drawSeed(Canvas canvas) {
        rect.set(X(46.5f), Y(70), X(53.5f), Y(74.5f));
        Toon.oval(canvas, paint, rect, 0xFFC89A66, 1.1f * u);
        Toon.fill(paint, 0x66FFFFFF);
        rect.set(X(48), Y(70.8f), X(50.5f), Y(72.2f));
        canvas.drawOval(rect, paint);
    }

    private int stemColor() {
        if (health == HEALTH_WILTED) return 0xFFBBA772;
        if (health == HEALTH_THIRSTY) return 0xFF9DBA70;
        return Toon.LEAF_SHADE;
    }

    private int leafColor() {
        if (health == HEALTH_WILTED) return 0xFFCDBB86;
        if (health == HEALTH_THIRSTY) return 0xFFAFCB80;
        return Toon.LEAF;
    }

    private int leafShade() {
        if (health == HEALTH_WILTED) return 0xFFB8A472;
        if (health == HEALTH_THIRSTY) return 0xFF95B46A;
        return Toon.LEAF_SHADE;
    }

    private void drawPlant(Canvas canvas, int stage) {
        // 줄기 길이: 성장할수록 길어짐 (가상 좌표 최대 52)
        float H = 52f * (0.12f + 0.88f * growth);
        float bx = 50, by = BASE_Y;
        float cx, cy, tx, ty;   // 베지어 제어점, 끝점
        if (health == HEALTH_WILTED) {
            cx = 50; cy = by - H * 1.0f;
            tx = 50 + H * 0.5f; ty = by - H * 0.55f;
        } else if (health == HEALTH_THIRSTY) {
            cx = 47; cy = by - H * 0.55f;
            tx = 50 + H * 0.18f; ty = by - H * 0.92f;
        } else {
            cx = 46; cy = by - H * 0.5f;
            tx = 50; ty = by - H;
        }

        // 줄기: 갈색 선 위에 초록 선을 겹쳐 외곽선이 있는 줄기로
        path.reset();
        path.moveTo(X(bx), Y(by));
        path.quadTo(X(cx), Y(cy), X(tx), Y(ty));
        Toon.line(paint, 4.4f * u);
        canvas.drawPath(path, paint);
        paint.setStrokeWidth(2.2f * u);
        paint.setColor(stemColor());
        canvas.drawPath(path, paint);
        Toon.fill(paint, 0);

        // 잎: 단계별 위치(t)와 크기
        float[] ts;
        float leafLen;
        if (stage == 1) { ts = new float[]{1f}; leafLen = 8f; }
        else if (stage == 2) { ts = new float[]{0.6f}; leafLen = 13f; }
        else if (stage == 3) { ts = new float[]{0.4f, 0.72f}; leafLen = 13.5f; }
        else { ts = new float[]{0.3f, 0.55f, 0.78f}; leafLen = 13.5f; }

        PointF p = new PointF();
        for (int i = 0; i < ts.length; i++) {
            bezier(ts[i], bx, by, cx, cy, tx, ty, p);
            float len = leafLen * (stage >= 3 ? (1.1f - i * 0.12f) : 1f);
            drawLeaf(canvas, p.x, p.y, len, true);
            drawLeaf(canvas, p.x, p.y, len, false);
        }

        if (stage == 4) drawBud(canvas, tx, ty);
        else if (stage == 5) drawFlower(canvas, tx, ty);
    }

    /** 2차 베지어 곡선 위의 점 B(t) */
    private static void bezier(float t, float x0, float y0, float cx, float cy, float x1, float y1, PointF out) {
        float a = (1 - t) * (1 - t), b = 2 * (1 - t) * t, c = t * t;
        out.x = a * x0 + b * cx + c * x1;
        out.y = a * y0 + b * cy + c * y1;
    }

    /** 통통한 물방울 모양 잎: 아래쪽 반은 한 톤 진하게, 가운데 잎맥 */
    private void drawLeaf(Canvas canvas, float px, float py, float len, boolean right) {
        float angle;   // 오른쪽 잎 기준 각도 (시계방향 +)
        if (health == HEALTH_WILTED) angle = 35;
        else if (health == HEALTH_THIRSTY) angle = -5;
        else angle = -28;
        if (!right) angle = 180 - angle;

        canvas.save();
        canvas.translate(X(px), Y(py));
        canvas.rotate(angle);
        float L = len * u, W = len * 0.34f * u;
        path.reset();
        path.moveTo(0, 0);
        path.cubicTo(L * 0.25f, -W * 1.2f, L * 0.8f, -W * 1.1f, L, 0);
        path.cubicTo(L * 0.8f, W * 1.1f, L * 0.25f, W * 1.2f, 0, 0);
        path.close();
        Toon.fill(paint, leafColor());
        canvas.drawPath(path, paint);
        canvas.save();
        canvas.clipPath(path);
        Toon.fill(paint, leafShade());
        canvas.drawRect(0, W * 0.15f, L, W * 1.5f, paint);
        canvas.restore();
        Toon.line(paint, 1.3f * u);
        canvas.drawPath(path, paint);
        paint.setStrokeWidth(0.8f * u);
        paint.setColor(Toon.LINE_SOFT);
        canvas.drawLine(L * 0.18f, 0, L * 0.7f, 0, paint);          // 잎맥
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
        rect.set(X(tx - 4.6f), Y(ty - 9.5f), X(tx + 4.6f), Y(ty + 0.5f));
        Toon.oval(canvas, paint, rect, faded(PETAL[plantType]), 1.3f * u);
        path.reset();
        path.moveTo(X(tx - 5), Y(ty - 3));
        path.quadTo(X(tx - 2.5f), Y(ty + 2.5f), X(tx), Y(ty + 1.5f));
        path.quadTo(X(tx + 2.5f), Y(ty + 2.5f), X(tx + 5), Y(ty - 3));
        path.quadTo(X(tx), Y(ty - 0.5f), X(tx - 5), Y(ty - 3));
        path.close();
        Toon.shape(canvas, paint, path, leafColor(), 1.3f * u);
        Toon.dashLine(canvas, paint, X(tx - 2.2f), Y(ty - 7.5f), X(tx - 2.6f), Y(ty - 4.5f), 0.9f * u);
    }

    private void drawFlower(Canvas canvas, float tx, float ty) {
        int n = PETAL_COUNT[plantType];
        float dist = plantType == 0 ? 7.5f : 6.5f;
        float pr = plantType == 0 ? 3.8f : 5f;
        Toon.line(paint, 1.4f * u);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n - Math.PI / 2;
            canvas.drawCircle(X(tx + (float) Math.cos(a) * dist), Y(ty + (float) Math.sin(a) * dist), pr * u, paint);
        }
        Toon.fill(paint, faded(PETAL[plantType]));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n - Math.PI / 2;
            canvas.drawCircle(X(tx + (float) Math.cos(a) * dist), Y(ty + (float) Math.sin(a) * dist), pr * u, paint);
        }
        float cr = (plantType == 0 ? 5.6f : 4f) * u;
        Toon.circle(canvas, paint, X(tx), Y(ty), cr, faded(CENTER[plantType]), 1.3f * u);
        rect.set(X(tx) - cr * 0.6f, Y(ty) - cr * 0.6f, X(tx) + cr * 0.6f, Y(ty) + cr * 0.6f);
        Toon.dashArc(canvas, paint, rect, 190, 100, 0.9f * u);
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
