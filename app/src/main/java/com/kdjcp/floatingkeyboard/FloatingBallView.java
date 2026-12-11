package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Draggable settings orb. */
public final class FloatingBallView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private boolean dragging;

    public FloatingBallView(Context context) {
        super(context);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        gearPaint.setColor(0xFFF5F2FF);
        gearPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setDragging(boolean dragging) {
        this.dragging = dragging;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) / 2f - 3f * density;

        paint.setColor(0x88000000);
        oval.set(cx - radius + 1.5f * density, cy - radius + 3f * density,
                cx + radius + 1.5f * density, cy + radius + 3f * density);
        canvas.drawOval(oval, paint);

        paint.setColor(dragging ? 0xFF2B2838 : 0xFF17171F);
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius);
        canvas.drawOval(oval, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f * density);
        paint.setColor(dragging ? 0xFFFFFFFF : Ui.ACCENT);
        canvas.drawOval(oval, paint);
        paint.setStyle(Paint.Style.FILL);

        // Outer gear teeth.
        gearPaint.setStyle(Paint.Style.FILL);
        gearPaint.setColor(dragging ? 0xFFFFFFFF : Ui.ACCENT);
        int teeth = 8;
        float toothLength = 5.2f * density;
        float toothWidth = 3.4f * density;
        float inner = 10.5f * density;
        for (int i = 0; i < teeth; i++) {
            canvas.save();
            canvas.rotate(i * 360f / teeth, cx, cy);
            canvas.drawRoundRect(cx - toothWidth / 2f, cy - radius + 7.5f * density,
                    cx + toothWidth / 2f, cy - radius + 7.5f * density + toothLength,
                    toothWidth / 2f, toothWidth / 2f, gearPaint);
            canvas.restore();
        }

        gearPaint.setColor(dragging ? 0xFF17171F : 0xFFF5F2FF);
        canvas.drawCircle(cx, cy, inner, gearPaint);
        gearPaint.setColor(dragging ? 0xFFFFFFFF : 0xFF17171F);
        canvas.drawCircle(cx, cy, 4.2f * density, gearPaint);

        if (!dragging) {
            paint.setColor(0x33FFFFFF);
            canvas.drawCircle(cx - 7f * density, cy - 9f * density, 1.3f * density, paint);
        }
    }
}
