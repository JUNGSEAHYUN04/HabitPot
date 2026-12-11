package kr.co.company.habitpot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * "베란다" 장면을 그리는 커스텀 뷰그룹. (3장 뷰그룹, 4장 커스텀 뷰·터치 이벤트)
 *
 * 구도: 아기자기한 농장·꾸미기 게임처럼 살짝 위에서 내려다본 3/4 시점 (DESIGN.md 6·8장).
 *  - 위쪽 띠는 집 벽: 세이지색 세로 줄무늬 벽지 + 아래 크림 징두리판, 가운데 아치 유리문(하늘이 보인다)
 *  - 벽 앞 가운데에 낮은 나무 장식장, 그 위에 작은 화분 3개
 *  - 나머지는 크림 타일 바닥. 화분은 흙 화단 칸(밭 한 칸 느낌) 위에 3개씩 줄지어 놓인다
 *  - 양옆은 둥근 나무 난간, 구석에는 작은 꽃덤불
 * 자라는 중인 화분은 자식 뷰(PlantView)로 바닥 화단(뒤 줄 → 앞 줄) → 장식장 순서로 놓인다.
 * 화분을 누르면 OnPotClickListener 로 알려준다 (내 베란다: 상세 화면 / 친구 베란다: 응원 물방울).
 *
 * 좌표: 가로 100 가상 단위(u = 뷰 너비 / 100). 세로는 뷰 비율만큼 늘어난다.
 * 홈처럼 위·아래에 글자와 카드가 겹쳐 올라오는 화면은 setSceneInsets 로 가려지는 높이를 알려주면
 * 벽·화단을 보이는 영역 안에 맞춰 배치한다. 벽·바닥 그림은 가려지는 곳까지 화면 전체를 채운다.
 * 모든 그림은 Toon 의 팔레트와 붓(갈색 외곽선 + 2톤 + 흰 점선)을 쓴다.
 */
public class VerandaView extends ViewGroup {
    private static final float RAIL = 5.5f;                      // 양옆 난간 폭
    private static final float POT = 18f, SHELF_POT = 11f;      // 화분 크기
    private static final float ROW = 21f;                       // 화단 줄 간격
    private static final float[] COLS = {30f, 50f, 70f};
    private static final float[] SHELF_X = {41f, 50f, 59f};
    private static final float CAB_L = 33f, CAB_R = 67f;        // 장식장 좌우

    public interface OnPotClickListener {
        void onPotClick(Habit habit);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Path tail = new Path();
    private final List<Decor> placed = new ArrayList<>();
    private final List<Habit> shown = new ArrayList<>();
    private final List<RectF> slots = new ArrayList<>();       // 화분 자리 (가상 좌표)
    private final List<Boolean> slotOnFloor = new ArrayList<>();
    private Decor preview;
    private OnPotClickListener potClickListener;
    private int hiddenCount;
    private int insetTop, insetBottom;                          // 겹쳐 가려지는 높이(px)

    // 장면 치수 (가상 단위)
    private float u = 1, ox, sceneH, visTop, visBottom;
    private float wallTop, wallBottom, gridTop, gridBottom;
    private int rows;

    public VerandaView(Context context) {
        super(context);
        init();
    }

    public VerandaView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setWillNotDraw(false);
        setClipChildren(true);
        setClipToOutline(true);
    }

    public void setOnPotClickListener(OnPotClickListener l) {
        potClickListener = l;
    }

    /** 위·아래에 겹쳐 올라오는 글자·카드 높이. 바뀔 때만 다시 배치한다 */
    public void setSceneInsets(int topPx, int bottomPx) {
        if (topPx == insetTop && bottomPx == insetBottom) return;
        insetTop = topPx;
        insetBottom = bottomPx;
        requestLayout();
        invalidate();
    }

    public void setPlants(List<Habit> habits) {
        removeAllViews();
        shown.clear();
        shown.addAll(habits);
        for (final Habit h : habits) {
            PlantView pv = new PlantView(getContext());
            pv.setPlant(h.growth(), h.health(), h.plantType);
            pv.setContentDescription(h.name + ", " + h.healthText());
            pv.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (potClickListener != null) potClickListener.onPotClick(h);
                }
            });
            addView(pv);
        }
        requestLayout();
        invalidate();
    }

    public void reloadDecor() {
        List<Decor> list = new ArrayList<>();
        for (String slot : Decor.SLOTS) {
            Decor d = Decor.placed(getContext(), slot);
            if (d != null) list.add(d);
        }
        setDecor(list);
    }

    public void setDecor(List<Decor> list) {
        placed.clear();
        placed.addAll(list);
        invalidate();
    }

    public void setPreview(Decor d) {
        preview = d;
        invalidate();
    }

    public int getHiddenCount() {
        return hiddenCount;
    }

    // ───────────── 크기 계산 ─────────────
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int mode = MeasureSpec.getMode(heightMeasureSpec), hs = MeasureSpec.getSize(heightMeasureSpec);
        int want = Math.round(w * 0.95f);                     // wrap_content 이면 거의 정사각형
        int h = mode == MeasureSpec.EXACTLY ? hs : mode == MeasureSpec.AT_MOST ? Math.min(want, hs) : want;
        setMeasuredDimension(w, h);
        compute(w, h);
        for (int i = 0; i < getChildCount(); i++) {
            int size = i < slots.size() ? Math.round(slots.get(i).width() * u) : 0;
            int spec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
            getChildAt(i).measure(spec, spec);
        }
    }

    private void compute(int w, int h) {
        if (w <= 0 || h <= 0) return;
        u = w / 100f;
        if (h / u < 95f) u = h / 95f;                         // 가로로 넓으면 세로에 맞추고 가운데로
        ox = (w - 100f * u) / 2f;
        sceneH = h / u;
        visTop = insetTop / u;
        visBottom = sceneH - insetBottom / u;
        if (visBottom - visTop < 80f) {                       // 너무 가려지면 장면을 우선
            visTop = Math.max(0, visBottom - 80f);
            if (visBottom - visTop < 80f) visBottom = Math.min(sceneH, visTop + 80f);
        }
        float wallH = Math.max(16f, Math.min(24f, (visBottom - visTop) * 0.2f));
        wallTop = visTop;
        wallBottom = visTop + wallH;
        gridTop = wallBottom + 12f;                           // 장식장 앞면 아래부터 화단

        float avail = visBottom - 2f - gridTop;
        rows = Math.max(1, Math.min(4, (int) (avail / ROW)));
        float start = gridTop + Math.max(0f, avail - rows * ROW) * 0.4f;
        gridBottom = start + rows * ROW;

        slots.clear();
        slotOnFloor.clear();
        for (int r = 0; r < rows; r++) {
            float bottom = start + (r + 1) * ROW - 3f;
            float shift = (r % 2 == 1) ? 4f : 0f;             // 줄마다 살짝 엇갈려 자연스럽게
            for (float cx : COLS) addSlot(cx + shift, bottom, POT, true);
        }
        for (float cx : SHELF_X) addSlot(cx, wallBottom + 1.2f, SHELF_POT, false);
    }

    private void addSlot(float cx, float bottom, float size, boolean floor) {
        slots.add(new RectF(cx - size / 2f, bottom - size, cx + size / 2f, bottom));
        slotOnFloor.add(floor);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int n = getChildCount();
        hiddenCount = Math.max(0, n - slots.size());
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (i >= slots.size()) {
                child.setVisibility(GONE);
                continue;
            }
            child.setVisibility(VISIBLE);
            RectF s = slots.get(i);
            int left = Math.round(X(s.left)), top = Math.round(Y(s.top));
            child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
        }
    }

    // ───────────── 그리기 ─────────────
    @Override
    protected void dispatchDraw(Canvas canvas) {
        drawWall(canvas);
        drawFloor(canvas);
        drawRails(canvas);
        drawCornerBushes(canvas);
        for (Decor d : visibleDecor()) if (isBack(d)) drawDecor(canvas, d);
        drawCabinet(canvas);
        for (Decor d : visibleDecor()) if (Decor.SLOT_RUG.equals(d.slot)) drawDecor(canvas, d);
        drawPlots(canvas);
        drawPotShadows(canvas);
        super.dispatchDraw(canvas);
        for (Decor d : visibleDecor()) if (isFront(d)) drawDecor(canvas, d);
        drawThirstyBubbles(canvas);
        Toon.fill(paint, 0);
    }

    /** 벽에 붙는 것(창문·조명)과 벽 앞 가구는 장식장보다 먼저 */
    private static boolean isBack(Decor d) {
        return Decor.SLOT_WALL.equals(d.slot) || Decor.SLOT_HANG.equals(d.slot) && d.w >= 150;
    }

    private static boolean isFront(Decor d) {
        return !isBack(d) && !Decor.SLOT_RUG.equals(d.slot);
    }

    private List<Decor> visibleDecor() {
        List<Decor> list = new ArrayList<>();
        for (Decor d : placed) {
            if (preview != null && preview.slot.equals(d.slot)) continue;
            list.add(d);
        }
        if (preview != null) list.add(preview);
        return list;
    }

    private float X(float x) { return ox + x * u; }
    private float Y(float y) { return y * u; }
    private float lw() { return Math.max(1.5f, 0.42f * u); }

    /** 집 벽: 세로 줄무늬 벽지 + 징두리판 + 아치 유리문 */
    private void drawWall(Canvas c) {
        int w = getWidth();
        Toon.fill(paint, Toon.WALL);
        c.drawRect(0, 0, w, Y(wallBottom), paint);
        Toon.fill(paint, Toon.WALL_STRIPE);
        for (float x = -100f; x < 200f; x += 7f) {
            if (X(x) > w) break;
            c.drawRect(X(x), 0, X(x + 3f), Y(wallBottom), paint);
        }
        // 아치 유리문 (가려진 위쪽까지 길게)
        float dl = 41f, dr = 59f, dTop = Math.max(wallTop + 2.5f, wallBottom - 30f);
        path.reset();
        path.moveTo(X(dl), Y(wallBottom));
        path.lineTo(X(dl), Y(dTop + 9f));
        path.quadTo(X(dl), Y(dTop), X(50), Y(dTop));
        path.quadTo(X(dr), Y(dTop), X(dr), Y(dTop + 9f));
        path.lineTo(X(dr), Y(wallBottom));
        path.close();
        Toon.shape(c, paint, path, Toon.WOOD_LIGHT, lw());
        path.reset();
        float il = dl + 2f, ir = dr - 2f, iTop = dTop + 2f;
        path.moveTo(X(il), Y(wallBottom));
        path.lineTo(X(il), Y(iTop + 7f));
        path.quadTo(X(il), Y(iTop), X(50), Y(iTop));
        path.quadTo(X(ir), Y(iTop), X(ir), Y(iTop + 7f));
        path.lineTo(X(ir), Y(wallBottom));
        path.close();
        Toon.fill(paint, Toon.SKY);
        c.drawPath(path, paint);
        int save = c.save();
        c.clipPath(path);
        drawCloud(c, 46f, iTop + 6f, 0.9f);
        Toon.fill(paint, 0x66FFFFFF);                          // 유리 반사
        drawQuad(c, il + 7f, iTop, il + 10f, iTop, il + 3f, wallBottom, il, wallBottom);
        c.restoreToCount(save);
        Toon.line(paint, lw() * 0.8f);
        c.drawPath(path, paint);
        paint.setStrokeWidth(lw() * 1.6f);
        paint.setColor(Toon.WOOD_LIGHT);
        c.drawLine(X(50), Y(iTop + 0.6f), X(50), Y(wallBottom), paint);
        Toon.line(paint, lw() * 0.6f);
        c.drawLine(X(50) - lw() * 0.8f, Y(iTop + 1f), X(50) - lw() * 0.8f, Y(wallBottom), paint);
        c.drawLine(X(50) + lw() * 0.8f, Y(iTop + 1f), X(50) + lw() * 0.8f, Y(wallBottom), paint);

        // 징두리판 (벽 아래 크림 판)
        float wt = wallBottom - 6.5f;
        Toon.fill(paint, Toon.CREAM);
        c.drawRect(0, Y(wt), X(dl), Y(wallBottom), paint);
        c.drawRect(X(dr), Y(wt), w, Y(wallBottom), paint);
        Toon.line(paint, lw() * 0.7f);
        paint.setColor(Toon.LINE_SOFT);
        for (float x = -96f; x < 200f; x += 8f) {
            if (X(x) > w) break;
            if (x > dl - 1f && x < dr + 1f) continue;
            c.drawLine(X(x), Y(wt + 1.5f), X(x), Y(wallBottom - 1f), paint);
        }
        Toon.line(paint, lw());
        c.drawLine(0, Y(wt), X(dl), Y(wt), paint);
        c.drawLine(X(dr), Y(wt), w, Y(wt), paint);
        // 걸레받이
        Toon.fill(paint, Toon.WOOD);
        c.drawRect(0, Y(wallBottom - 1.4f), w, Y(wallBottom), paint);
        Toon.line(paint, lw());
        c.drawLine(0, Y(wallBottom), w, Y(wallBottom), paint);
    }

    private void drawCloud(Canvas c, float cx, float cy, float k) {
        Toon.fill(paint, 0xFFFFFFFF);
        c.drawCircle(X(cx - 2.6f * k), Y(cy + 0.6f * k), 2.2f * k * u, paint);
        c.drawCircle(X(cx), Y(cy - 0.6f * k), 2.9f * k * u, paint);
        c.drawCircle(X(cx + 2.8f * k), Y(cy + 0.6f * k), 2f * k * u, paint);
        rect.set(X(cx - 4.6f * k), Y(cy), X(cx + 4.6f * k), Y(cy + 2.6f * k));
        c.drawRoundRect(rect, 1.3f * k * u, 1.3f * k * u, paint);
    }

    /** 크림 타일 바닥: 옅은 줄눈 + 교차점의 작은 점 + 햇빛 자국 */
    private void drawFloor(Canvas c) {
        int w = getWidth(), h = getHeight();
        Toon.fill(paint, Toon.TILE);
        c.drawRect(0, Y(wallBottom), w, h, paint);
        float t = 12.5f;
        Toon.line(paint, Math.max(1f, 0.28f * u));
        paint.setColor(Toon.TILE_LINE);
        for (float x = 0; X(x) < w; x += t) {
            c.drawLine(X(x), Y(wallBottom), X(x), h, paint);
            if (x > 0) c.drawLine(X(-x), Y(wallBottom), X(-x), h, paint);
        }
        for (float y = wallBottom + t * 0.7f; Y(y) < h; y += t) c.drawLine(0, Y(y), w, Y(y), paint);
        Toon.fill(paint, Toon.IVORY);
        for (float x = t / 2f; X(x) < w; x += t)
            for (float y = wallBottom + t * 0.7f + t / 2f; Y(y) < h; y += t) {
                c.drawCircle(X(x), Y(y), 0.45f * u, paint);
            }
        // 벽 아래 그늘 띠
        Toon.fill(paint, 0x14805A3C);
        c.drawRect(0, Y(wallBottom), w, Y(wallBottom + 2.2f), paint);
        // 유리문에서 들어오는 햇빛
        Toon.fill(paint, 0x40FFFFFF);
        drawQuad(c, 41f, wallBottom + 2f, 59f, wallBottom + 2f, 72f, wallBottom + 34f, 46f, wallBottom + 34f);
        drawSparkle(c, 64f, wallBottom + 22f, 1.4f);
        drawSparkle(c, 52f, wallBottom + 30f, 1f);
    }

    private void drawSparkle(Canvas c, float x, float y, float k) {
        if (y > visBottom) return;
        Toon.fill(paint, 0xE6FFFFFF);
        path.reset();
        path.moveTo(X(x), Y(y - k));
        path.quadTo(X(x), Y(y), X(x + k), Y(y));
        path.quadTo(X(x), Y(y), X(x), Y(y + k));
        path.quadTo(X(x), Y(y), X(x - k), Y(y));
        path.quadTo(X(x), Y(y), X(x), Y(y - k));
        c.drawPath(path, paint);
    }

    /** 양옆 둥근 나무 난간: 세로 손잡이 + 일정 간격의 기둥 머리 */
    private void drawRails(Canvas c) {
        float bottom = sceneH + 2f;
        for (int side = 0; side < 2; side++) {
            // 가로 화면처럼 장면 양옆에 남는 공간이 있으면 난간을 뷰 가장자리로
            float edgeL = -ox / u, edgeR = (getWidth() - ox) / u;
            float l = side == 0 ? edgeL + 1.2f : edgeR - RAIL + 1.3f;
            rect.set(X(l), Y(wallBottom - 2f), X(l + 3f), Y(bottom));
            Toon.roundRect(c, paint, rect, 1.5f * u, Toon.WOOD, lw());
            Toon.dashLine(c, paint, X(l + 1f), Y(wallBottom), X(l + 1f), Y(bottom), 0.3f * u);
            for (float y = wallBottom + 3f; y < bottom; y += 14f) {
                float pl = l - 1f;
                rect.set(X(pl), Y(y), X(pl + 5f), Y(y + 5.6f));
                Toon.roundRect(c, paint, rect, 1.6f * u, Toon.WOOD_SHADE, lw());
                rect.set(X(pl), Y(y), X(pl + 5f), Y(y + 4f));
                Toon.roundRect(c, paint, rect, 1.6f * u, Toon.WOOD_LIGHT, lw());
            }
        }
    }

    /** 바닥 구석의 둥근 꽃덤불 */
    private void drawCornerBushes(Canvas c) {
        drawBush(c, 9.5f, wallBottom + 1f, 1f, Toon.PINK);
        drawBush(c, 90.5f, wallBottom + 1f, 1f, Toon.BUTTER);
    }

    private void drawBush(Canvas c, float cx, float by, float k, int flower) {
        rect.set(X(cx - 5.5f * k), Y(by - 1.2f), X(cx + 5.5f * k), Y(by + 1.6f));
        Toon.shadow(c, paint, rect);
        float[][] blobs = {{-2.8f, -2.6f, 3f}, {2.8f, -2.6f, 3f}, {0f, -4.4f, 3.4f}};
        Toon.line(paint, lw());
        for (float[] b : blobs) c.drawCircle(X(cx + b[0] * k), Y(by + b[1] * k), b[2] * k * u, paint);
        Toon.fill(paint, Toon.SAGE);
        for (float[] b : blobs) c.drawCircle(X(cx + b[0] * k), Y(by + b[1] * k), b[2] * k * u, paint);
        Toon.fill(paint, Toon.SAGE_SHADE);
        rect.set(X(cx - 5f * k), Y(by - 2.4f * k), X(cx + 5f * k), Y(by + 0.2f * k));
        c.drawRoundRect(rect, 1.2f * u, 1.2f * u, paint);
        Toon.flower(c, paint, X(cx - 2.2f * k), Y(by - 4.4f * k), 0.9f * k * u, flower, lw() * 0.6f);
        Toon.flower(c, paint, X(cx + 2.4f * k), Y(by - 3f * k), 0.8f * k * u, Toon.CREAM, lw() * 0.6f);
    }

    /** 벽 앞 낮은 나무 장식장 (위에 작은 화분 3개) */
    private void drawCabinet(Canvas c) {
        float top = wallBottom - 3.2f, mid = wallBottom + 1.6f, bot = wallBottom + 9.5f;
        rect.set(X(CAB_L - 1f), Y(bot - 1.2f), X(CAB_R + 1f), Y(bot + 1.6f));
        Toon.shadow(c, paint, rect);
        for (float lx : new float[]{CAB_L + 1.5f, CAB_R - 4f}) {
            rect.set(X(lx), Y(bot - 2f), X(lx + 2.5f), Y(bot + 0.8f));
            Toon.roundRect(c, paint, rect, 0.8f * u, Toon.WOOD_SHADE, lw());
        }
        rect.set(X(CAB_L), Y(top), X(CAB_R), Y(bot));
        Toon.roundRect(c, paint, rect, 1.6f * u, Toon.WOOD_SHADE, lw());       // 앞면
        rect.set(X(CAB_L), Y(top), X(CAB_R), Y(mid));
        Toon.roundRect(c, paint, rect, 1.6f * u, Toon.WOOD_LIGHT, lw());       // 윗면
        Toon.dashLine(c, paint, X(CAB_L + 2f), Y(top + 1.4f), X(CAB_R - 2f), Y(top + 1.4f), 0.32f * u);
        // 문 두 짝 + 손잡이
        float dm = (CAB_L + CAB_R) / 2f;
        for (int i = 0; i < 2; i++) {
            float l = i == 0 ? CAB_L + 2f : dm + 0.8f, r = i == 0 ? dm - 0.8f : CAB_R - 2f;
            rect.set(X(l), Y(mid + 1.2f), X(r), Y(bot - 1.2f));
            Toon.roundRect(c, paint, rect, 1f * u, Toon.WOOD, lw() * 0.8f);
        }
        Toon.circle(c, paint, X(dm - 2.2f), Y((mid + bot) / 2f), 0.6f * u, Toon.BUTTER, lw() * 0.6f);
        Toon.circle(c, paint, X(dm + 2.2f), Y((mid + bot) / 2f), 0.6f * u, Toon.BUTTER, lw() * 0.6f);
    }

    /** 바닥 화분 자리마다 둥근 흙 화단 칸 (빈 칸도 보여 "여기 심을 수 있다"는 느낌) */
    private void drawPlots(Canvas c) {
        for (int i = 0; i < slots.size(); i++) {
            if (!slotOnFloor.get(i)) continue;
            RectF s = slots.get(i);
            float cx = s.centerX(), by = s.bottom;
            if (i >= getChildCount()) {                                         // 빈 칸: 옅은 점선 자리만
                rect.set(X(cx - 9.5f), Y(by - 6f), X(cx + 9.5f), Y(by + 2.4f));
                Toon.fill(paint, 0x1A9C7B62);
                c.drawRoundRect(rect, 3f * u, 3f * u, paint);
                Toon.dash(paint, 0.32f * u);
                paint.setColor(0x8C9C7B62);
                c.drawRoundRect(rect, 3f * u, 3f * u, paint);
                paint.setPathEffect(null);
                continue;
            }
            rect.set(X(cx - 10f), Y(by - 6.5f), X(cx + 10f), Y(by + 3.2f));
            Toon.roundRect(c, paint, rect, 3.2f * u, 0xFFC79D74, lw());        // 흙 둘레 (앞면)
            rect.set(X(cx - 10f), Y(by - 6.5f), X(cx + 10f), Y(by + 1.4f));
            Toon.roundRect(c, paint, rect, 3.2f * u, 0xFFDDB88C, lw());        // 흙 윗면
        }
    }

    private void drawQuad(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        path.reset();
        path.moveTo(X(x1), Y(y1));
        path.lineTo(X(x2), Y(y2));
        path.lineTo(X(x3), Y(y3));
        path.lineTo(X(x4), Y(y4));
        path.close();
        c.drawPath(path, paint);
    }

    /** 화분 아래 그림자 */
    private void drawPotShadows(Canvas c) {
        for (int i = 0; i < getChildCount() && i < slots.size(); i++) {
            RectF s = slots.get(i);
            float k = s.width() / POT;
            rect.set(X(s.centerX() - 6.5f * k), Y(s.bottom - 1.6f * k), X(s.centerX() + 6.5f * k), Y(s.bottom + 0.9f * k));
            Toon.shadow(c, paint, rect);
        }
    }

    // ───────────── 꾸미기 오브젝트: 자리마다 장면 안의 위치·크기 ─────────────
    private void drawDecor(Canvas c, Decor d) {
        float k, x, y, sy = 1f;
        float wallH = wallBottom - wallTop;
        switch (d.slot) {
            case Decor.SLOT_HANG:
                if (d.w >= 150) {                   // 전구 줄: 벽 위쪽을 가로지른다
                    k = (100f - 2 * RAIL) / d.w;
                    x = RAIL;
                    y = wallTop + 0.5f;
                } else {                            // 풍선·별 조명: 벽 오른쪽에 매달림
                    k = Math.min(0.42f, (wallH + 4f) / d.h);
                    x = 80f - d.w * k / 2f;
                    y = wallTop;
                }
                break;
            case Decor.SLOT_WALL:                   // 창문·새집: 벽 왼쪽
                k = Math.min(0.42f, (wallH - 4f) / d.h);
                x = 21f - d.w * k / 2f;
                y = wallTop + 1.5f;
                break;
            case Decor.SLOT_RUG:                    // 러그: 화단 가운데 바닥
                k = 84f / d.w;
                x = 50f - d.w * k / 2f + 2f;
                y = (gridTop + gridBottom) / 2f - d.h * k / 2f;
                break;
            case Decor.SLOT_LEFT:                   // 의자·소파: 벽 앞 왼쪽
                k = 0.36f;
                x = RAIL + 1f;
                y = wallBottom + 13f - d.h * k;
                break;
            case Decor.SLOT_RIGHT:                  // 물뿌리개·분수: 벽 앞 오른쪽
                k = d.w > 30 ? 0.38f : 0.46f;
                x = 100f - RAIL - 2f - d.w * k;
                y = wallBottom + 12f - d.h * k;
                break;
            default:                                // 반려동물: 맨 앞 왼쪽 구석
                k = 14f / d.w;
                x = RAIL + 1.5f;
                y = visBottom - 2f - d.h * k;
                break;
        }
        int save = c.save();
        c.translate(X(x), Y(y));
        c.scale(u * k, u * k * sy);
        d.draw(c, paint, path, rect);
        c.restoreToCount(save);
        Toon.fill(paint, 0);
    }

    /** 오늘 물을 못 받은 화분 위에 게임풍 말풍선 (물방울 두 개) */
    private void drawThirstyBubbles(Canvas c) {
        for (int i = 0; i < getChildCount() && i < shown.size(); i++) {
            View v = getChildAt(i);
            Habit h = shown.get(i);
            if (v.getVisibility() != VISIBLE || h.checkedToday || h.isBloomed()) continue;
            float s = v.getWidth() / 30f;           // 화분 크기에 맞춘 단위
            float cx = v.getRight() - 4.5f * s, cy = v.getTop() + 3.5f * s;
            float bw = 5.4f * s, bh = 3.8f * s;
            path.reset();
            rect.set(cx - bw, cy - bh, cx + bw, cy + bh);
            path.addRoundRect(rect, 2.4f * s, 2.4f * s, Path.Direction.CW);
            tail.reset();
            tail.moveTo(cx - 2.4f * s, cy + bh - 0.6f * s);
            tail.lineTo(cx - 3.6f * s, cy + bh + 2.4f * s);
            tail.lineTo(cx + 0.2f * s, cy + bh - 0.6f * s);
            tail.close();
            path.op(tail, Path.Op.UNION);
            Toon.shape(c, paint, path, 0xFFFFFFFF, Math.max(1.4f, 0.75f * s));
            for (int k = 0; k < 2; k++) {
                float dx = cx + (k == 0 ? -1.9f : 1.9f) * s, dy = cy + (k == 0 ? -0.4f : 0.4f) * s;
                path.reset();
                path.moveTo(dx, dy - 2.2f * s);
                path.quadTo(dx + 1.9f * s, dy + 0.4f * s, dx, dy + 1.8f * s);
                path.quadTo(dx - 1.9f * s, dy + 0.4f * s, dx, dy - 2.2f * s);
                path.close();
                Toon.fill(paint, Toon.SKY_SHADE);
                c.drawPath(path, paint);
            }
        }
    }
}
