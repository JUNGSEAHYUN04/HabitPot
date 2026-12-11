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
 * "나의 베란다" 장면을 그리는 커스텀 뷰그룹.
 * - 벽과 나무 바닥을 Canvas 로 그리고, 그 위에 놓아 둔 꾸미기 오브젝트(Decor)를 자리별로 그린다.
 * - 자라는 중인 화분 최대 3개를 자식 뷰(PlantView)로 붙여 바닥 가운데에 세운다. (3장 뷰그룹, 4장 커스텀 뷰)
 * - 장면은 가로 200 × 세로 100 가상 좌표로 계산해서 실제 크기에 맞춰 늘린다.
 */
public class VerandaView extends ViewGroup {
    private static final int MAX_PLANTS = 3;
    private static final float PLANT_SIZE = 30f;              // 가상 좌표
    private static final float PLANT_LEFT = 56f, PLANT_RIGHT = 146f, FLOOR_Y = 68f, PLANT_BOTTOM = 97f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final List<Decor> placed = new ArrayList<>();
    private Decor preview;                                     // 꾸미기 화면에서 눌러 보는 중인 오브젝트
    private float u, ox, oy;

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

    /** 화분 목록 → 앞에서부터 최대 3개를 PlantView 자식으로 */
    public void setPlants(List<Habit> habits) {
        removeAllViews();
        int n = Math.min(MAX_PLANTS, habits.size());
        for (int i = 0; i < n; i++) {
            Habit h = habits.get(i);
            PlantView pv = new PlantView(getContext());
            pv.setTouchWiggle(false);
            pv.setPlant(h.growth(), h.health(), h.plantType);
            addView(pv);
        }
        if (n == 0) {                                          // 빈 베란다: 씨앗 화분 하나
            PlantView pv = new PlantView(getContext());
            pv.setTouchWiggle(false);
            pv.setPlant(0f, PlantView.HEALTH_OK, 0);
            addView(pv);
        }
        requestLayout();
    }

    /** 저장된 배치를 다시 읽는다 */
    public void reloadDecor() {
        placed.clear();
        for (String slot : Decor.SLOTS) {
            Decor d = Decor.placed(getContext(), slot);
            if (d != null) placed.add(d);
        }
        invalidate();
    }

    /** 꾸미기 화면: 아직 놓지 않은 오브젝트를 그 자리에 미리 보여준다 (null 이면 끔) */
    public void setPreview(Decor d) {
        preview = d;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int mode = MeasureSpec.getMode(heightMeasureSpec), hs = MeasureSpec.getSize(heightMeasureSpec);
        int h = mode == MeasureSpec.EXACTLY ? hs
                : mode == MeasureSpec.AT_MOST ? Math.min(w / 2, hs) : w / 2;   // wrap_content 이면 2:1
        setMeasuredDimension(w, h);
        computeScale(w, h);
        int size = Math.round(PLANT_SIZE * u);
        int spec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(spec, spec);
    }

    private void computeScale(int w, int h) {
        u = Math.min(w / 200f, h / 100f);
        ox = (w - 200 * u) / 2f;
        oy = (h - 100 * u) / 2f;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        computeScale(r - l, b - t);
        int n = getChildCount();
        float total = n * PLANT_SIZE;
        float start = (PLANT_LEFT + PLANT_RIGHT) / 2f - total / 2f;
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            int left = Math.round(ox + (start + i * PLANT_SIZE) * u);
            int top = Math.round(oy + (PLANT_BOTTOM - PLANT_SIZE) * u);
            child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
        }
    }

    // ───────────── 그리기: 배경 → (뒤) 오브젝트 → 화분(자식) → 반려동물 ─────────────
    @Override
    protected void dispatchDraw(Canvas canvas) {
        drawRoom(canvas);
        for (Decor d : visible()) if (!Decor.SLOT_PET.equals(d.slot)) drawDecor(canvas, d);
        super.dispatchDraw(canvas);
        for (Decor d : visible()) if (Decor.SLOT_PET.equals(d.slot)) drawDecor(canvas, d);
    }

    /** 놓은 것 + 미리보기(같은 자리는 미리보기가 대신한다) */
    private List<Decor> visible() {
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
        paint.setStyle(Paint.Style.FILL);
        // 벽
        paint.setColor(0xFFEEF3E4);
        c.drawRect(0, 0, getWidth(), Y(FLOOR_Y), paint);
        // 벽 위쪽의 은은한 무늬
        paint.setColor(0xFFE6EDD9);
        for (int i = 0; i < 12; i++) c.drawCircle(X(8 + i * 17), Y(56), 1.2f * u, paint);
        // 바닥 (나무)
        paint.setColor(0xFFE3C9A0);
        c.drawRect(0, Y(FLOOR_Y), getWidth(), getHeight(), paint);
        paint.setColor(0xFFD6B98B);
        for (int i = 1; i < 4; i++) {
            float y = Y(FLOOR_Y + i * 8);
            c.drawRect(0, y, getWidth(), y + 0.6f * u, paint);
        }
        // 걸레받이
        paint.setColor(0xFFD9CDB3);
        c.drawRect(0, Y(FLOOR_Y - 2), getWidth(), Y(FLOOR_Y), paint);
    }

    private void drawDecor(Canvas c, Decor d) {
        int save = c.save();
        c.translate(X(d.x), Y(d.y));
        c.scale(u, u);
        d.draw(c, paint, path, rect);
        c.restoreToCount(save);
    }
}
