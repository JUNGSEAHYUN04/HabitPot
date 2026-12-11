package kr.co.company.habitpot;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * 화면 디자인 보조 (동작 로직과는 무관).
 * - 내용을 상태바·내비게이션 바 뒤까지 그리고(edge-to-edge), 겹치면 안 되는 뷰에만 그 높이만큼 여백을 준다.
 *   Android 15(targetSdk 35)부터는 edge-to-edge 가 강제되므로 모든 버전에서 같은 방식으로 맞춘다.
 * - 화면마다 둔 Toolbar 를 액션바로 등록한다.
 */
final class SystemBars {
    private SystemBars() { }

    /** edge-to-edge 켜기. lightStatusIcons=true 면 상태바 아이콘을 흰색으로 (초록 헤더 위) */
    static void edgeToEdge(Activity activity, boolean lightStatusIcons) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView())
                .setAppearanceLightStatusBars(!lightStatusIcons);
    }

    /** 하위 화면 공통: edge-to-edge + 툴바(뒤로 가기) + 상태바/내비게이션 바 여백 */
    static void setupSubScreen(AppCompatActivity activity, View bottomContent) {
        edgeToEdge(activity, false);
        Toolbar toolbar = activity.findViewById(R.id.toolbar);
        activity.setSupportActionBar(toolbar);
        if (activity.getSupportActionBar() != null) {
            activity.getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        padTop(toolbar);
        padBottom(bottomContent, true);
    }

    /** 상태바(+노치) 높이만큼 위쪽 여백 추가 */
    static void padTop(View v) {
        final int l = v.getPaddingLeft(), t = v.getPaddingTop(), r = v.getPaddingRight(), b = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(l + bars.left, t + bars.top, r + bars.right, b);
            return insets;
        });
        requestInsets(v);
    }

    /** 내비게이션 바 높이만큼 아래쪽 여백 추가. withIme=true 면 키보드가 올라왔을 때 키보드 높이만큼 */
    static void padBottom(View v, final boolean withIme) {
        final int l = v.getPaddingLeft(), t = v.getPaddingTop(), r = v.getPaddingRight(), b = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            int types = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
            if (withIme) types |= WindowInsetsCompat.Type.ime();
            Insets bars = insets.getInsets(types);
            view.setPadding(l + bars.left, t, r + bars.right, b + bars.bottom);
            return insets;
        });
        requestInsets(v);
    }

    private static void requestInsets(View v) {
        if (v.isAttachedToWindow()) {
            ViewCompat.requestApplyInsets(v);
        } else {
            v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {
                    view.removeOnAttachStateChangeListener(this);
                    ViewCompat.requestApplyInsets(view);
                }
                @Override public void onViewDetachedFromWindow(View view) { }
            });
        }
    }

    /** TextView 왼쪽에 선 아이콘을 원하는 크기·색으로 붙인다 (0 이면 아이콘 제거) */
    static void iconStart(TextView tv, int iconRes, int sizeDp, int color) {
        if (iconRes == 0) {
            tv.setCompoundDrawablesRelative(null, null, null, null);
            return;
        }
        Drawable d = tv.getContext().getDrawable(iconRes).mutate();
        int px = Math.round(sizeDp * tv.getResources().getDisplayMetrics().density);
        d.setBounds(0, 0, px, px);
        d.setTintList(ColorStateList.valueOf(color));
        tv.setCompoundDrawablesRelative(d, null, null, null);
    }

    /** TextView 아래쪽에 아이콘 (최근 7일 스트립용) */
    static void iconBottom(TextView tv, int iconRes, int sizeDp, int color) {
        Drawable d = tv.getContext().getDrawable(iconRes).mutate();
        int px = Math.round(sizeDp * tv.getResources().getDisplayMetrics().density);
        d.setBounds(0, 0, px, px);
        d.setTintList(ColorStateList.valueOf(color));
        tv.setCompoundDrawablesRelative(null, null, null, d);
    }
}
