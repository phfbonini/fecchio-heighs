package com.example.fecchio_heighs;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

public class HudGridView extends View {

    private Paint gridPaint;
    private float gridSpacing;

    public HudGridView(Context context) {
        super(context);
        init();
    }

    public HudGridView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HudGridView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridPaint.setColor(0x1A00D9FF); // jarvis_blue at ~10% alpha
        gridPaint.setStrokeWidth(1f);
        gridPaint.setStyle(Paint.Style.STROKE);

        gridSpacing = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 40f, getResources().getDisplayMetrics());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();

        for (float x = 0; x < w; x += gridSpacing) {
            canvas.drawLine(x, 0, x, h, gridPaint);
        }
        for (float y = 0; y < h; y += gridSpacing) {
            canvas.drawLine(0, y, w, y, gridPaint);
        }
    }
}
