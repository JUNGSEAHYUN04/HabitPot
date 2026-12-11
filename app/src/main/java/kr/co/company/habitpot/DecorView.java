package kr.co.company.habitpot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 오브젝트 하나를 동그란 칸 안에 그려 주는 작은 커스텀 뷰 (꾸미기 그리드, 레벨 업 대화상자).
 * 잠긴 오브젝트는 흑백 + 흐리게 그린다.
 */
public class DecorView extends View {
    private Decor decor;
    private boolean locked;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Paint layerPaint = new Paint();

    public DecorView(Context context) {
        super(context);
    }

    public DecorView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setDecor(Decor decor) {
        setDecor(decor, false);
    }

    public void setDecor(Decor decor, boolean locked) {
        this.decor = decor;
        this.locked = locked;
        if (locked) {
            ColorMatrix m = new ColorMatrix();
            m.setSaturation(0f);
            layerPaint.setColorFilter(new ColorMatrixColorFilter(m));
            layerPaint.setAlpha(110);
        } else {
            layerPaint.setColorFilter(null);
            layerPaint.setAlpha(255);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (decor == null) return;
        float pad = Math.min(getWidth(), getHeight()) * 0.18f;
        float aw = getWidth() - 2 * pad, ah = getHeight() - 2 * pad;
        // 아주 납작한 오브젝트(러그, 전구 줄)는 가운데 부분만 크게 보이도록 최소 높이를 둔다
        float boxW = decor.w, boxH = Math.max(decor.h, decor.w * 0.35f);
        if (decor.w > 100) boxW = 100;
        float s = Math.min(aw / boxW, ah / boxH);
        float dx = (getWidth() - decor.w * s) / 2f, dy = (getHeight() - decor.h * s) / 2f;

        int save = canvas.saveLayer(0, 0, getWidth(), getHeight(), layerPaint);
        canvas.clipRect(pad * 0.5f, pad * 0.5f, getWidth() - pad * 0.5f, getHeight() - pad * 0.5f);
        canvas.translate(dx, dy);
        canvas.scale(s, s);
        decor.draw(canvas, paint, path, rect);
        canvas.restoreToCount(save);
    }

    public boolean isLocked() {
        return locked;
    }
}
