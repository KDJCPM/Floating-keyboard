package com.kdjcp.floatingkeyboard;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** Launcher/status screen; all real controls live in the overlay service. */
public final class MainActivity extends android.app.Activity {
    private TextView overlayValue;
    private TextView rootValue;
    private TextView rootDetail;
    private TextView heroPill;
    private TextView startButton;
    private TextView stopButton;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean autoStartAttempted;

    private final Runnable statusTick = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            handler.postDelayed(this, 1200);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        setContentView(buildUi());

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }

        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission();
        } else {
            RootInput.get(this).ensureStarted();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(statusTick);
        handler.post(statusTick);
        // Auto-start once per visit, unless the user pressed 退出.
        if (Settings.canDrawOverlays(this) && HudRepository.isOverlayEnabled(this)
                && !autoStartAttempted) {
            autoStartAttempted = true;
            startOverlay(false);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(statusTick);
    }

    private View buildUi() {
        FrameLayout frame = new FrameLayout(this);
        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0B0B10, 0xFF15111F, 0xFF0A0A0E});
        frame.setBackground(background);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        frame.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(26), dp(22), dp(30));
        scroll.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        frame.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            scroll.setPadding(0, top, 0, bottom);
            return insets;
        });

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_launcher);
        hero.addView(icon, new LinearLayout.LayoutParams(dp(58), dp(58)));

        LinearLayout heroText = new LinearLayout(this);
        heroText.setOrientation(LinearLayout.VERTICAL);
        heroText.setPadding(dp(13), 0, 0, 0);
        TextView title = Ui.text(this, "浮动键盘", 27, Ui.TEXT, true);
        TextView subtitle = Ui.text(this, "Root HUD · Anland 浮动控件布局", 12,
                Ui.TEXT_MUTED, false);
        heroText.addView(title);
        heroText.addView(subtitle);
        hero.addView(heroText, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        heroPill = Ui.text(this, "未启动", 11, Ui.TEXT_MUTED, true);
        heroPill.setGravity(Gravity.CENTER);
        heroPill.setPadding(dp(10), dp(5), dp(10), dp(5));
        heroPill.setBackground(Ui.rounded(this, 99, 0x1FFFFFFF, 1, 0x22FFFFFF));
        hero.addView(heroPill);
        content.addView(hero);

        TextView intro = Ui.text(this,
                "全屏悬浮控件覆盖在所有应用之上；空白区域不拦截触摸。拖动右侧悬浮球可打开 HUD 菜单。",
                12, Ui.TEXT_MUTED, false);
        intro.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        introParams.topMargin = dp(18);
        content.addView(intro, introParams);

        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setPadding(dp(15), dp(14), dp(15), dp(14));
        statusCard.setBackground(Ui.rounded(this, 18, 0xE617171F, 1, 0x22FFFFFF));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = dp(18);
        content.addView(statusCard, cardParams);

        TextView cardTitle = Ui.text(this, "运行状态", 12, Ui.TEXT_MUTED, true);
        cardTitle.setLetterSpacing(0.08f);
        statusCard.addView(cardTitle);

        View overlayRow = statusRow("悬浮窗权限", "等待授权");
        overlayValue = (TextView) overlayRow.getTag();
        statusCard.addView(overlayRow, rowParams(13));

        View rootRow = statusRow("Root / 输入写入", "未连接");
        rootValue = (TextView) rootRow.getTag();
        statusCard.addView(rootRow, rowParams(3));

        rootDetail = Ui.text(this, "目标：/dev/input/event0-8", 10, 0xFF747080, false);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        detailParams.leftMargin = dp(14);
        detailParams.topMargin = dp(2);
        statusCard.addView(rootDetail, detailParams);

        LinearLayout sizeCard = new LinearLayout(this);
        sizeCard.setOrientation(LinearLayout.VERTICAL);
        sizeCard.setPadding(dp(15), dp(13), dp(15), dp(7));
        sizeCard.setBackground(Ui.rounded(this, 18, 0xE617171F, 1, 0x22FFFFFF));
        LinearLayout.LayoutParams sizeCardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sizeCardParams.topMargin = dp(12);
        content.addView(sizeCard, sizeCardParams);

        LinearLayout sizeTitleRow = new LinearLayout(this);
        sizeTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView sizeTitle = Ui.text(this, "悬浮球大小", 12, Ui.TEXT, true);
        sizeTitleRow.addView(sizeTitle, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        float initialScale = HudRepository.getBallScale(this);
        TextView sizeValue = Ui.text(this, Math.round(initialScale * 100f) + "%",
                11, Ui.ACCENT, true);
        sizeValue.setGravity(Gravity.END);
        sizeTitleRow.addView(sizeValue);
        sizeCard.addView(sizeTitleRow);

        SeekBar ballSizeBar = new SeekBar(this);
        ballSizeBar.setMax(130);
        ballSizeBar.setProgress(Math.round(initialScale * 100f) - 20);
        ballSizeBar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        ballSizeBar.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        ballSizeBar.setProgressBackgroundTintList(ColorStateList.valueOf(0x33FFFFFF));
        ballSizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float scale = (progress + 20) / 100f;
                sizeValue.setText(Math.round(scale * 100f) + "%");
                if (fromUser) {
                    HudRepository.setBallScale(MainActivity.this, scale);
                    HudRepository.notifyBallSizeChanged(MainActivity.this);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        LinearLayout.LayoutParams ballBarParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(34));
        sizeCard.addView(ballSizeBar, ballBarParams);

        TextView sizeHint = Ui.text(this, "20% – 150% · 默认 100%，拖动时实时更新悬浮球",
                9, Ui.TEXT_MUTED, false);
        sizeCard.addView(sizeHint);

        startButton = Ui.button(this, "启动全屏浮动键盘", Ui.ACCENT, 0xFF14141A, 14);
        startButton.setTextSize(14);
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        startParams.topMargin = dp(20);
        startButton.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                requestOverlayPermission();
            } else {
                startOverlay(true);
            }
        });
        content.addView(startButton, startParams);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        stopButton = actionButton("停止悬浮窗", R.drawable.ic_stop, v -> {
            HudRepository.setOverlayEnabled(this, false);
            stopService(new Intent(this, OverlayService.class));
            OverlayService.running = false;
            refreshStatus();
            Toast.makeText(this, "浮动 HUD 已停止", Toast.LENGTH_SHORT).show();
        });
        TextView edit = actionButton("打开/关闭视图", R.drawable.ic_eye,
                v -> toggleView());
        stopButton.setLayoutParams(weightParams(1, dp(6)));
        edit.setLayoutParams(weightParams(1, 0));
        actionRow.addView(stopButton);
        actionRow.addView(edit);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionParams.topMargin = dp(10);
        content.addView(actionRow, actionParams);

        LinearLayout actionRow2 = new LinearLayout(this);
        actionRow2.setOrientation(LinearLayout.HORIZONTAL);
        TextView importButton = actionButton("导入布局", R.drawable.ic_import,
                v -> openTransfer(OverlayService.TRANSFER_IMPORT));
        TextView exportButton = actionButton("导出布局", R.drawable.ic_export,
                v -> openTransfer(OverlayService.TRANSFER_EXPORT));
        importButton.setLayoutParams(weightParams(1, dp(6)));
        exportButton.setLayoutParams(weightParams(1, 0));
        actionRow2.addView(importButton);
        actionRow2.addView(exportButton);
        LinearLayout.LayoutParams action2Params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        action2Params.topMargin = dp(10);
        content.addView(actionRow2, action2Params);

        LinearLayout exitRow = new LinearLayout(this);
        exitRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView suButton = actionButton("自定义 su 命令 / 路径", R.drawable.ic_terminal,
                v -> showSuDialog());
        suButton.setLayoutParams(weightParams(1, 0));
        TextView exitButton = actionButton("退出", R.drawable.ic_exit, v -> exitFloatingKeyboard());
        exitButton.setTextColor(Ui.DANGER);
        exitButton.setLayoutParams(weightParams(0.55f, dp(8)));
        exitRow.addView(suButton);
        exitRow.addView(exitButton);
        LinearLayout.LayoutParams exitRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        exitRowParams.topMargin = dp(10);
        content.addView(exitRow, exitRowParams);

        LinearLayout guideCard = new LinearLayout(this);
        guideCard.setOrientation(LinearLayout.VERTICAL);
        guideCard.setPadding(dp(16), dp(15), dp(16), dp(15));
        guideCard.setBackground(Ui.rounded(this, 18, 0x9917171F, 1, 0x1FFFFFFF));
        LinearLayout.LayoutParams guideParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        guideParams.topMargin = dp(20);
        content.addView(guideCard, guideParams);
        TextView guideTitle = Ui.text(this, "使用方式", 12, Ui.ACCENT, true);
        guideTitle.setLetterSpacing(0.08f);
        guideCard.addView(guideTitle);
        String[] steps = new String[]{
                "1  授予悬浮窗权限，MainActivity 会自动启动 HUD。",
                "2  首次按键时授予 Root；su 弹窗需选择允许。",
                "3  拖动右上角悬浮球，打开「编辑浮动控件布局」。",
                "4  保存后布局立即生效；导入支持 Anland 旧版 HUD JSON。",
                "5  按键会由 root 直接写入 /dev/input/event0-8。"
        };
        for (String step : steps) {
            TextView row = Ui.text(this, step, 11, Ui.TEXT_MUTED, false);
            row.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(8);
            guideCard.addView(row, params);
        }

        TextView footer = Ui.text(this,
                "HUD 视觉与浮动布局交互参考 SuperTurtleDev/anland legacy · GPL-3.0",
                9, 0xFF5C5868, false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(22);
        content.addView(footer, footerParams);

        return frame;
    }

    private View statusRow(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(0), dp(9), dp(0), dp(9));

        View dot = new View(this);
        dot.setBackground(Ui.rounded(this, 99, 0xFF777384));
        row.addView(dot, new LinearLayout.LayoutParams(dp(7), dp(7)));

        TextView labelView = Ui.text(this, label, 13, Ui.TEXT, false);
        labelView.setPadding(dp(9), 0, 0, 0);
        row.addView(labelView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView valueView = Ui.text(this, value, 12, Ui.TEXT_MUTED, true);
        valueView.setGravity(Gravity.END);
        row.addView(valueView);
        row.setTag(valueView);
        return row;
    }

    private LinearLayout.LayoutParams rowParams(int topMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(topMarginDp);
        return params;
    }

    private TextView actionButton(String label, int iconRes, View.OnClickListener click) {
        TextView button = Ui.text(this, label, 12, Ui.TEXT, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        button.setCompoundDrawablePadding(dp(8));
        button.setCompoundDrawablesWithIntrinsicBounds(iconRes, 0, 0, 0);
        button.setBackground(Ui.ripple(this, 13, 0xFF1B1B24, 0x33C7BFFF, 1, 0x22FFFFFF));
        button.setOnClickListener(click);
        button.setMinHeight(dp(46));
        return button;
    }

    private LinearLayout.LayoutParams weightParams(float weight, int leftMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, weight);
        params.leftMargin = leftMargin;
        return params;
    }

    private void refreshStatus() {
        boolean overlayGranted = Settings.canDrawOverlays(this);
        boolean running = OverlayService.running;
        if (overlayGranted) {
            overlayValue.setText(running ? "已授权 · 运行中" : "已授权");
            overlayValue.setTextColor(running ? Ui.SUCCESS : Ui.TEXT_MUTED);
            heroPill.setText(running ? "HUD 运行中" : "未启动");
            heroPill.setTextColor(running ? Ui.SUCCESS : Ui.TEXT_MUTED);
            heroPill.setBackground(Ui.rounded(this, 99,
                    running ? 0x1FA6E3A1 : 0x1FFFFFFF, 1,
                    running ? 0x55A6E3A1 : 0x22FFFFFF));
        } else {
            overlayValue.setText("未授权");
            overlayValue.setTextColor(Ui.DANGER);
            heroPill.setText("待授权");
            heroPill.setTextColor(Ui.DANGER);
            heroPill.setBackground(Ui.rounded(this, 99, 0x1FF38BA8, 1, 0x55F38BA8));
        }

        RootInput root = RootInput.get(this);
        boolean rootReady = root.isReady();
        rootValue.setText(root.getStatusText());
        rootValue.setTextColor(rootReady ? Ui.SUCCESS : 0xFFD8B4C8);
        String mode = root.getModeText();
        rootDetail.setText(mode.isEmpty()
                ? "目标：/dev/input/event0-8 · 等待 root 授权"
                : mode + " · event0-8");
        startButton.setText(running ? "重新启动浮动键盘" : "启动全屏浮动键盘");
        stopButton.setAlpha(running ? 1f : 0.55f);
    }

    /** "退出": stop the floating keyboard completely and close the orb. */
    private void exitFloatingKeyboard() {
        HudRepository.setOverlayEnabled(this, false);
        stopService(new Intent(this, OverlayService.class));
        OverlayService.running = false;
        refreshStatus();
        Toast.makeText(this, "已退出浮动键盘，悬浮球已关闭", Toast.LENGTH_SHORT).show();
    }

    private void startOverlay(boolean userInitiated) {
        HudRepository.setOverlayEnabled(this, true);
        RootInput.get(this).ensureStarted();
        try {
            Intent service = new Intent(this, OverlayService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(service);
            } else {
                startService(service);
            }
            if (userInitiated) {
                Toast.makeText(this, "HUD 已启动，返回桌面即可使用", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception exception) {
            Toast.makeText(this, "启动失败：" + exception.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void requestOverlayPermission() {
        Toast.makeText(this, "请允许浮动键盘显示在其他应用上层", Toast.LENGTH_LONG).show();
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception exception) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (Exception ignored) {
                // Device without an overlay settings screen.
            }
        }
    }

    /** Open/close the floating controls; the settings orb is kept. */
    private void toggleView() {
        if (!OverlayService.running) {
            startOverlay(true);
            return;
        }
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction(OverlayService.ACTION_TOGGLE_VIEW);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception exception) {
            Toast.makeText(this, "无法切换视图：" + exception.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openInlineEditor() {
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission();
            return;
        }
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction(OverlayService.ACTION_OPEN_EDITOR);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception exception) {
            Toast.makeText(this, "无法打开布局编辑器：" + exception.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openTransfer(String mode) {
        Intent intent = new Intent(this, TransferActivity.class);
        intent.putExtra(OverlayService.EXTRA_TRANSFER_MODE, mode);
        startActivity(intent);
    }

    private void showSuDialog() {
        EditText input = new EditText(this);
        input.setText(HudRepository.getSuCommand(this));
        input.setHint("su");
        input.setSingleLine(true);
        input.setTextSize(14);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(0xFF6F6B7A);
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        input.setBackground(Ui.rounded(this, 10, Ui.SURFACE_HIGH, 1, 0x33FFFFFF));

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(dp(20), dp(8), dp(20), 0);
        wrapper.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("自定义 su")
                .setMessage("填写 su 命令或绝对路径，例如 su、/system/xbin/su。HUD 用它启动 root 注入进程。")
                .setView(wrapper)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存并重连", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) {
                        value = "su";
                    }
                    if (value.contains("\n") || value.contains("\r")) {
                        Toast.makeText(this, "不能包含换行", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    HudRepository.setSuCommand(this, value);
                    RootInput.get(this).restart(value);
                    dialog.dismiss();
                    Toast.makeText(this, "已保存 su，正在重新连接 Root",
                            Toast.LENGTH_SHORT).show();
                }));
        dialog.show();
    }

    private int dp(int value) {
        return Ui.dp(this, value);
    }
}
