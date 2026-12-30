package com.example.chifaa;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

public final class JourneyPath extends LinearLayout {
    private int offset;
    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private final PathEffect dots = new DashPathEffect(new float[]{3*density,8*density},0);

    public JourneyPath(Context context, AttributeSet attrs) {
        super(context,attrs);
        setWillNotDraw(false);
    }

    @Override protected void onMeasure(int width, int height) {
        int maxIndent = MeasureSpec.getSize(width) - getResources().getDimensionPixelSize(R.dimen.step_min_width);
        offset = Math.max(0, Math.min(Math.round(MeasureSpec.getSize(width) * .28f), maxIndent));
        for (int i = 1; i < getChildCount(); i += 2) {
            View step = getChildAt(i);
            View indent = step.findViewById(R.id.indent);
            if (indent.getLayoutParams().width != offset) {
                indent.getLayoutParams().width = offset;
                step.forceLayout();
            }
        }
        super.onMeasure(width,height);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getChildCount() == 0) return;
        float w = getWidth(), h = (float)getHeight()/getChildCount();
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        paint.setStyle(Paint.Style.FILL);
        paint.setPathEffect(null);
        paint.setColor(0xffffd7e3);
        canvas.drawCircle(rtl ? 0 : w,h*1.6f,w*.30f,paint);
        paint.setColor(MainActivity.BLUSH);
        canvas.drawCircle(rtl ? w : 0,getHeight()-h,w*.27f,paint);
        path.reset();
        float previous = 0;
        for (int i = 0; i < getChildCount(); i++) {
            float x = getResources().getDimension(R.dimen.step_icon) / 2 + (i % 2 == 0 ? 0 : offset);
            if (rtl) x = w-x;
            View step = getChildAt(i);
            float center = (step.getTop() + step.getBottom()) / 2f;
            if (i == 0) path.moveTo(x,center);
            else path.cubicTo(previous,step.getTop(),x,step.getTop(),x,center);
            previous = x;
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xffffacc9);
        paint.setStrokeWidth(11*density);
        canvas.drawPath(path,paint);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(2*density);
        paint.setPathEffect(dots);
        canvas.drawPath(path,paint);
    }
}
