package kr.co.company.habitpot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 게임풍 세로 물 게이지 (4장 커스텀 뷰).
 * 흰 스티커 테두리 + 갈색 외곽선 캡슐 안에 물이 progress(0~1)만큼 차오르고, 위에 물방울이 붙는다.
 * 홈에서는 "오늘 물 준 화분 / 키우는 화분" 비율을 보여준다.
 */
public class GaugeView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private float progress;

    public GaugeView(Context context) {
        super(context);
    }

    public GaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setProgress(float p) {
        progress = Math.max(0f, Math.min(1f, p));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        float drop = w * 0.9f;                         // 위쪽 물방울 자리
        float top = drop, r = w / 2f;
        paint.setStyle(Paint.Style.FILL);
        // 스티커 테두리
        paint.setColor(0xFFFFFFFF);
        rect.set(0, top, w, h);
        c.drawRoundRect(rect, r, r, paint);
        // 캡슐
        float in = 3 * d;
        rect.set(in, top + in, w - in, h - in);
        paint.setColor(0xFFFFF7E8);
        c.drawRoundRect(rect, r - in, r - in, paint);
        // 물
        float pad = in + 3 * d;
        float bottom = h - pad, full = bottom - (top + pad);
        if (progress > 0f) {
            rect.set(pad, bottom - full * progress, w - pad, bottom);
            paint.setColor(0xFF7EC3EA);
            float rr = (w - 2 * pad) / 2f;
            c.drawRoundRect(rect, rr, rr, paint);
            paint.setColor(0x55FFFFFF);
            rect.set(pad + 2 * d, bottom - full * progress + 3 * d, pad + 4.5f * d, bottom - 3 * d);
            if (rect.height() > 0) c.drawRoundRect(rect, 2 * d, 2 * d, paint);
            // 보글보글 기포
            float wt = bottom - full * progress;
            paint.setColor(0xB3FFFFFF);
            if (bottom - wt > 18 * d) c.drawCircle(w * 0.6f, bottom - (bottom - wt) * 0.35f, 2.2f * d, paint);
            if (bottom - wt > 30 * d) c.drawCircle(w * 0.42f, bottom - (bottom - wt) * 0.7f, 1.5f * d, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * d);
        paint.setColor(0xFF7B5640);
        rect.set(in, top + in, w - in, h - in);
        c.drawRoundRect(rect, r - in, r - in, paint);

        // 물방울 아이콘
        float cx = w / 2f, cy = drop * 0.58f, s = drop * 0.34f;
        path.reset();
        path.moveTo(cx, cy - s * 1.25f);
        path.cubicTo(cx + s * 1.1f, cy, cx + s, cy + s, cx, cy + s);
        path.cubicTo(cx - s, cy + s, cx - s * 1.1f, cy, cx, cy - s * 1.25f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF7EC3EA);
        c.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f * d);
        paint.setColor(0xFF7B5640);
        c.drawPath(path, paint);
    }
}
