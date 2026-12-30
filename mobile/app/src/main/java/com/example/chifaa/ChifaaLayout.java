package com.example.chifaa;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

public final class ChifaaLayout extends LinearLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ChifaaLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBackgroundColor(0xfffff6f8);
        setWillNotDraw(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth() - getPaddingLeft() - getPaddingRight();
        View tabs = findViewById(R.id.tabs);
        int bottom = tabs.getVisibility() == VISIBLE ? tabs.getTop() : getHeight() - getPaddingBottom();
        float height = bottom - getPaddingTop();
        if (width <= 0 || height <= 0) return;

        // Keep the circles anchored to the viewport as the page scrolls.
        canvas.save();
        canvas.translate(getPaddingLeft(), getPaddingTop());
        canvas.clipRect(0, 0, width, height);
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) {
            canvas.translate(width, 0);
            canvas.scale(-1, 1);
        }
        paint.setColor(0xffffe5ed);
        canvas.drawCircle(width * 1.045f, height * .432f, width * .30f, paint);
        paint.setColor(0xffffebf0);
        canvas.drawCircle(-width * .018f, height * .740f, width * .26f, paint);
        paint.setColor(0xffffcedd);
        canvas.drawCircle(width * .11f, height * .366f, width * .025f, paint);
        canvas.drawCircle(width * .915f, height * .716f, width * .04f, paint);
        paint.setColor(0xffffd7e4);
        canvas.drawCircle(width * .70f, height * .30f, width * .016f, paint);
        canvas.restore();
    }
}
