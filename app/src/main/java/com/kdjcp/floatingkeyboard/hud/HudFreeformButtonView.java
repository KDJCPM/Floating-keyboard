package com.kdjcp.floatingkeyboard.hud;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * Visual Freeform Button View with touch down/up states and swipe-up popup support.
 */
public final class HudFreeformButtonView extends View {

    public interface ButtonActionListener {
        void onButtonPress(HudButton button, boolean isDown);
        void onPopupTrigger(HudButton button);
        /** A configured long-press action was triggered. */
        default void onButtonLongPress(HudButton button) {}
        /** Typematic repeat tick while a key is held ("Repeat while held"). */
        default void onButtonRepeat(HudButton button) {}
        /** A held press was cancelled (gesture, detach, disabled): release it. */
        default void onButtonCancel(HudButton button) {
            onButtonPress(button, false);
        }
    }

    /** Movement that cancels a pending long press, in dp. */
    private static final float LONG_PRESS_SLOP_DP = 12f;

    private final HudButton mModel;
    private final ButtonActionListener mListener;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mBounds = new RectF();
    private final Path mPath = new Path();
    private final float[] mRadii = new float[8];
    private final HudButtonPress mPress = new HudButtonPress();

    private boolean mActiveHighlight;
    private boolean mIsPressed;
    private float mDownX;
    private float mDownY;
    private boolean mPopupTriggered;
    // A configured long-press action competes with the release and swipe actions.
    private boolean mLongPressArmed = false;
    private boolean mLongPressFired = false;
    // In edit mode the parent HudOverlayView already owns the touch stream
    // (it uses an OnTouchListener to drag-to-move). We must NOT respond to
    // touch ourselves, or the parent would think we have a competing gesture
    // and we would also accidentally trigger button press on every tap.
    private boolean mInEditMode = false;

    // Hold behaviour. A key is held down while the finger is on it, exactly like
    // a physical keyboard key, so games see a continuous press. With "repeat"
    // enabled the key is also re-tapped at the system typematic rate for text
    // fields that only read key presses; the key stays held between ticks.
    private static final long REPEAT_INITIAL_DELAY_MS = 320L;
    private static final long REPEAT_INTERVAL_MS = 60L;
    private final Handler mRepeatHandler = new Handler(Looper.getMainLooper());
    private final Runnable mRepeatTick = new Runnable() {
        @Override public void run() {
            if (!mIsPressed || mListener == null || !mPress.isHeld()) return;
            mListener.onButtonRepeat(mModel);
            mRepeatHandler.postDelayed(this, REPEAT_INTERVAL_MS);
        }
    };

    private final Runnable mLongPressTick = new Runnable() {
        @Override public void run() {
            if (!mIsPressed || !mLongPressArmed) return;
            mLongPressFired = true;
            // A long-press binding replaces the key hold: release first, then act.
            releaseHeldKey(false);
            mPress.cancel();
            stopRepeat();
            if (isHapticEnabled()) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (mListener != null) mListener.onButtonLongPress(mModel);
        }
    };

    private boolean hasLongPress() {
        return mModel != null && mModel.longPressAction != null;
    }

    private void dropLongPress() {
        mLongPressArmed = false;
        mRepeatHandler.removeCallbacks(mLongPressTick);
    }

    public HudFreeformButtonView(Context context, HudButton model, ButtonActionListener listener) {
        super(context);
        this.mModel = model;
        this.mListener = listener;

        mTextPaint.setColor(Color.WHITE);
        mTextPaint.setTextAlign(Paint.Align.CENTER);
        mTextPaint.setFakeBoldText(true);
        mPress.setHoldMode(model == null ? HudButtonPress.HOLD_NONE : model.resolveHoldMode());
        ProjectionAction action = ProjectionAction.fromBinding(model.action);
        if (action != null) {
            setContentDescription(context.getString(action.label));
            setOnClickListener(v -> {
                if (!mInEditMode) sendPrimaryTap();
            });
        }
    }

    public void setActiveHighlight(boolean active) {
        if (mActiveHighlight != active) {
            mActiveHighlight = active;
            setActivated(active);
            invalidate();
        }
    }

    /** Applied after the editor changes the hold setting of this key. */
    public void setHoldMode(int mode) {
        if (mPress.isHeld() && mode != HudButtonPress.HOLD_KEY) {
            // Never leave a key stuck down if the style changes mid-press.
            releaseHeldKey(true);
            mPress.cancel();
        }
        mPress.setHoldMode(mode);
    }

    public void setInEditMode(boolean editMode) {
        mInEditMode = editMode;
        if (editMode) {
            mIsPressed = false;
            releaseHeldKey(true);
            mPress.cancel();
            stopRepeat();
            dropLongPress();
        }
    }

    private void notifyPress(boolean down) {
        if (mListener != null) mListener.onButtonPress(mModel, down);
    }

    private void sendPrimaryTap() {
        if (mListener == null) return;
        mListener.onButtonPress(mModel, true);
        mListener.onButtonPress(mModel, false);
    }

    @Override
    protected void onDetachedFromWindow() {
        mIsPressed = false;
        releaseHeldKey(true);
        mPress.cancel();
        stopRepeat();
        dropLongPress();
        super.onDetachedFromWindow();
    }

    private boolean isRepeatable() {
        return mModel != null && !mModel.sendOnRelease && mModel.action != null
                && (HudAction.TYPE_KEY.equals(mModel.action.type)
                    || HudAction.TYPE_MODIFIER.equals(mModel.action.type))
                && mModel.action.code > 0 && mModel.action.repeat
                && mPress.holdsDown();
    }

    private void startRepeat() {
        mRepeatHandler.removeCallbacks(mRepeatTick);
        if (!isRepeatable()) return;
        mRepeatHandler.postDelayed(mRepeatTick, REPEAT_INITIAL_DELAY_MS);
    }

    private void stopRepeat() {
        mRepeatHandler.removeCallbacks(mRepeatTick);
    }

    public static void computeRadii(int shape, float r, float[] outRadii) {
        // [Top-Left x, y, Top-Right x, y, Bottom-Right x, y, Bottom-Left x, y]
        java.util.Arrays.fill(outRadii, 0f);
        switch (shape) {
            case HudButton.CORNER_TOP_LEFT:
                outRadii[0] = r; outRadii[1] = r;
                break;
            case HudButton.CORNER_TOP_RIGHT:
                outRadii[2] = r; outRadii[3] = r;
                break;
            case HudButton.CORNER_BOTTOM_LEFT:
                outRadii[6] = r; outRadii[7] = r;
                break;
            case HudButton.CORNER_BOTTOM_RIGHT:
                outRadii[4] = r; outRadii[5] = r;
                break;
            case HudButton.CORNER_LEFT_BOTH:
                outRadii[0] = r; outRadii[1] = r;
                outRadii[6] = r; outRadii[7] = r;
                break;
            case HudButton.CORNER_RIGHT_BOTH:
                outRadii[2] = r; outRadii[3] = r;
                outRadii[4] = r; outRadii[5] = r;
                break;
            case HudButton.CORNER_ALL:
                java.util.Arrays.fill(outRadii, r);
                break;
            case HudButton.CORNER_NONE:
            default:
                break;
        }
    }

    public HudButton getModel() {
        return mModel;
    }

    private boolean isHapticEnabled() {
        return mModel.hapticEnabled;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float density = getResources().getDisplayMetrics().density;
        int w = Math.round(mModel.widthDp * density);
        int h = Math.round(mModel.heightDp * density);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float w = getWidth();
        float h = getHeight();
        mBounds.set(2, 2, w - 2, h - 2);

        // Fill
        mPaint.setStyle(Paint.Style.FILL);
        boolean highlighted = mIsPressed || mActiveHighlight;
        int baseColor = highlighted ? mModel.activeColor : mModel.bgColor;
        int origAlpha = (baseColor >>> 24);
        int finalAlpha = Math.round(mModel.opacity * origAlpha);
        mPaint.setColor((baseColor & 0x00FFFFFF) | (finalAlpha << 24));
        float corner = mModel.cornerRadiusDp * density;

        computeRadii(mModel.cornerShape, corner, mRadii);
        mPath.reset();
        mPath.addRoundRect(mBounds, mRadii, Path.Direction.CW);
        canvas.drawPath(mPath, mPaint);

        // Stroke
        if (mModel.borderStrokeWidthDp > 0) {
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(Math.max(1, Math.round(mModel.borderStrokeWidthDp * density)));
            mPaint.setColor(mModel.borderColor);
            canvas.drawPath(mPath, mPaint);
        }

        // Text or Icon
        if (mModel.iconId != null && !HudVectorIcons.ICON_NONE.equals(mModel.iconId) && !mModel.iconId.isEmpty()) {
            mPaint.setColor(highlighted ? 0xFF11111B : mModel.textColor);
            float iconSize = Math.min(w, h) * 0.46f;
            HudVectorIcons.drawIcon(canvas, mModel.iconId, w * 0.5f, h * 0.5f, iconSize, mPaint);
        } else {
            // Text with auto font scaling and alignment
            mTextPaint.setColor(highlighted ? 0xFF11111B : mModel.textColor);
            String label = mModel.label != null ? mModel.label : "BTN";
            float maxTextWidth = w - 16 * density;
            float textSize = Math.min(w, h) * 0.35f;
            mTextPaint.setTextSize(textSize);
            float textW = mTextPaint.measureText(label);
            if (textW > maxTextWidth && textW > 0) {
                mTextPaint.setTextSize(Math.max(8 * density, textSize * (maxTextWidth / textW)));
            }
            float textY = h * 0.5f - ((mTextPaint.descent() + mTextPaint.ascent()) * 0.5f);

            float textX;
            if (mModel.textAlign == HudButton.ALIGN_LEFT) {
                mTextPaint.setTextAlign(Paint.Align.LEFT);
                textX = 10 * density;
            } else if (mModel.textAlign == HudButton.ALIGN_RIGHT) {
                mTextPaint.setTextAlign(Paint.Align.RIGHT);
                textX = w - 10 * density;
            } else {
                mTextPaint.setTextAlign(Paint.Align.CENTER);
                textX = w * 0.5f;
            }
            canvas.drawText(label, textX, textY, mTextPaint);
        }

        // Secondary popup glyph dot if configured
        if (mModel.popupAction != null) {
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(0xCC80DEEA);
            canvas.drawCircle(w - 7 * density, 7 * density, 2.5f * density, mPaint);
        }
    }

    /**
     * Releases the key if this gesture holds it. {@code canceled} marks a
     * gesture/detach release so listeners can distinguish it from a normal tap.
     */
    private void releaseHeldKey(boolean canceled) {
        if (!mPress.isHeld()) return;
        mPress.cancel();
        if (mListener == null) return;
        if (canceled) mListener.onButtonCancel(mModel);
        else mListener.onButtonPress(mModel, false);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            mIsPressed = false;
            releaseHeldKey(true);
            mPress.cancel();
            stopRepeat();
            dropLongPress();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Edit mode: the parent's OnTouchListener already owns this widget for
        // drag-to-move. Returning false here is the Android-idiomatic way of
        // saying "I don't want to handle this; my parent will".
        if (mInEditMode) return false;

        float y = event.getY();
        float density = getResources().getDisplayMetrics().density;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = event.getX();
                mDownY = y;
                mIsPressed = true;
                mPopupTriggered = false;
                mLongPressFired = false;
                if (isHapticEnabled()) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                invalidate();
                if (hasLongPress()) {
                    mLongPressArmed = true;
                    mRepeatHandler.postDelayed(mLongPressTick, Math.max(HudButton.LONG_PRESS_MIN_MS,
                            Math.min(HudButton.LONG_PRESS_MAX_MS, mModel.longPressMs)));
                }
                // Keys press on touch down (hold style); commands tap on down;
                // "send on release" buttons wait for ACTION_UP.
                mPress.down(mModel.sendOnRelease, () -> notifyPress(true), this::sendPrimaryTap);
                startRepeat();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (mLongPressArmed && Math.hypot(event.getX() - mDownX, y - mDownY) > LONG_PRESS_SLOP_DP * density) {
                    dropLongPress();
                }
                if (!mLongPressFired && mModel.popupAction != null && !mPopupTriggered && (mDownY - y) > 30 * density) {
                    mPopupTriggered = true;
                    mIsPressed = false;
                    stopRepeat();
                    dropLongPress();
                    // The upward swipe replaces the key: release it first so a
                    // held key does not stick.
                    releaseHeldKey(true);
                    mPress.cancel();
                    if (isHapticEnabled()) performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                    invalidate();
                    if (mListener != null) {
                        mListener.onPopupTrigger(mModel);
                    }
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean canceled = event.getActionMasked() == MotionEvent.ACTION_CANCEL;
                mIsPressed = false;
                stopRepeat();
                dropLongPress();
                invalidate();
                if (mLongPressFired) {
                    mLongPressFired = false;
                    mPress.cancel();
                    return true;   // the hold already did its job
                }
                if (canceled) {
                    // A cancelled gesture must never trigger a deferred tap, but
                    // a held key still has to be released or it would stick down.
                    releaseHeldKey(true);
                    mPress.cancel();
                    return true;
                }
                if (mPopupTriggered) {
                    mPress.cancel();
                    return true;
                }
                mPress.up(mModel.sendOnRelease, false,
                        () -> notifyPress(false), this::sendPrimaryTap);
                return true;
        }
        return super.onTouchEvent(event);
    }
}
