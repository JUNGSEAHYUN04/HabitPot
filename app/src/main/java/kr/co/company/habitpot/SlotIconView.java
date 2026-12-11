package kr.co.company.habitpot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 홈 아래 슬롯 바의 그림. 아이콘 파일 대신 베란다 장면의 오브제와 똑같은 그림체
 * (파스텔 면 + 갈색 손그림 테두리, Toon)로 직접 그린다.
 * 어떤 그림인지는 레이아웃의 android:tag 로 정한다: can / pot / window / shelf
 */
public class SlotIconView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private PlantView pot;

    public SlotIconView(Context context) {
        super(context);
    }

    public SlotIconView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    private String kind() {
        Object t = getTag();
        return t == null ? "" : t.toString();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        String k = kind();
        if ("pot".equals(k)) {          // 장면의 화분 그림 그대로: 분홍 화분 + 새싹
            if (pot == null) {
                pot = new PlantView(getContext());
                pot.setPlant(0.22f, PlantView.HEALTH_OK, 1);
            }
            int size = (int) Math.min(w, h);
            pot.measure(MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
            pot.layout(0, 0, size, size);
            int save = c.save();
            c.translate((w - size) / 2f, (h - size) / 2f - size * 0.07f);
            c.scale(1.6f, 1.6f, size / 2f, size * 0.99f);
            pot.draw(c);
            c.restoreToCount(save);
            return;
        }
        if ("window".equals(k)) {       // 꾸미기: 장면의 아치 창문 소품 그대로
            Decor d = Decor.byId("window");
            if (d == null) return;
            float s = Math.min(w / d.w, h / d.h) * 0.92f;
            int save = c.save();
            c.translate((w - d.w * s) / 2f, (h - d.h * s) / 2f);
            c.scale(s, s);
            d.draw(c, paint, path, rect);
            c.restoreToCount(save);
            return;
        }
        // 나머지는 48 × 48 칸에 Toon 붓으로 그린다
        float s = Math.min(w, h) / 48f;
        int save = c.save();
        c.translate((w - 48 * s) / 2f, (h - 48 * s) / 2f);
        c.scale(s, s);
        if ("can".equals(k)) drawCan(c);
        else if ("shelf".equals(k)) drawShelf(c);
        c.restoreToCount(save);
        Toon.fill(paint, 0);
    }

    private static final float LW = 2.2f;

    /** 물뿌리개: 하늘색 몸통 + 비스듬한 주둥이 + 둥근 손잡이 */
    private void drawCan(Canvas c) {
        Toon.line(paint, LW * 2.4f);
        rect.set(14, 9, 30, 25);
        c.drawArc(rect, 180, 180, false, paint);
        paint.setStrokeWidth(LW * 0.9f);
        paint.setColor(Toon.SKY);
        c.drawArc(rect, 180, 180, false, paint);
        path.reset();
        path.moveTo(31, 27);
        path.lineTo(40.5f, 17.5f);
        path.lineTo(43.5f, 20.5f);
        path.lineTo(33, 33);
        path.close();
        Toon.shape(c, paint, path, Toon.SKY, LW);
        rect.set(39, 13.5f, 46, 20.5f);
        Toon.oval(c, paint, rect, Toon.SKY_SHADE, LW);
        path.reset();
        rect.set(9, 18, 35, 42);
        path.addRoundRect(rect, 6, 6, Path.Direction.CW);
        Toon.shape(c, paint, path, Toon.SKY, LW);
        rect.set(9, 33, 35, 37);
        Toon.roundRect(c, paint, rect, 2, Toon.PINK, LW * 0.8f);
    }

    /** 내 화분: 장면과 같은 나무 2단 선반 위에 작은 화분 둘 */
    private void drawShelf(Canvas c) {
        rect.set(7, 6, 11, 44);
        Toon.roundRect(c, paint, rect, 1.5f, Toon.WOOD_SHADE, LW);
        rect.set(37, 6, 41, 44);
        Toon.roundRect(c, paint, rect, 1.5f, Toon.WOOD_SHADE, LW);
        miniPot(c, 18, 22, Toon.PINK, Toon.SAGE);
        miniPot(c, 30, 39, Toon.BUTTER, Toon.LEAF);
        rect.set(4, 21, 44, 25.5f);
        Toon.roundRect(c, paint, rect, 1.8f, Toon.WOOD_LIGHT, LW);
        rect.set(4, 38, 44, 42.5f);
        Toon.roundRect(c, paint, rect, 1.8f, Toon.WOOD_LIGHT, LW);
    }

    private void miniPot(Canvas c, float cx, float base, int potColor, int leaf) {
        path.reset();
        path.moveTo(cx, base - 7);
        path.cubicTo(cx - 6, base - 9, cx - 6.5f, base - 15, cx - 1, base - 15.5f);
        path.cubicTo(cx + 5, base - 16, cx + 6, base - 9, cx, base - 7);
        path.close();
        Toon.shape(c, paint, path, leaf, LW);
        path.reset();
        path.moveTo(cx - 6, base - 8);
        path.lineTo(cx + 6, base - 8);
        path.lineTo(cx + 4.5f, base);
        path.lineTo(cx - 4.5f, base);
        path.close();
        Toon.shape(c, paint, path, potColor, LW);
    }
}
