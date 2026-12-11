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
 * - 벽과 나무 바닥을 Canvas 로 그리고, 놓아 둔 꾸미기 오브젝트(Decor)를 자리별로 그린다.
 * - 자라는 중인 화분을 자식 뷰(PlantView)로 붙인다. 바닥에 3개, 뷰가 세로로 길면 벽 선반에 3개씩 더.
 * - 오늘 아직 물을 못 받은 화분 위에는 물방울 말풍선을 그려 "돌봐 주세요"를 알린다.
 * - 화분을 누르면 OnPotClickListener 로 알려준다 (내 베란다: 상세 화면 / 친구 베란다: 물 주기 도와주기).
 *
 * 장면은 가로 200 가상 좌표로 계산한다. 세로는 뷰 비율에 따라 100 이상으로 늘어나고,
 * 늘어난 만큼 벽이 높아져 선반이 생긴다. 바닥 쪽 오브젝트는 바닥을 기준으로 함께 내려간다.
 */
public class VerandaView extends ViewGroup {
    private static final float PLANT_SIZE = 30f;
    private static final float ROW_LEFT = 56f, ROW_RIGHT = 146f;
    private static final float FLOOR_H = 32f;          // 바닥 높이
    private static final float SHELF_GAP = 42f;        // 선반 사이 간격
    private static final float WALL_TOP_RESERVED = 46f; // 위쪽은 창문·조명 자리
    private static final int PER_ROW = 3;

    public interface OnPotClickListener {
        void onPotClick(Habit habit);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final List<Decor> placed = new ArrayList<>();
    private final List<Habit> shown = new ArrayList<>();
    private Decor preview;                               // 꾸미기 화면에서 눌러 보는 중인 오브젝트
    private OnPotClickListener potClickListener;
    private int hiddenCount;                             // 자리가 모자라 못 보여준 화분 수

    private float u, ox, oy, sceneH;                     // 단위 길이, 원점, 장면 세로 길이(가상)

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
        setClipToOutline(true);   // 배경(둥근 모서리) 모양대로 장면을 잘라서 그린다
    }

    public void setOnPotClickListener(OnPotClickListener l) {
        potClickListener = l;
    }

    /** 화분 목록을 장면에 세운다. 자리(바닥 + 선반)보다 많으면 앞에서부터 보여준다 */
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

    /** 저장된 배치를 다시 읽는다 (내 베란다) */
    public void reloadDecor() {
        List<Decor> list = new ArrayList<>();
        for (String slot : Decor.SLOTS) {
            Decor d = Decor.placed(getContext(), slot);
            if (d != null) list.add(d);
        }
        setDecor(list);
    }

    /** 오브젝트 목록을 직접 지정 (친구 베란다) */
    public void setDecor(List<Decor> list) {
        placed.clear();
        placed.addAll(list);
        invalidate();
    }

    /** 꾸미기 화면: 아직 놓지 않은 오브젝트를 그 자리에 미리 보여준다 (null 이면 끔) */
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
        int h = mode == MeasureSpec.EXACTLY ? hs
                : mode == MeasureSpec.AT_MOST ? Math.min(w / 2, hs) : w / 2;   // wrap_content 이면 2:1
        setMeasuredDimension(w, h);
        computeScale(w, h);
        int spec = MeasureSpec.makeMeasureSpec(Math.round(PLANT_SIZE * u), MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(spec, spec);
    }

    private void computeScale(int w, int h) {
        if (w <= 0 || h <= 0) return;
        if (h * 2 >= w) {          // 세로로 길다: 가로를 꽉 채우고 벽을 높인다
            u = w / 200f;
            sceneH = h / u;
            ox = 0;
            oy = 0;
        } else {                   // 가로로 길다: 세로를 꽉 채우고 가운데 정렬
            u = h / 100f;
            sceneH = 100f;
            ox = (w - 200 * u) / 2f;
            oy = 0;
        }
    }

    private float floorY() {
        return sceneH - FLOOR_H;
    }

    /** 선반 줄 수: 창문 아래로 화분이 들어갈 만큼만 */
    private int shelfCount() {
        int k = (int) ((floorY() - WALL_TOP_RESERVED - PLANT_SIZE) / SHELF_GAP);
        return Math.max(0, Math.min(3, k));
    }

    /** row 0 = 바닥, 1.. = 선반. 그 줄의 화분 바닥선 y */
    private float rowBottom(int row) {
        return row == 0 ? sceneH - 3 : floorY() - SHELF_GAP * row + 2;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        computeScale(r - l, b - t);
        int rows = 1 + shelfCount();
        int capacity = rows * PER_ROW;
        int n = getChildCount();
        hiddenCount = Math.max(0, n - capacity);
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (i >= capacity) {
                child.layout(0, 0, 0, 0);
                child.setVisibility(GONE);
                continue;
            }
            child.setVisibility(VISIBLE);
            int row = i / PER_ROW, col = i % PER_ROW;
            int inRow = Math.min(PER_ROW, n - row * PER_ROW);
            float start = (ROW_LEFT + ROW_RIGHT) / 2f - inRow * PLANT_SIZE / 2f;
            int left = Math.round(X(start + col * PLANT_SIZE));
            int top = Math.round(Y(rowBottom(row) - PLANT_SIZE));
            child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
        }
    }

    // ───────────── 그리기: 배경 → (뒤) 오브젝트 → 화분(자식) → 반려동물·물방울 ─────────────
    @Override
    protected void dispatchDraw(Canvas canvas) {
        drawRoom(canvas);
        for (Decor d : visibleDecor()) if (!Decor.SLOT_PET.equals(d.slot)) drawDecor(canvas, d);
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
    private float Y(float y) { return oy + y * u; }

    private void drawRoom(Canvas c) {
        float floor = floorY();
        paint.setStyle(Paint.Style.FILL);
        // 벽
        paint.setColor(0xFFEEF3E4);
        c.drawRect(0, 0, getWidth(), Y(floor), paint);
        paint.setColor(0xFFE6EDD9);
        for (int i = 0; i < 12; i++) c.drawCircle(X(8 + i * 17), Y(floor - 12), 1.2f * u, paint);
        // 선반
        for (int k = 1; k <= shelfCount(); k++) {
            float y = rowBottom(k);
            paint.setColor(0xFFCFAE7E);
            rect.set(X(ROW_LEFT - 8), Y(y), X(ROW_RIGHT + 8), Y(y + 3));
            c.drawRoundRect(rect, 1.5f * u, 1.5f * u, paint);
            paint.setColor(0xFFB8956A);
            c.drawRect(X(ROW_LEFT), Y(y + 3), X(ROW_LEFT + 2.5f), Y(y + 8), paint);
            c.drawRect(X(ROW_RIGHT - 2.5f), Y(y + 3), X(ROW_RIGHT), Y(y + 8), paint);
        }
        // 바닥 (나무)
        paint.setColor(0xFFE3C9A0);
        c.drawRect(0, Y(floor), getWidth(), getHeight(), paint);
        paint.setColor(0xFFD6B98B);
        for (int i = 1; i < 4; i++) {
            float y = Y(floor + i * 8);
            c.drawRect(0, y, getWidth(), y + 0.6f * u, paint);
        }
        paint.setColor(0xFFD9CDB3);
        c.drawRect(0, Y(floor - 2), getWidth(), Y(floor), paint);
    }

    /** 바닥에 놓는 오브젝트는 바닥을 따라 내려간다 */
    private float decorY(Decor d) {
        boolean onFloor = Decor.SLOT_RUG.equals(d.slot) || Decor.SLOT_LEFT.equals(d.slot)
                || Decor.SLOT_RIGHT.equals(d.slot) || Decor.SLOT_PET.equals(d.slot);
        return onFloor ? d.y + (sceneH - 100f) : d.y;
    }

    private void drawDecor(Canvas c, Decor d) {
        int save = c.save();
        c.translate(X(d.x), Y(decorY(d)));
        c.scale(u, u);
        d.draw(c, paint, path, rect);
        c.restoreToCount(save);
    }

    /** 오늘 물을 못 받은 화분 위에 물방울 말풍선 */
    private void drawThirstyBubbles(Canvas c) {
        for (int i = 0; i < getChildCount() && i < shown.size(); i++) {
            View v = getChildAt(i);
            Habit h = shown.get(i);
            if (v.getVisibility() != VISIBLE || h.checkedToday || h.isBloomed()) continue;
            float cx = v.getRight() - 4 * u, cy = v.getTop() + 4 * u, r = 4.2f * u;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(cx, cy, r, paint);
            path.reset();
            path.moveTo(cx - 1.6f * u, cy + r - 0.8f * u);
            path.lineTo(cx - 3.2f * u, cy + r + 1.8f * u);
            path.lineTo(cx + 0.4f * u, cy + r - 0.4f * u);
            path.close();
            c.drawPath(path, paint);
            // 물방울
            paint.setColor(0xFF6FB3E0);
            path.reset();
            path.moveTo(cx, cy - 2.6f * u);
            path.cubicTo(cx + 2.6f * u, cy + 0.2f * u, cx + 2f * u, cy + 2.4f * u, cx, cy + 2.4f * u);
            path.cubicTo(cx - 2f * u, cy + 2.4f * u, cx - 2.6f * u, cy + 0.2f * u, cx, cy - 2.6f * u);
            c.drawPath(path, paint);
        }
    }
}
