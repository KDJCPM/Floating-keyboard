package com.kdjcp.floatingkeyboard;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.util.Log;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/** The menu shown after tapping the draggable settings orb. */
public final class HudSettingsDialog {

    public interface Listener {
        void onEditLayout();

        void onExportLayout();

        void onImportLayout();

        void onSuChanged(String su);

        void onBallSizeChanged(float scale);

        /** Toggle the HUD controls; the settings orb stays visible. */
        void onToggleView();

        boolean isViewHidden();

        /** Stop the floating keyboard and close the orb. */
        void onExit();
    }

    private final Context context;
    private final Listener listener;
    private final Dialog dialog;
    private Runnable onDismiss;

    public HudSettingsDialog(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        this.dialog = new Dialog(context, R.style.FloatingDialogFullscreen);
        build();
    }

    private void build() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        // Outside taps are handled by the full-screen ScrollView shell, so the
        // dialog itself must not dismiss on touches outside its window (e.g. a
        // swipe starting in a system-bar inset).
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(ignored -> {
            if (onDismiss != null) {
                onDismiss.run();
            }
        });
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(18), dp(18), dp(16));
        panel.setBackground(Ui.rounded(context, 22, 0xFA111118, 1, 0x33FFFFFF));
        panel.setElevation(dp(18));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_keyboard);
        icon.setColorFilter(Ui.ACCENT);
        icon.setBackground(Ui.rounded(context, 12, 0x1FC7BFFF, 1, 0x33C7BFFF));
        icon.setPadding(dp(8), dp(8), dp(8), dp(8));
        header.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout titles = new LinearLayout(context);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(12), 0, 0, 0);
        TextView title = Ui.text(context, context.getString(R.string.settings_title),
                18, Ui.TEXT, true);
        TextView subtitle = Ui.text(context, context.getString(R.string.settings_subtitle),
                11, Ui.TEXT_MUTED, false);
        titles.addView(title);
        titles.addView(subtitle);
        header.addView(titles, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView close = Ui.text(context, "×", 22, Ui.TEXT_MUTED, false);
        close.setGravity(Gravity.CENTER);
        close.setBackground(Ui.ripple(context, 14, 0x00000000, 0x33FFFFFF, 0, 0));
        close.setOnClickListener(v -> dialog.dismiss());
        header.addView(close, new LinearLayout.LayoutParams(dp(36), dp(36)));
        panel.addView(header);

        View divider = new View(context);
        divider.setBackgroundColor(0x22FFFFFF);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dividerParams.topMargin = dp(16);
        dividerParams.bottomMargin = dp(7);
        panel.addView(divider, dividerParams);

        panel.addView(row(R.drawable.ic_edit, context.getString(R.string.menu_edit),
                "拖动、增删和配置悬浮控件", () -> {
                    dialog.dismiss();
                    listener.onEditLayout();
                }));
        panel.addView(row(R.drawable.ic_eye,
                listener.isViewHidden() ? "打开视图" : "关闭视图",
                listener.isViewHidden() ? "重新显示浮动键盘控件" : "隐藏控件，仅保留悬浮球", () -> {
                    // Close the orb menu immediately, then apply the toggle.
                    dialog.dismiss();
                    listener.onToggleView();
                }));
        panel.addView(row(R.drawable.ic_export, context.getString(R.string.menu_export),
                "保存为 JSON 布局文件", () -> {
                    dialog.dismiss();
                    listener.onExportLayout();
                }));
        panel.addView(row(R.drawable.ic_import, context.getString(R.string.menu_import),
                "从 JSON 文件恢复，支持 Anland HUD", () -> {
                    dialog.dismiss();
                    listener.onImportLayout();
                }));
        panel.addView(row(R.drawable.ic_terminal, context.getString(R.string.menu_su),
                HudRepository.getSuCommand(context), () -> {
                    dialog.dismiss();
                    showSuDialog();
                }));

        LinearLayout sizeBox = new LinearLayout(context);
        sizeBox.setOrientation(LinearLayout.VERTICAL);
        sizeBox.setPadding(dp(10), dp(8), dp(10), dp(4));
        sizeBox.setBackground(Ui.rounded(context, 12, 0x0AFFFFFF, 1, 0x14FFFFFF));
        LinearLayout.LayoutParams sizeBoxParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sizeBoxParams.topMargin = dp(6);
        panel.addView(sizeBox, sizeBoxParams);

        LinearLayout sizeTitleRow = new LinearLayout(context);
        sizeTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView sizeTitle = Ui.text(context, "悬浮球大小", 12, Ui.TEXT, true);
        sizeTitleRow.addView(sizeTitle, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        final float[] currentScale = {HudRepository.getBallScale(context)};
        TextView sizeValue = Ui.text(context,
                Math.round(currentScale[0] * 100f) + "%", 11, Ui.ACCENT, true);
        sizeValue.setGravity(Gravity.END);
        sizeTitleRow.addView(sizeValue);
        sizeBox.addView(sizeTitleRow);

        SeekBar sizeBar = new SeekBar(context);
        sizeBar.setMax(130);
        sizeBar.setProgress(Math.round(currentScale[0] * 100f) - 20);
        sizeBar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        sizeBar.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        sizeBar.setProgressBackgroundTintList(ColorStateList.valueOf(0x33FFFFFF));
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float scale = (progress + 20) / 100f;
                currentScale[0] = scale;
                sizeValue.setText(Math.round(scale * 100f) + "%");
                if (fromUser) {
                    HudRepository.setBallScale(context, scale);
                    listener.onBallSizeChanged(scale);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(34));
        barParams.topMargin = dp(1);
        sizeBox.addView(sizeBar, barParams);

        TextView exit = Ui.text(context, "退出", 13, Ui.DANGER, true);
        exit.setGravity(Gravity.CENTER);
        exit.setCompoundDrawablePadding(dp(8));
        exit.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_exit, 0, 0, 0);
        exit.setPadding(0, dp(12), 0, dp(12));
        exit.setBackground(Ui.ripple(context, 12, 0x22F38BA8, 0x33F38BA8, 1, 0x66F38BA8));
        exit.setOnClickListener(v -> {
            dialog.dismiss();
            listener.onExit();
        });
        LinearLayout.LayoutParams exitParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44));
        exitParams.topMargin = dp(10);
        panel.addView(exit, exitParams);

        TextView cancel = Ui.text(context, context.getString(R.string.cancel), 13,
                Ui.TEXT_MUTED, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, dp(12), 0, dp(12));
        cancel.setBackground(Ui.ripple(context, 12, 0x0FFFFFFF, 0x22FFFFFF, 1, 0x1FFFFFFF));
        cancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        cancelParams.topMargin = dp(10);
        panel.addView(cancel, cancelParams);

        TextView footer = Ui.text(context, "v0.1 · /dev/input/event0-8 · Anland HUD",
                10, 0xFF6F6B7A, false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(10);
        panel.addView(footer, footerParams);

        // Full-screen scrollable shell: the panel is centred when it fits and
        // scrolls when it does not. The shell itself is clickable so a tap on
        // the dimmed area outside the panel dismisses the menu, while a drag
        // is handled by the ScrollView and never reaches the click listener.
        FrameLayout content = new FrameLayout(context);
        content.setClickable(true);
        final float[] down = new float[2];
        final boolean[] moved = {false};
        final int touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        content.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    down[0] = event.getRawX();
                    down[1] = event.getRawY();
                    moved[0] = false;
                    return false;
                case MotionEvent.ACTION_MOVE:
                    if (Math.hypot(event.getRawX() - down[0],
                            event.getRawY() - down[1]) > touchSlop) {
                        moved[0] = true;
                    }
                    return false;
                case MotionEvent.ACTION_UP:
                    // Only a clean tap on the dimmed area closes the menu; a
                    // drag/swipe (even a horizontal one that the vertical
                    // ScrollView does not consume) must leave it open.
                    if (!moved[0] && Math.hypot(event.getRawX() - down[0],
                            event.getRawY() - down[1]) <= touchSlop) {
                        dialog.dismiss();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    moved[0] = false;
                    return false;
                default:
                    return false;
            }
        });

        int panelWidth = Math.min(dp(340), Math.max(1, Ui.screenWidth(context) - dp(32)));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                panelWidth, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        panelParams.topMargin = dp(24);
        panelParams.bottomMargin = dp(24);
        panel.setClickable(true);
        content.addView(panel, panelParams);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(scroll);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.TOP | Gravity.START);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            window.setDimAmount(0.56f);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            // Let the scroll view (and its dimmed outside-tap area) cover the
            // whole screen, including the status/navigation bar areas.
            window.getDecorView().setFitsSystemWindows(false);
            if (Build.VERSION.SDK_INT >= 30) {
                window.setDecorFitsSystemWindows(false);
            } else {
                window.getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            }
            window.setLayout(Ui.screenWidth(context), Ui.screenHeight(context));
        }
    }

    private View row(int iconRes, String title, String subtitle, Runnable onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(10), dp(9));
        row.setBackground(Ui.ripple(context, 12, 0x0AFFFFFF, 0x26C7BFFF, 0, 0));
        row.setClickable(true);
        row.setFocusable(true);

        ImageView icon = new ImageView(context);
        icon.setImageResource(iconRes);
        icon.setColorFilter(Ui.ACCENT);
        row.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));

        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(12), 0, dp(8), 0);
        TextView titleView = Ui.text(context, title, 14, Ui.TEXT, true);
        TextView subtitleView = Ui.text(context, subtitle, 10, Ui.TEXT_MUTED, false);
        subtitleView.setSingleLine(true);
        subtitleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labels.addView(titleView);
        labels.addView(subtitleView);
        row.addView(labels, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView chevron = Ui.text(context, "›", 22, 0xFF777384, false);
        chevron.setGravity(Gravity.CENTER);
        row.addView(chevron, new LinearLayout.LayoutParams(dp(20), dp(36)));

        row.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(2);
        row.setLayoutParams(params);
        return row;
    }

    private void showSuDialog() {
        Dialog suDialog = new Dialog(context, R.style.FloatingDialog);
        suDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(20), dp(20), dp(16));
        panel.setBackground(Ui.rounded(context, 20, 0xFA111118, 1, 0x33FFFFFF));

        TextView title = Ui.text(context, "自定义 su", 18, Ui.TEXT, true);
        panel.addView(title);

        TextView hint = Ui.text(context,
                "填写启动 root shell 的命令或绝对路径。默认是 su；Magisk / KernelSU 也可填写 su 或 /system/xbin/su。",
                11, Ui.TEXT_MUTED, false);
        hint.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(5);
        panel.addView(hint, hintParams);

        EditText input = new EditText(context);
        input.setText(HudRepository.getSuCommand(context));
        input.setHint("su");
        input.setSingleLine(true);
        input.setTextSize(14);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(0xFF6F6B7A);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        input.setBackground(Ui.rounded(context, 10, Ui.SURFACE_HIGH, 1, 0x33FFFFFF));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        inputParams.topMargin = dp(14);
        panel.addView(input, inputParams);

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(16);

        TextView cancel = Ui.text(context, "取消", 13, Ui.TEXT_MUTED, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(16), dp(10), dp(16), dp(10));
        cancel.setBackground(Ui.ripple(context, 10, 0x00000000, 0x26FFFFFF, 0, 0));
        cancel.setOnClickListener(v -> suDialog.dismiss());
        actions.addView(cancel);

        TextView save = Ui.text(context, "保存并重连", 13, 0xFF14141A, true);
        save.setGravity(Gravity.CENTER);
        save.setPadding(dp(16), dp(10), dp(16), dp(10));
        save.setBackground(Ui.ripple(context, 10, Ui.ACCENT, 0x55FFFFFF, 0, 0));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        saveParams.leftMargin = dp(8);
        actions.addView(save, saveParams);
        panel.addView(actions, actionsParams);

        save.setOnClickListener(v -> {
            String value = input.getText().toString().trim();
            if (value.isEmpty()) {
                value = "su";
            }
            if (value.contains("\n") || value.contains("\r")) {
                Toast.makeText(context, "su 命令不能包含换行", Toast.LENGTH_SHORT).show();
                return;
            }
            HudRepository.setSuCommand(context, value);
            suDialog.dismiss();
            listener.onSuChanged(value);
            Toast.makeText(context, "已保存 su，正在重新连接 Root", Toast.LENGTH_SHORT).show();
        });

        suDialog.setContentView(panel);
        Window window = suDialog.getWindow();
        if (window != null) {
            window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.CENTER);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.65f);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        suDialog.show();
        Window shown = suDialog.getWindow();
        if (shown != null) {
            shown.setLayout(Math.min(dp(340), Ui.screenWidth(context) - dp(32)),
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }
        input.requestFocus();
    }

    public void show() {
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            // Explicit screen-sized bounds (rather than MATCH_PARENT) are needed
            // for an overlay window to cover the navigation-bar area too.
            window.setLayout(Ui.screenWidth(context), Ui.screenHeight(context));
            // Dialog.show() may re-apply decor insets; make sure the full-screen
            // shell still reaches the screen edges.
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            Log.d("HudSettingsDialog", "flags=0x"
                    + Integer.toHexString(window.getAttributes().flags)
                    + " size=" + window.getAttributes().width + "x"
                    + window.getAttributes().height);
        }
    }

    public void setOnDismiss(Runnable callback) {
        this.onDismiss = callback;
    }

    public boolean isShowing() {
        return dialog.isShowing();
    }

    public void dismiss() {
        dialog.dismiss();
    }

    private int dp(int value) {
        return Ui.dp(context, value);
    }
}
