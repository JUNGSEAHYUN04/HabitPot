package kr.co.company.habitpot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * "베란다" 장면을 그리는 커스텀 뷰그룹. (3장 뷰그룹, 4장 커스텀 뷰·터치 이벤트)
 *
 * 구도: 정면에서 들여다본 세로형 베란다 (한 점 투시).
 *  - 안쪽 벽 위쪽에 타공판(작은 선반), 아래쪽에 나무 선반장(최대 3단)
 *  - 왼쪽은 옆벽, 오른쪽은 햇빛이 들어오는 난간과 하늘
 *  - 바닥은 투시선이 있는 타일, 햇빛 자국이 비스듬히 떨어진다
 * 자라는 중인 화분은 자식 뷰(PlantView)로 선반장 → 바닥 앞쪽 → 타공판 선반 순서로 놓인다.
 * 화분을 누르면 OnPotClickListener 로 알려준다 (내 베란다: 상세 화면 / 친구 베란다: 응원 물방울).
 *
 * 오브젝트(선반·타공판·덩굴 화분·가랜드·난간·말풍선)는 DESIGN.md 8장 "몽글 파스텔" 붓(Toon)으로 그린다.
 * 벽·바닥·하늘 같은 배경과 배치는 그대로다.
 *
 * 좌표: 가로 100 가상 단위(u = 뷰 너비 / 100). 세로는 뷰 비율만큼 늘어난다.
 * 홈처럼 위·아래에 글자와 카드가 겹쳐 올라오는 화면은 setSceneInsets 로 가려지는 높이를 알려주면
 * 선반과 화분을 보이는 영역 안에 맞춰 배치한다. 벽·바닥 그림은 가려지는 곳까지 화면 전체를 채운다.
 */
public class VerandaView extends ViewGroup {
    private static final float WALL_L = 16f, WALL_R = 80f;     // 안쪽 벽 좌우
    private static final float PERSPECTIVE = 0.55f;             // 바닥 옆선 기울기
    private static final float FLOOR_DEPTH = 26f;               // 보이는 바닥 깊이
    private static final float FLOOR_POT = 36f, PEG_POT = 14f;
    private static final float[] SHELF_X = {50f, 28.5f, 71.5f};
    private static final float[] SHELF_X4 = {40.5f, 59.5f, 22f, 78f};     // 가운데부터 채운다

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
    private float u = 1, ox, sceneH, visTop, visBottom, floorBack, backTop, topBoard;
    private float pegTop, pegBottom, tierGap, shelfPot;
    private int tiers;
    private boolean hasPeg;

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
        floorBack = visBottom - FLOOR_DEPTH;
        // 천장선은 위쪽 제목 뒤로 숨겨, 보이는 곳은 벽(타공판)으로 채운다
        backTop = Math.max(3f, Math.min(visTop * 0.3f, floorBack - 60f));

        // 화분은 선반장에만 놓는다 (바닥·타공판에는 놓지 않는다). 기본 2단 × 3칸,
        // 화분이 많으면 한 단에 4칸, 그래도 넘치면 3단
        int n = getChildCount();
        int perTier = n > 6 ? 4 : 3;
        float avail = floorBack - visTop;
        tiers = n > 8 ? 3 : 2;
        tierGap = Math.min(39f, (avail - 16f) / tiers);
        if (tiers == 3 && tierGap < 20f) tiers = 2;
        tierGap = Math.min(39f, (avail - 16f) / 2f);
        if (tierGap < 17f) {
            tiers = 1;
            tierGap = Math.min(39f, avail - 16f);
        }
        tierGap = Math.max(14f, tierGap);
        shelfPot = Math.min(perTier == 4 ? 22f : 31f, tierGap - 5f);
        topBoard = floorBack - 3f - (tiers - 1) * tierGap;
        pegTop = backTop + 5f;
        pegBottom = Math.min(topBoard - shelfPot - 4f, pegTop + 60f);
        hasPeg = pegBottom - pegTop >= 18f;

        slots.clear();
        slotOnFloor.clear();
        for (int k = 0; k < tiers; k++) {
            float board = floorBack - 3f - k * tierGap;
            for (float cx : perTier == 4 ? SHELF_X4 : SHELF_X) addSlot(cx, board, shelfPot, false);
        }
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
        drawRoom(canvas);
        drawPegboard(canvas);
        drawShelfUnit(canvas);
        for (Decor d : visibleDecor()) if (!Decor.SLOT_PET.equals(d.slot)) drawDecor(canvas, d);
        drawPotShadows(canvas);
        super.dispatchDraw(canvas);
        for (Decor d : visibleDecor()) if (Decor.SLOT_PET.equals(d.slot)) drawDecor(canvas, d);
        drawThirstyBubbles(canvas);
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

    /** 바닥 옆선: 안쪽 모서리에서 앞으로 나올수록 벌어진다 */
    private float leftEdge(float y) { return WALL_L - PERSPECTIVE * (y - floorBack); }
    private float rightEdge(float y) { return WALL_R + PERSPECTIVE * (y - floorBack); }

    private void drawRoom(Canvas c) {
        int w = getWidth(), h = getHeight();
        float bottom = sceneH;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);

        // 천장
        paint.setColor(0xFFF4EEDF);
        c.drawRect(0, 0, w, h, paint);

        // 오른쪽: 하늘 + 먼 건물
        paint.setShader(new LinearGradient(0, Y(backTop), 0, Y(floorBack + 10),
                0xFFE4EFEE, 0xFFF8F5E8, Shader.TileMode.CLAMP));
        c.drawRect(X(WALL_R), Y(backTop), w, h, paint);
        paint.setShader(null);
        paint.setColor(0xFFE9E3D2);
        c.drawRect(X(86), Y(floorBack - 38), X(97), h, paint);
        paint.setColor(0xFFF1ECDD);
        c.drawRect(X(93), Y(floorBack - 26), w, h, paint);

        // 몽실몽실 구름
        drawCloud(c, 89f, floorBack - 46f, 1f);
        drawCloud(c, 96f, floorBack - 30f, 0.75f);

        // 오른쪽 천장 슬래브
        paint.setColor(0xFFEBD9BE);
        path.reset();
        path.moveTo(X(WALL_R), Y(backTop));
        path.lineTo(w, Y(backTop - 6));
        path.lineTo(w, Y(backTop - 2));
        path.lineTo(X(WALL_R), Y(backTop + 2.5f));
        path.close();
        c.drawPath(path, paint);

        // 왼쪽 옆벽
        paint.setColor(0xFFEFE8D5);
        path.reset();
        path.moveTo(0, 0);
        path.lineTo(X(WALL_L), Y(backTop));
        path.lineTo(X(WALL_L), Y(floorBack));
        path.lineTo(X(leftEdge(bottom)), h);
        path.lineTo(0, h);
        path.close();
        c.drawPath(path, paint);
        paint.setColor(0xFFF9EEDC);      // 옆벽에 비친 햇빛
        path.reset();
        path.moveTo(X(4), Y(floorBack - 34));
        path.lineTo(X(11), Y(floorBack - 40));
        path.lineTo(X(11), Y(floorBack - 6));
        path.lineTo(X(4), Y(floorBack + 2));
        path.close();
        c.drawPath(path, paint);

        // 안쪽 벽
        paint.setColor(0xFFFCF8EC);
        c.drawRect(X(WALL_L), Y(backTop), X(WALL_R), Y(floorBack), paint);
        paint.setColor(0xFFE8D4B6);
        c.drawRect(X(WALL_L), Y(backTop), X(WALL_R), Y(backTop + 0.6f), paint);
        c.drawRect(X(WALL_L), Y(backTop), X(WALL_L + 0.6f), Y(floorBack), paint);
        c.drawRect(X(WALL_R - 0.6f), Y(backTop), X(WALL_R), Y(floorBack), paint);
        // 작은 물방울무늬 벽지
        paint.setColor(0x40F5B8C4);
        boolean odd = false;
        for (float y = backTop + 4f; y < floorBack - 3f; y += 5f) {
            for (float x = WALL_L + (odd ? 5.5f : 3f); x < WALL_R - 1.5f; x += 5f)
                c.drawCircle(X(x), Y(y), 0.55f * u, paint);
            odd = !odd;
        }
        // 오른쪽에서 비스듬히 들어오는 햇살
        paint.setColor(0x26FFE3A0);
        drawQuad(c, WALL_R, backTop + 8f, WALL_R, backTop + 30f, 46f, floorBack, 30f, floorBack);
        // 걸레받이
        paint.setColor(0xFFF6D6DC);
        c.drawRect(X(WALL_L), Y(floorBack - 1.6f), X(WALL_R), Y(floorBack), paint);

        // 바닥 타일
        path.reset();
        path.moveTo(X(WALL_L), Y(floorBack));
        path.lineTo(X(WALL_R), Y(floorBack));
        path.lineTo(X(rightEdge(bottom)), Y(bottom));
        path.lineTo(X(leftEdge(bottom)), Y(bottom));
        path.close();
        paint.setColor(0xFFFBEFE6);
        c.drawPath(path, paint);
        int save = c.save();
        c.clipPath(path);
        paint.setColor(0xFFF3DED3);
        paint.setStyle(Paint.Style.STROKE);
        float vy = floorBack - (WALL_R - WALL_L) / 2f / PERSPECTIVE;   // 소실점
        float vx = (WALL_L + WALL_R) / 2f;
        paint.setStrokeWidth(Math.max(1f, 0.25f * u));
        for (int i = -6; i <= 14; i++) {
            float bx = WALL_L + i * 8f;
            float t = (bottom - vy) / (floorBack - vy);
            c.drawLine(X(vx), Y(vy), X(vx + (bx - vx) * t), Y(bottom), paint);
        }
        float d = 2.5f;
        for (float y = floorBack + d; y < bottom; y += d) {
            c.drawLine(0, Y(y), w, Y(y), paint);
            d *= 1.35f;
        }
        // 비스듬한 햇빛 자국
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x40FFFFFF);
        drawQuad(c, 44, floorBack + 4, 60, floorBack + 4, 54, floorBack + 22, 30, floorBack + 22);
        drawQuad(c, 64, floorBack + 4, 74, floorBack + 4, 72, floorBack + 22, 58, floorBack + 22);
        c.restoreToCount(save);

        // 난간 아래 턱 (바닥 오른쪽 바깥)
        paint.setColor(0xFFEADFC8);
        path.reset();
        path.moveTo(X(WALL_R), Y(floorBack));
        path.lineTo(X(rightEdge(bottom)), Y(bottom));
        path.lineTo(w, Y(bottom));
        path.lineTo(w, Y(floorBack + 1));
        path.close();
        c.drawPath(path, paint);

        drawRailing(c, bottom);
        // 옆벽 하트 액자는 뺐다
        drawFloorFlowers(c);
        drawBunting(c);
        drawHangingIvy(c);
        drawSparkles(c);
    }

    private void drawCloud(Canvas c, float cx, float cy, float k) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xF2FFFFFF);
        c.drawCircle(X(cx - 3.2f * k), Y(cy + 0.6f * k), 2.6f * k * u, paint);
        c.drawCircle(X(cx), Y(cy - 0.8f * k), 3.4f * k * u, paint);
        c.drawCircle(X(cx + 3.4f * k), Y(cy + 0.6f * k), 2.4f * k * u, paint);
        rect.set(X(cx - 5.6f * k), Y(cy), X(cx + 5.6f * k), Y(cy + 3f * k));
        c.drawRoundRect(rect, 1.5f * k * u, 1.5f * k * u, paint);
    }

    // ───────────── 장면 속 오브젝트 (DESIGN.md 8장 몽글 파스텔: 갈색 선 + 2톤 + 흰 점선) ─────────────
    private float lw() { return Math.max(1.5f, 0.42f * u); }

    /** 왼쪽 옆벽의 작은 하트 액자 */
    private void drawWallFrame(Canvas c) {
        float l = 4f, t = floorBack - 44f, r = 12f, b = floorBack - 35f;
        if (t < visTop + 2f) return;
        rect.set(X(l), Y(t), X(r), Y(b));
        Toon.roundRect(c, paint, rect, 1.4f * u, Toon.WOOD, lw());
        rect.set(X(l + 1.3f), Y(t + 1.3f), X(r - 1.3f), Y(b - 1.3f));
        Toon.roundRect(c, paint, rect, 0.7f * u, Toon.CREAM, lw() * 0.7f);
        Toon.dashLine(c, paint, X(l + 1f), Y(t + 0.65f), X(r - 1f), Y(t + 0.65f), 0.28f * u);
        float cx = (l + r) / 2f, cy = (t + b) / 2f + 0.3f;
        path.reset();
        path.moveTo(X(cx), Y(cy + 1.9f));
        path.cubicTo(X(cx - 3.2f), Y(cy - 0.2f), X(cx - 1.6f), Y(cy - 2.6f), X(cx), Y(cy - 1f));
        path.cubicTo(X(cx + 1.6f), Y(cy - 2.6f), X(cx + 3.2f), Y(cy - 0.2f), X(cx), Y(cy + 1.9f));
        path.close();
        Toon.shape(c, paint, path, Toon.PINK, lw() * 0.7f);
    }

    /** 바닥과 벽이 만나는 곳의 작은 꽃덤불 */
    private void drawFloorFlowers(Canvas c) {
        float[] xs = {19.5f, 76.5f};
        int[] petals = {Toon.PINK, Toon.SKY};
        for (int f = 0; f < xs.length; f++) {
            float x = xs[f], y = floorBack + 0.8f;
            float[][] blobs = {{-1.5f, -1.4f, 1.6f}, {1.5f, -1.4f, 1.6f}, {0f, -2.4f, 1.8f}};
            Toon.line(paint, lw() * 0.8f);
            for (float[] bl : blobs) c.drawCircle(X(x + bl[0]), Y(y + bl[1]), bl[2] * u, paint);
            Toon.fill(paint, Toon.SAGE);
            for (float[] bl : blobs) c.drawCircle(X(x + bl[0]), Y(y + bl[1]), bl[2] * u, paint);
            Toon.flower(c, paint, X(x - 0.8f), Y(y - 2.6f), 0.6f * u, petals[f], lw() * 0.45f);
            Toon.flower(c, paint, X(x + 1.4f), Y(y - 1.6f), 0.5f * u, Toon.CREAM, lw() * 0.45f);
        }
    }

    /** 타공판 아래로 늘어진 알록달록 가랜드 */
    private void drawBunting(Canvas c) {
        float y0 = (hasPeg ? pegBottom : topBoard - shelfPot - 4f) + 2f;
        if (y0 < visTop + 1f) return;
        float l = WALL_L + 1f, r = WALL_R - 1f, sag = 2.5f;
        Toon.line(paint, Math.max(1f, 0.28f * u));
        paint.setColor(Toon.LINE_SOFT);
        path.reset();
        path.moveTo(X(l), Y(y0));
        path.quadTo(X((l + r) / 2f), Y(y0 + sag * 2f), X(r), Y(y0));
        c.drawPath(path, paint);
        int[] colors = {Toon.PINK, Toon.BUTTER, Toon.SAGE, Toon.SKY, Toon.LAVENDER};
        int n = 9;
        for (int i = 0; i < n; i++) {
            float t = (i + 0.5f) / n, x = l + (r - l) * t;
            float y = y0 + sag * 4f * t * (1f - t);
            path.reset();
            path.moveTo(X(x - 2f), Y(y));
            path.lineTo(X(x + 2f), Y(y));
            path.quadTo(X(x + 0.4f), Y(y + 3.2f), X(x), Y(y + 3.6f));
            path.quadTo(X(x - 0.4f), Y(y + 3.2f), X(x - 2f), Y(y));
            path.close();
            Toon.shape(c, paint, path, colors[i % colors.length], lw() * 0.7f);
        }
        Toon.fill(paint, 0);
    }

    /** 햇빛 속 반짝이 */
    private void drawSparkles(Canvas c) {
        float[][] at = {{58f, floorBack + 8f, 1f}, {40f, floorBack + 16f, 0.7f}, {70f, floorBack - 20f, 0.8f}, {34f, floorBack - 6f, 0.6f}};
        Toon.fill(paint, 0xE6FFFFFF);
        for (float[] a : at) {
            float x = a[0], y = a[1], k = a[2] * 1.6f;
            if (y < visTop) continue;
            path.reset();
            path.moveTo(X(x), Y(y - k));
            path.quadTo(X(x), Y(y), X(x + k), Y(y));
            path.quadTo(X(x), Y(y), X(x), Y(y + k));
            path.quadTo(X(x), Y(y), X(x - k), Y(y));
            path.quadTo(X(x), Y(y), X(x), Y(y - k));
            c.drawPath(path, paint);
        }
    }

    /** 왼쪽 위 천장에 매달린 덩굴 화분 (장식, 누를 수 없음) */
    private void drawHangingIvy(Canvas c) {
        float cx = 9f, top = 0f, potY = Math.max(backTop + 10f, visTop + 5f);
        Toon.line(paint, Math.max(1f, 0.28f * u));
        paint.setColor(Toon.LINE_SOFT);
        c.drawLine(X(cx), Y(top), X(cx - 3.5f), Y(potY), paint);
        c.drawLine(X(cx), Y(top), X(cx + 3.5f), Y(potY), paint);
        // 늘어진 덩굴: 동글동글한 잎이 줄지어
        float[][] vines = {{-4f, 14f}, {-1.5f, 20f}, {1.5f, 11f}, {4f, 17f}};
        for (int v = 0; v < vines.length; v++) {
            float vx = cx + vines[v][0], len = vines[v][1];
            for (float t = 0; t <= len; t += 2.8f) {
                float lx = vx + (float) Math.sin((t + v * 3) * 0.7f) * 1.1f;
                Toon.heartLeaf(c, paint, path, X(lx), Y(potY + 2.6f + t), 2.6f * u, ((int) t + v) % 2 == 0 ? 160 : 200,
                        ((int) t + v) % 2 == 0 ? 0xFFB5CC88 : 0xFF97B26D, lw() * 0.6f);
            }
        }
        // 위로 솟은 잎 덩어리
        rect.set(X(cx - 5f), Y(potY - 3.2f), X(cx + 5f), Y(potY + 1.5f));
        Toon.oval(c, paint, rect, Toon.LEAF, lw() * 0.8f);
        // 화분: 앞면 + 테두리 띠
        path.reset();
        path.moveTo(X(cx - 4.2f), Y(potY));
        path.lineTo(X(cx + 4.2f), Y(potY));
        path.lineTo(X(cx + 3.2f), Y(potY + 5f));
        path.quadTo(X(cx + 3f), Y(potY + 5.6f), X(cx + 2.4f), Y(potY + 5.6f));
        path.lineTo(X(cx - 2.4f), Y(potY + 5.6f));
        path.quadTo(X(cx - 3f), Y(potY + 5.6f), X(cx - 3.2f), Y(potY + 5f));
        path.close();
        Toon.shape(c, paint, path, 0xFFE2AE8C, lw() * 0.8f);
        rect.set(X(cx - 5f), Y(potY - 0.6f), X(cx + 5f), Y(potY + 1.6f));
        Toon.roundRect(c, paint, rect, 1f * u, 0xFFE2AE8C, lw() * 0.8f);
        Toon.dashLine(c, paint, X(cx - 3.4f), Y(potY + 0.5f), X(cx + 1f), Y(potY + 0.5f), 0.25f * u);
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

    /** 오른쪽 난간: 바닥 옆선을 따라 앞으로 올수록 크게 (둥근 나무 살 + 갈색 선) */
    private void drawRailing(Canvas c, float bottom) {
        float vy = floorBack - (WALL_R - WALL_L) / 2f / PERSPECTIVE;
        float prevX = -1, prevY = 0;
        float step = 2.4f;
        for (float y = floorBack; y <= bottom + 20; y += step) {
            float f = (y - vy) / (floorBack - vy);
            float x = rightEdge(y), top = y - 19f * f;
            Toon.line(paint, (0.5f * f + 0.35f) * u);
            c.drawLine(X(x), Y(y), X(x), Y(top), paint);
            paint.setStrokeWidth(0.5f * f * u);
            paint.setColor(Toon.WOOD);
            c.drawLine(X(x), Y(y), X(x), Y(top), paint);
            if (prevX >= 0) {
                Toon.line(paint, (1.1f * f + 0.35f) * u);
                c.drawLine(X(prevX), Y(prevY), X(x), Y(top), paint);
                paint.setStrokeWidth(1.1f * f * u);
                paint.setColor(Toon.WOOD_LIGHT);
                c.drawLine(X(prevX), Y(prevY), X(x), Y(top), paint);
            }
            prevX = x;
            prevY = top;
            step *= 1.25f;
            if (X(x) > getWidth()) break;
        }
        Toon.fill(paint, 0);
    }

    /** 타공판 + 작은 선반 + 걸어 둔 모종삽 */
    private void drawPegboard(Canvas c) {
        if (!hasPeg) return;
        float l = 38f, r = 76f;
        rect.set(X(l), Y(pegTop), X(r), Y(pegBottom));
        Toon.roundRect(c, paint, rect, 1.8f * u, Toon.CREAM, lw());
        Toon.dashLine(c, paint, X(l + 2f), Y(pegTop + 1f), X(r - 2f), Y(pegTop + 1f), 0.3f * u);
        Toon.fill(paint, 0xFFE9D9BE);
        for (float y = pegTop + 2.6f; y < pegBottom - 1f; y += 2.6f)
            for (float x = l + 2f; x < r - 1f; x += 2.6f) c.drawCircle(X(x), Y(y), 0.32f * u, paint);
        drawBoard(c, 44f, 72f, pegBottom - 7f, 1.6f);
        Toon.vine(c, paint, path, X(l + 3f), Y(pegTop + 0.4f), X(l + 22f), Y(pegTop + 0.6f), 3f * u, 3.2f * u, 5, lw() * 0.8f, new int[]{Toon.LAVENDER});
        // 모종삽: 나무 손잡이 + 하늘색 삽날
        float tx = 41.5f, ty = pegTop + 4f;
        rect.set(X(tx - 0.8f), Y(ty), X(tx + 0.8f), Y(ty + 7f));
        Toon.roundRect(c, paint, rect, 0.8f * u, Toon.WOOD, lw() * 0.7f);
        path.reset();
        path.moveTo(X(tx - 1.9f), Y(ty + 7f));
        path.lineTo(X(tx + 1.9f), Y(ty + 7f));
        path.quadTo(X(tx + 1.9f), Y(ty + 12f), X(tx), Y(ty + 13.5f));
        path.quadTo(X(tx - 1.9f), Y(ty + 12f), X(tx - 1.9f), Y(ty + 7f));
        path.close();
        Toon.shape(c, paint, path, Toon.SKY, lw() * 0.7f);
    }

    /** 나무 선반장 (단 수는 화면 높이에 따라 1~3) */
    private void drawShelfUnit(Canvas c) {
        float l = 14f, r = 86f;
        rect.set(X(l - 1), Y(floorBack - 0.6f), X(r + 2), Y(floorBack + 2.4f));
        Toon.shadow(c, paint, rect);
        float pr = 0.9f * u;
        for (float px : new float[]{l + 0.5f, r - 2.4f}) {
            rect.set(X(px), Y(topBoard - 1f), X(px + 1.9f), Y(floorBack + 0.8f));
            Toon.roundRect(c, paint, rect, pr, Toon.WOOD_SHADE, lw());
        }
        for (int k = 0; k < tiers; k++) drawBoard(c, l, r, floorBack - 3f - k * tierGap, 3f);
        // 맨 윗단과 왼쪽 기둥을 타고 내려오는 아이비 덩굴 (꽃이 군데군데)
        int[] fl = {Toon.PINK, Toon.BUTTER};
        Toon.vine(c, paint, path, X(l + 1f), Y(topBoard + 0.4f), X(l + 18f), Y(topBoard + 1.2f), 3.2f * u, 3.8f * u, 5, lw() * 0.8f, fl);
        Toon.vine(c, paint, path, X(r - 16f), Y(topBoard + 1f), X(r - 1f), Y(topBoard + 0.4f), 2.6f * u, 3.6f * u, 4, lw() * 0.8f, fl);
        Toon.vine(c, paint, path, X(l + 1.4f), Y(topBoard + 2f), X(l + 1.2f), Y(topBoard + Math.min(tierGap, 18f)), 1.2f * u, 3.4f * u, 4, lw() * 0.8f, null);
    }

    /** 둥근 나무 판: 밝은 윗면 + 진한 앞면 + 흰 점선 */
    private void drawBoard(Canvas c, float l, float r, float y, float thick) {
        float rr = 1f * u;
        rect.set(X(l), Y(y - 1.3f), X(r), Y(y + thick));
        Toon.roundRect(c, paint, rect, rr, Toon.WOOD_SHADE, lw());
        rect.set(X(l), Y(y - 1.3f), X(r), Y(y + 0.2f));
        Toon.roundRect(c, paint, rect, rr, Toon.WOOD_LIGHT, lw());
        Toon.dashLine(c, paint, X(l + 1.5f), Y(y + thick * 0.55f), X(r - 1.5f), Y(y + thick * 0.55f), 0.26f * u);
        Toon.fill(paint, 0x1A5A4630);
        c.drawRect(X(l + 0.5f), Y(y + thick + 0.2f), X(r - 0.5f), Y(y + thick + 1f), paint);
    }

    /** 화분 아래 그림자 */
    private void drawPotShadows(Canvas c) {
        for (int i = 0; i < getChildCount() && i < slots.size(); i++) {
            RectF s = slots.get(i);
            float k = s.width() / FLOOR_POT;
            rect.set(X(s.centerX() - 6f * k), Y(s.bottom - 1.4f * k), X(s.centerX() + 6f * k), Y(s.bottom + 0.8f * k));
            Toon.shadow(c, paint, rect);
        }
    }

    // ───────────── 꾸미기 오브젝트: 자리마다 새 구도 안의 위치·크기 ─────────────
    private void drawDecor(Canvas c, Decor d) {
        float k, x, y, sy = 1f;
        switch (d.slot) {
            case Decor.SLOT_HANG:
                if (d.w >= 150) {                   // 전구 줄: 안쪽 벽 위를 가로지른다
                    k = (WALL_R - WALL_L) / d.w;
                    x = WALL_L;
                    y = backTop + 0.5f;
                } else {                            // 풍선·별 조명: 난간 위 하늘
                    k = 0.42f;
                    x = 90f - d.w * k / 2f;
                    y = backTop + 1f;
                }
                break;
            case Decor.SLOT_WALL:                   // 창문·새집: 타공판 왼쪽 벽
                k = 0.42f;
                x = 28f - d.w * k / 2f;
                y = hasPeg ? pegTop + 1f : backTop + 3f;
                break;
            case Decor.SLOT_RUG:                    // 러그: 바닥 가운데, 납작하게
                k = 64f / d.w;
                sy = 9f / (d.h * k);                 // 위에서 본 타원 러그를 바닥 투시에 맞게 납작하게
                x = 18f;
                y = floorBack + 9f;
                break;
            case Decor.SLOT_LEFT:                   // 의자·소파: 왼쪽 바닥
                k = 0.42f;
                x = 1f;
                y = floorBack + 15f - d.h * k;
                break;
            case Decor.SLOT_RIGHT:                  // 물뿌리개·어항: 난간 쪽 바닥
                k = 0.4f;
                x = 97f - d.w * k;
                y = floorBack + 17f - d.h * k;
                break;
            default:                                // 반려동물: 맨 앞 가운데
                k = 0.5f;
                x = 50f - d.w * k / 2f;
                y = visBottom - 1f - d.h * k;
                break;
        }
        int save = c.save();
        c.translate(X(x), Y(y));
        c.scale(u * k, u * k * sy);
        d.draw(c, paint, path, rect);
        c.restoreToCount(save);
        paint.setShader(null);
    }

    /** 오늘 물을 못 받은 화분 위에 말풍선 (안에 물방울 하나) */
    private void drawThirstyBubbles(Canvas c) {
        for (int i = 0; i < getChildCount() && i < shown.size(); i++) {
            View v = getChildAt(i);
            Habit h = shown.get(i);
            if (v.getVisibility() != VISIBLE || h.checkedToday || h.isBloomed()) continue;
            float s = v.getWidth() / 30f;           // 화분 크기에 맞춘 단위
            float cx = v.getRight() - 4.2f * s, cy = v.getTop() + 4f * s;
            float r = 3.6f * s;
            path.reset();
            path.addCircle(cx, cy, r, Path.Direction.CW);
            tail.reset();
            tail.moveTo(cx - 2.2f * s, cy + r * 0.6f);
            tail.lineTo(cx - 3.6f * s, cy + r + 1.6f * s);
            tail.lineTo(cx + 0.2f * s, cy + r * 0.85f);
            tail.close();
            path.op(tail, Path.Op.UNION);
            Toon.shape(c, paint, path, 0xFFFFFFFF, Math.max(1.4f, 0.6f * s));
            path.reset();
            path.moveTo(cx, cy - 2.4f * s);
            path.cubicTo(cx + 0.9f * s, cy - 1f * s, cx + 1.8f * s, cy - 0.1f * s, cx + 1.8f * s, cy + 0.9f * s);
            path.cubicTo(cx + 1.8f * s, cy + 2f * s, cx + 1f * s, cy + 2.6f * s, cx, cy + 2.6f * s);
            path.cubicTo(cx - 1f * s, cy + 2.6f * s, cx - 1.8f * s, cy + 2f * s, cx - 1.8f * s, cy + 0.9f * s);
            path.cubicTo(cx - 1.8f * s, cy - 0.1f * s, cx - 0.9f * s, cy - 1f * s, cx, cy - 2.4f * s);
            path.close();
            Toon.shape(c, paint, path, 0xFFB9DCF0, Math.max(1.1f, 0.42f * s));
            Toon.fill(paint, 0xE6FFFFFF);
            c.drawCircle(cx - 0.7f * s, cy + 0.9f * s, 0.45f * s, paint);
        }
        Toon.fill(paint, 0);
    }
}
