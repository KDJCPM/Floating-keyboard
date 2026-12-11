package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small, dependency-free UI toolkit shared by the activities and overlay. */
public final class Ui {
    public static final int BG = 0xFF0B0B10;
    public static final int SURFACE = 0xFF17171F;
    public static final int SURFACE_HIGH = 0xFF22222C;
    public static final int ACCENT = 0xFFC7BFFF;
    public static final int ACCENT_MUTED = 0xFF5A536B;
    public static final int TEXT = 0xFFF5F2FF;
    public static final int TEXT_MUTED = 0xFF9E9AAC;
    public static final int SUCCESS = 0xFFA6E3A1;
    public static final int DANGER = 0xFFF38BA8;

    private Ui() {
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static int dp(View view, float value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    public static int screenWidth(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return metrics.widthPixels;
    }

    public static int screenHeight(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return metrics.heightPixels;
    }

    public static GradientDrawable rounded(Context context, float radiusDp, int fill) {
        return rounded(context, radiusDp, fill, 0, 0);
    }

    public static GradientDrawable rounded(Context context, float radiusDp, int fill,
                                           float strokeDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(dp(context, radiusDp));
        drawable.setColor(fill);
        if (strokeDp > 0) {
            drawable.setStroke(Math.max(1, dp(context, strokeDp)), strokeColor);
        }
        return drawable;
    }

    public static RippleDrawable ripple(Context context, float radiusDp, int fill,
                                        int pressed, float strokeDp, int strokeColor) {
        GradientDrawable content = rounded(context, radiusDp, fill, strokeDp, strokeColor);
        GradientDrawable mask = rounded(context, radiusDp, Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(pressed), content, mask);
    }

    public static TextView text(Context context, CharSequence value, float sizeSp, int color,
                                boolean bold) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(sizeSp);
        text.setTextColor(color);
        text.setGravity(Gravity.CENTER_VERTICAL);
        text.setIncludeFontPadding(false);
        text.setFontFeatureSettings("kern");
        if (bold) {
            text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        } else {
            text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
        return text;
    }

    public static TextView button(Context context, CharSequence label, int fill, int textColor,
                                  float radiusDp) {
        TextView button = text(context, label, 13, textColor, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(context, 18), dp(context, 12), dp(context, 18), dp(context, 12));
        button.setBackground(ripple(context, radiusDp, fill, 0x33FFFFFF, 1, 0x22FFFFFF));
        button.setClickable(true);
        button.setFocusable(true);
        button.setMinHeight(dp(context, 44));
        return button;
    }

    public static TextView toolbarButton(Context context, CharSequence label) {
        TextView button = text(context, label, 12, TEXT, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(context, 14), dp(context, 9), dp(context, 14), dp(context, 9));
        button.setBackground(ripple(context, 10, SURFACE_HIGH, 0x44C7BFFF, 1, 0x26FFFFFF));
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    public static LinearLayout.LayoutParams lp(int width, int height, float weight) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.weight = weight;
        return params;
    }

    public static void margins(View view, int left, int top, int right, int bottom) {
        ViewGroup.LayoutParams raw = view.getLayoutParams();
        if (raw instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) raw).setMargins(left, top, right, bottom);
            view.setLayoutParams(raw);
        }
    }

    public static int mixColor(int base, int tint, float tintAmount) {
        float amount = Math.max(0f, Math.min(1f, tintAmount));
        int a = Color.alpha(base);
        int r = Math.round(Color.red(base) * (1 - amount) + Color.red(tint) * amount);
        int g = Math.round(Color.green(base) * (1 - amount) + Color.green(tint) * amount);
        int b = Math.round(Color.blue(base) * (1 - amount) + Color.blue(tint) * amount);
        return Color.argb(a, r, g, b);
    }
}
