package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Draws one floating HUD key in the same charcoal/lilac language as Anland. */
public final class HudControlView extends View {
    private HudButton model;
    private boolean selected;
    private boolean pressed;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public HudControlView(Context context, HudButton model) {
        super(context);
        this.model = model;
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        borderPaint.setStyle(Paint.Style.STROKE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.NORMAL));
        selectPaint.setStyle(Paint.Style.STROKE);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public HudButton getModel() {
        return model;
    }

    public void setModel(HudButton model) {
        this.model = model;
        invalidate();
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        invalidate();
    }

    public void setPressedState(boolean pressed) {
        this.pressed = pressed;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (model == null) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float inset = 2f * density;
        float radius = model.cornerRadiusDp * density;
        rect.set(inset, inset, getWidth() - inset, getHeight() - inset);
        if (rect.width() <= 0 || rect.height() <= 0) {
            return;
        }

        shadowPaint.setColor(0x66000000);
        RectF shadow = new RectF(rect);
        shadow.offset(0, 2.5f * density);
        canvas.drawRoundRect(shadow, radius, radius, shadowPaint);

        int base = model.bgColor;
        if (Color.alpha(base) == 0) {
            base = 0xB31B1B24;
        }
        int fill = pressed ? Ui.mixColor(model.activeColor, Color.BLACK, 0.14f) : base;
        fillPaint.setColor(fill);
        canvas.drawRoundRect(rect, radius, radius, fillPaint);

        borderPaint.setColor(pressed ? 0xCCFFFFFF : 0x44FFFFFF);
        borderPaint.setStrokeWidth(Math.max(1f, 1.2f * density));
        canvas.drawRoundRect(rect, radius, radius, borderPaint);

        // A subtle inner highlight keeps the controls readable on dark videos.
        borderPaint.setColor(0x14FFFFFF);
        borderPaint.setStrokeWidth(1f);
        RectF inner = new RectF(rect);
        inner.inset(1.5f * density, 1.5f * density);
        canvas.drawRoundRect(inner, Math.max(0, radius - density), Math.max(0, radius - density),
                borderPaint);

        if (selected) {
            selectPaint.setColor(Ui.ACCENT);
            selectPaint.setStrokeWidth(2.2f * density);
            canvas.drawRoundRect(rect, radius, radius, selectPaint);
            float handle = 3f * density;
            borderPaint.setColor(Ui.ACCENT);
            borderPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(rect.left, rect.top, handle, borderPaint);
            canvas.drawCircle(rect.right, rect.top, handle, borderPaint);
            canvas.drawCircle(rect.left, rect.bottom, handle, borderPaint);
            canvas.drawCircle(rect.right, rect.bottom, handle, borderPaint);
            borderPaint.setStyle(Paint.Style.STROKE);
        }

        String label = model.label == null || model.label.trim().isEmpty()
                ? model.actionDescription() : model.label;
        if (label.length() > 18) {
            label = label.substring(0, 17) + "…";
        }
        float maxWidth = rect.width() - 10f * density;
        float textSize = 13f * getResources().getDisplayMetrics().scaledDensity;
        textPaint.setTextSize(textSize);
        while (textSize > 8.5f * getResources().getDisplayMetrics().scaledDensity
                && textPaint.measureText(label) > maxWidth) {
            textSize -= 0.7f * getResources().getDisplayMetrics().scaledDensity;
            textPaint.setTextSize(textSize);
        }
        textPaint.setColor(pressed ? 0xFF14141A : model.textColor);
        textPaint.setFakeBoldText(true);
        float baseline = rect.centerY() - (textPaint.ascent() + textPaint.descent()) / 2f;
        canvas.drawText(label, rect.centerX(), baseline, textPaint);
    }
}
