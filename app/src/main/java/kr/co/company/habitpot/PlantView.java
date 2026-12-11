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
    private static final int[] PETAL = {0xFFF2C230, 0xFFE8587A, 0xFFF7B8CB, 0xFFD63A4A, 0xFF9B7FD1};
    private static final int[] CENTER = {0xFF6B4423, 0xFFF6D36B, 0xFFE06A8C, 0xFF8E1F2C, 0xFF6A50A8};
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
    private float X(float x) { return ox + x * u; }
    private float Y(float y) { return oy + y * u; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        u = Math.min(w, h) / 100f;
        ox = (w - 100 * u) / 2f;
        oy = (h - 100 * u) / 2f;

        drawSoil(canvas);

        canvas.save();
        canvas.rotate(wiggle, X(50), Y(69));
        int stage = stageOf(growth);
        if (stage == 0) {
            drawSeed(canvas);
        } else {
            drawPlant(canvas, stage);
        }
        canvas.restore();

        drawPot(canvas);
        drawFace(canvas);
        if (waterProgress > 0f && waterProgress < 1f) drawWater(canvas);
    }

    private void drawSoil(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(health == HEALTH_OK ? 0xFF5A3E2B : health == HEALTH_THIRSTY ? 0xFF7A5C43 : 0xFF94785C);
        rect.set(X(25), Y(66), X(75), Y(74));
        canvas.drawOval(rect, paint);
    }

    private void drawPot(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        // 몸통 (사다리꼴)
        paint.setColor(0xFFC96F4A);
        path.reset();
        path.moveTo(X(26), Y(76));
        path.lineTo(X(74), Y(76));
        path.lineTo(X(68), Y(98));
        path.lineTo(X(32), Y(98));
        path.close();
        canvas.drawPath(path, paint);
        outline(canvas);
        // 테두리 띠
        paint.setColor(0xFFB35F3D);
        rect.set(X(22), Y(70), X(78), Y(77));
        canvas.drawRoundRect(rect, 2 * u, 2 * u, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(OUTLINE_W * u);
        paint.setColor(OUTLINE);
        canvas.drawRoundRect(rect, 2 * u, 2 * u, paint);
        paint.setStyle(Paint.Style.FILL);
        // 하이라이트
        paint.setColor(0x22FFFFFF);
        rect.set(X(30), Y(80), X(34), Y(94));
        canvas.drawRoundRect(rect, 2 * u, 2 * u, paint);
    }

    /** 게임풍 외곽선: 방금 채운 path 를 갈색 선으로 한 번 더 그린다 */
    private static final int OUTLINE = 0xFF7B5640;
    private static final float OUTLINE_W = 1.8f;

    private void outline(Canvas canvas) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(OUTLINE_W * u);
        paint.setColor(OUTLINE);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** 화분 얼굴: 건강하면 웃고, 목마르면 입을 동그랗게 + 땀방울, 시들면 눈을 감고 시무룩 */
    private void drawFace(Canvas canvas) {
        float ey = 85.5f;
        paint.setStyle(Paint.Style.FILL);
        // 볼터치
        paint.setColor(0x66FF8FA3);
        rect.set(X(35.5f), Y(88), X(41.5f), Y(91.2f));
        canvas.drawOval(rect, paint);
        rect.set(X(58.5f), Y(88), X(64.5f), Y(91.2f));
        canvas.drawOval(rect, paint);
        paint.setColor(OUTLINE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        if (health == HEALTH_WILTED) {
            // 감은 눈 (∩ 모양 대신 짧은 선)
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f * u);
            canvas.drawLine(X(42), Y(ey), X(46), Y(ey + 1), paint);
            canvas.drawLine(X(58), Y(ey), X(54), Y(ey + 1), paint);
            rect.set(X(46.5f), Y(90.5f), X(53.5f), Y(94.5f));
            canvas.drawArc(rect, 200, 140, false, paint);           // 시무룩한 입
        } else {
            canvas.drawCircle(X(44), Y(ey), 1.7f * u, paint);
            canvas.drawCircle(X(56), Y(ey), 1.7f * u, paint);
            paint.setColor(0xFFFFFFFF);
            canvas.drawCircle(X(44.6f), Y(ey - 0.6f), 0.55f * u, paint);
            canvas.drawCircle(X(56.6f), Y(ey - 0.6f), 0.55f * u, paint);
            paint.setColor(OUTLINE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f * u);
            if (health == HEALTH_THIRSTY) {
                canvas.drawCircle(X(50), Y(90.5f), 1.3f * u, paint);   // "오" 입
                // 땀방울
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF8FD0F2);
                path.reset();
                path.moveTo(X(66), Y(78.5f));
                path.quadTo(X(68.6f), Y(82.5f), X(66), Y(83.2f));
                path.quadTo(X(63.4f), Y(82.5f), X(66), Y(78.5f));
                canvas.drawPath(path, paint);
            } else {
                rect.set(X(47), Y(87.6f), X(53), Y(91.6f));
                canvas.drawArc(rect, 20, 140, false, paint);            // 웃는 입
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawSeed(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF8B6A3E);
        rect.set(X(46.5f), Y(66), X(53.5f), Y(70.5f));
        canvas.drawOval(rect, paint);
        paint.setColor(0x55FFFFFF);
        rect.set(X(48), Y(66.8f), X(50.5f), Y(68.3f));
        canvas.drawOval(rect, paint);
    }

    private int stemColor() {
        if (health == HEALTH_WILTED) return 0xFFA8935A;
        if (health == HEALTH_THIRSTY) return 0xFF8AA65A;
        return 0xFF5E9C4A;
    }

    private int leafColor() {
        if (health == HEALTH_WILTED) return 0xFFB9A46A;
        if (health == HEALTH_THIRSTY) return 0xFF94B062;
        return 0xFF6DB356;
    }

    private void drawPlant(Canvas canvas, int stage) {
        // 줄기 길이: 성장할수록 길어짐 (가상 좌표 최대 52)
        float H = 52f * (0.12f + 0.88f * growth);
        float bx = 50, by = 69;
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

        // 줄기
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(2.6f * u);
        paint.setColor(stemColor());
        path.reset();
        path.moveTo(X(bx), Y(by));
        path.quadTo(X(cx), Y(cy), X(tx), Y(ty));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);

        // 잎: 단계별 위치(t)와 크기
        float[] ts;
        float leafLen;
        if (stage == 1) { ts = new float[]{1f}; leafLen = 7f; }
        else if (stage == 2) { ts = new float[]{0.55f}; leafLen = 12f; }
        else if (stage == 3) { ts = new float[]{0.4f, 0.72f}; leafLen = 13f; }
        else { ts = new float[]{0.3f, 0.55f, 0.78f}; leafLen = 13f; }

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

    private void drawLeaf(Canvas canvas, float px, float py, float len, boolean right) {
        float angle;   // 오른쪽 잎 기준 각도 (시계방향 +)
        if (health == HEALTH_WILTED) angle = 35;
        else if (health == HEALTH_THIRSTY) angle = -5;
        else angle = -30;
        if (!right) angle = 180 - angle;

        canvas.save();
        canvas.translate(X(px), Y(py));
        canvas.rotate(angle);
        paint.setColor(leafColor());
        rect.set(0, -len * 0.22f * u, len * u, len * 0.22f * u);
        canvas.drawOval(rect, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * u);
        paint.setColor(OUTLINE);
        canvas.drawOval(rect, paint);
        paint.setStyle(Paint.Style.FILL);
        // 잎맥
        paint.setColor(0x33000000);
        rect.set(len * 0.1f * u, -0.25f * u, len * 0.85f * u, 0.25f * u);
        canvas.drawRect(rect, paint);
        canvas.restore();
    }

    private int faded(int color) {
        if (health != HEALTH_WILTED) return color;
        // 시들면 갈색(#A8935A)과 반씩 섞음
        int r = (Color.red(color) + 0xA8) / 2;
        int g = (Color.green(color) + 0x93) / 2;
        int b = (Color.blue(color) + 0x5A) / 2;
        return Color.rgb(r, g, b);
    }

    private void drawBud(Canvas canvas, float tx, float ty) {
        paint.setColor(faded(PETAL[plantType]));
        canvas.drawCircle(X(tx), Y(ty - 3), 4.5f * u, paint);
        paint.setColor(leafColor());
        path.reset();
        path.moveTo(X(tx - 4.5f), Y(ty - 2));
        path.lineTo(X(tx), Y(ty + 2));
        path.lineTo(X(tx + 4.5f), Y(ty - 2));
        path.lineTo(X(tx), Y(ty - 0.5f));
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawFlower(Canvas canvas, float tx, float ty) {
        int n = PETAL_COUNT[plantType];
        float dist = plantType == 0 ? 7.5f : 6.5f;
        float pr = plantType == 0 ? 3.6f : 5f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * u);
        paint.setColor(OUTLINE);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n - Math.PI / 2;
            canvas.drawCircle(X(tx + (float) Math.cos(a) * dist), Y(ty + (float) Math.sin(a) * dist), pr * u, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(faded(PETAL[plantType]));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n - Math.PI / 2;
            canvas.drawCircle(X(tx + (float) Math.cos(a) * dist), Y(ty + (float) Math.sin(a) * dist), pr * u, paint);
        }
        paint.setColor(faded(CENTER[plantType]));
        canvas.drawCircle(X(tx), Y(ty), (plantType == 0 ? 5.5f : 4f) * u, paint);
    }

    private void drawWater(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        float[] xs = {40, 50, 60};
        for (int i = 0; i < xs.length; i++) {
            float local = (waterProgress - i * 0.15f) / 0.7f;
            if (local <= 0f || local >= 1f) continue;
            float y = 5 + local * 60;
            int alpha = (int) (255 * Math.min(1f, (1f - local) * 3f));
            paint.setColor(Color.argb(alpha, 0x4B, 0xA3, 0xD9));
            canvas.drawCircle(X(xs[i]), Y(y), 2.6f * u, paint);
            path.reset();
            path.moveTo(X(xs[i] - 2.4f), Y(y - 1));
            path.lineTo(X(xs[i]), Y(y - 6));
            path.lineTo(X(xs[i] + 2.4f), Y(y - 1));
            path.close();
            canvas.drawPath(path, paint);
        }
    }
}
