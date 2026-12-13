package com.kdjcp.floatingkeyboard;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Foreground overlay host. One full-screen non-touchable stage plus one small
 * touchable window per control keeps empty HUD areas touch-through, so the
 * phone remains usable underneath the floating keyboard.
 */
public final class OverlayService extends Service {
    public static volatile boolean running = false;
    /** The live service instance, used to poke the running HUD. */
    private static volatile OverlayService instance;
    public static final String ACTION_STOP = "com.kdjcp.floatingkeyboard.STOP";
    public static final String ACTION_REFRESH = "com.kdjcp.floatingkeyboard.REFRESH";
    public static final String ACTION_OPEN_EDITOR = "com.kdjcp.floatingkeyboard.OPEN_EDITOR";
    public static final String ACTION_TOGGLE_VIEW = "com.kdjcp.floatingkeyboard.TOGGLE_VIEW";
    public static final String EXTRA_TRANSFER_MODE = "transfer_mode";
    public static final String TRANSFER_EXPORT = "export";
    public static final String TRANSFER_IMPORT = "import";

    private static final String CHANNEL_ID = "floating_keyboard_hud";
    private static final int NOTIFICATION_ID = 1001;

    private WindowManager windowManager;
    private final List<View> attachedViews = new ArrayList<>();
    private View stageView;
    private View ballView;
    private WindowManager.LayoutParams ballParams;
    private HudSettingsDialog settingsDialog;
    private AnlandHudLive liveHud;
    private AnlandHudEditorOverlay editorOverlay;
    private boolean suppressed;
    /** "打开/关闭视图": hides the HUD controls but keeps the settings orb. */
    private static volatile boolean sControlsHidden;

    private boolean controlsHidden = sControlsHidden;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) {
                return;
            }
            if (HudRepository.ACTION_LAYOUT_CHANGED.equals(intent.getAction())) {
                if (!suppressed && editorOverlay == null) {
                    showAll();
                } else {
                    // Edited inside the overlay editor: the windows stay as they
                    // are, only the per-key hold settings need to be re-applied.
                    onLayoutEdited();
                }
            } else if (HudRepository.ACTION_UI_VISIBILITY.equals(intent.getAction())) {
                setSuppressed(!intent.getBooleanExtra(HudRepository.EXTRA_VISIBLE, true));
            } else if (HudRepository.ACTION_BALL_SIZE_CHANGED.equals(intent.getAction())) {
                updateBallSize(HudRepository.getBallScale(OverlayService.this));
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        running = true;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createNotificationChannel();
        startForegroundSafely();
        registerOverlayReceiver();
        RootInput.get(this).ensureStarted();
        liveHud = new AnlandHudLive(this, windowManager, this::openSettingsFromHud);
        // onStartCommand renders: it knows whether the user left the view
        // closed, in which case only the orb comes back.
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "需要悬浮窗权限才能显示浮动键盘", Toast.LENGTH_LONG).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        // Re-create windows removed behind our back (the system can drop
        // overlay windows when the permission or display changes).
        showAll();
        if (intent != null && ACTION_REFRESH.equals(intent.getAction())) {
            return START_STICKY;
        }
        if (intent != null && ACTION_TOGGLE_VIEW.equals(intent.getAction())) {
            controlsHidden = !controlsHidden;
            sControlsHidden = controlsHidden;
            renderWindows();
            Toast.makeText(this, controlsHidden ? "已关闭浮动键盘视图，悬浮球保留" : "已打开浮动键盘视图",
                    Toast.LENGTH_SHORT).show();
            return START_STICKY;
        }
        if (intent != null && ACTION_OPEN_EDITOR.equals(intent.getAction())) {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "需要悬浮窗权限才能编辑布局", Toast.LENGTH_LONG).show();
                return START_STICKY;
            }
            openInlineEditor();
            return START_STICKY;
        }
        return START_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("保持浮动 HUD 在后台运行");
            channel.setShowBadge(false);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void startForegroundSafely() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent contentIntent = PendingIntent.getActivity(this, 10, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stopIntent = new Intent(this, OverlayService.class).setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(this, 11, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        Notification notification = builder
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(getString(R.string.notification_text))
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setShowWhen(false)
                .addAction(0, "停止", stopPending)
                .build();

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void registerOverlayReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(HudRepository.ACTION_LAYOUT_CHANGED);
        filter.addAction(HudRepository.ACTION_UI_VISIBILITY);
        filter.addAction(HudRepository.ACTION_BALL_SIZE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    private void setSuppressed(boolean value) {
        if (suppressed == value) {
            return;
        }
        suppressed = value;
        if (suppressed) {
            removeAllWindows();
        } else {
            showAll();
        }
    }

    private void showAll() {
        renderWindows();
    }

    /** Rebuild the overlay windows for the current hidden/shown state. */
    private void renderWindows() {
        if (suppressed || editorOverlay != null) return;
        removeAllWindows();
        addStageWindow();
        if (!controlsHidden) {
            if (liveHud == null) {
                liveHud = new AnlandHudLive(this, windowManager, this::openSettingsFromHud);
            }
            liveHud.show();
        }
        addSettingsBall();
    }

    public static OverlayService current() {
        return running ? instance : null;
    }

    /** Editor closed: re-apply per-key hold settings on the live widgets. */
    public void onLayoutEdited() {
        if (liveHud != null) {
            liveHud.refreshHoldSettings();
        }
    }


    public boolean isControlsHidden() {
        return controlsHidden;
    }

    /** Toggle the HUD controls; the orb and the service keep running. */
    public void setControlsHidden(boolean hidden) {
        if (controlsHidden == hidden) return;
        controlsHidden = hidden;
        sControlsHidden = hidden;
        showAll();
        Toast.makeText(this, hidden ? "已关闭浮动键盘视图，悬浮球保留" : "已打开浮动键盘视图",
                Toast.LENGTH_SHORT).show();
    }

    /** "退出": stop the service, close the orb, and leave the HUD off. */
    public void exitFloatingKeyboard() {
        exitFloatingKeyboard(this);
    }

    /** Stops the HUD for good: no orb, and the main page will not auto-start it. */
    public static void exitFloatingKeyboard(Context context) {
        HudRepository.setOverlayEnabled(context, false);
        sControlsHidden = false;
        running = false;
        context.stopService(new Intent(context, OverlayService.class));
    }

    private void addStageWindow() {
        stageView = new View(this);
        stageView.setBackgroundColor(Color.TRANSPARENT);
        WindowManager.LayoutParams params = baseParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT);
        params.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        params.setTitle("FloatingKeyboardStage");
        try {
            windowManager.addView(stageView, params);
            attachedViews.add(stageView);
        } catch (Exception exception) {
            stageView = null;
        }
    }

    private void addButtonWindow(HudButton model) {
        final HudControlView view = new HudControlView(this, model);
        int width = Ui.dp(this, model.widthDp);
        int height = Ui.dp(this, model.heightDp);
        WindowManager.LayoutParams params = baseParams(width, height);
        params.x = Math.round(model.posXPercent * Ui.screenWidth(this) - width / 2f);
        params.y = Math.round(model.posYPercent * Ui.screenHeight(this) - height / 2f);
        clampToScreen(params, width, height);
        params.setTitle("FloatingKey:" + model.label);

        final boolean[] sentDown = {false};
        final boolean[] canceled = {false};
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    canceled[0] = false;
                    view.setPressedState(true);
                    if (model.hapticEnabled) {
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                    }
                    if (model.action != null && (HudAction.TYPE_KEY.equals(model.action.type)
                            || HudAction.TYPE_COMBO.equals(model.action.type))) {
                        RootInput.get(this).injectCombo(model.action.pressCodes(), true);
                        sentDown[0] = true;
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float x = event.getRawX();
                    float y = event.getRawY();
                    int[] location = new int[2];
                    view.getLocationOnScreen(location);
                    boolean inside = x >= location[0] - Ui.dp(this, 16)
                            && x <= location[0] + view.getWidth() + Ui.dp(this, 16)
                            && y >= location[1] - Ui.dp(this, 16)
                            && y <= location[1] + view.getHeight() + Ui.dp(this, 16);
                    if (!inside) {
                        canceled[0] = true;
                        view.setPressedState(false);
                        releaseKey(model, sentDown);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    view.setPressedState(false);
                    releaseKey(model, sentDown);
                    if (!canceled[0] && model.action != null
                            && HudAction.TYPE_COMMAND.equals(model.action.type)) {
                        RootInput.get(this).runRootCommand(model.action.command);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    canceled[0] = true;
                    view.setPressedState(false);
                    releaseKey(model, sentDown);
                    return true;
                default:
                    return false;
            }
        });

        try {
            windowManager.addView(view, params);
            attachedViews.add(view);
        } catch (Exception exception) {
            Toast.makeText(this, "无法添加控件 " + model.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void releaseKey(HudButton model, boolean[] sentDown) {
        if (!sentDown[0] || model.action == null) {
            return;
        }
        sentDown[0] = false;
        if (HudAction.TYPE_KEY.equals(model.action.type)
                || HudAction.TYPE_COMBO.equals(model.action.type)) {
            RootInput.get(this).injectCombo(model.action.pressCodes(), false);
        }
    }

    private void addSettingsBall() {
        final FloatingBallView ball = new FloatingBallView(this);
        ball.setContentDescription("设置");
        float scale = HudRepository.getBallScale(this);
        int size = Math.max(1, Math.round(Ui.dp(this, 58) * scale));
        final WindowManager.LayoutParams params = baseParams(size, size);
        params.x = Math.round(HudRepository.getBallX(this) * Ui.screenWidth(this) - size / 2f);
        params.y = Math.round(HudRepository.getBallY(this) * Ui.screenHeight(this) - size / 2f);
        clampToScreen(params, size, size);
        params.setTitle("FloatingKeyboardSettings");

        final float[] downRaw = new float[2];
        final int[] downPos = new int[2];
        final boolean[] dragging = {false};
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        ball.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRaw[0] = event.getRawX();
                    downRaw[1] = event.getRawY();
                    downPos[0] = params.x;
                    downPos[1] = params.y;
                    dragging[0] = false;
                    ball.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80).start();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - downRaw[0];
                    float dy = event.getRawY() - downRaw[1];
                    if (!dragging[0] && Math.hypot(dx, dy) > touchSlop) {
                        dragging[0] = true;
                        ball.setDragging(true);
                    }
                    if (dragging[0]) {
                        params.x = downPos[0] + Math.round(dx);
                        params.y = downPos[1] + Math.round(dy);
                        clampToScreen(params, params.width, params.height);
                        try {
                            windowManager.updateViewLayout(ball, params);
                        } catch (Exception ignored) {
                            // Window was removed while the finger was down.
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    ball.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                    ball.setDragging(false);
                    if (dragging[0]) {
                        saveBallCenter(params);
                    } else {
                        openSettingsDialog();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    ball.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                    ball.setDragging(false);
                    if (dragging[0]) {
                        saveBallCenter(params);
                    }
                    return true;
                default:
                    return false;
            }
        });

        try {
            windowManager.addView(ball, params);
            attachedViews.add(ball);
            ballView = ball;
            ballParams = params;
        } catch (Exception exception) {
            ballView = null;
            ballParams = null;
            Toast.makeText(this, "无法添加设置悬浮球", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveBallCenter(WindowManager.LayoutParams params) {
        HudRepository.saveBallPosition(this,
                (params.x + params.width / 2f) / Math.max(1f, Ui.screenWidth(this)),
                (params.y + params.height / 2f) / Math.max(1f, Ui.screenHeight(this)));
    }

    private void updateBallSize(float scale) {
        if (ballView == null || ballParams == null) {
            return;
        }
        int newSize = Math.max(1, Math.round(Ui.dp(this, 58) * scale));
        if (ballParams.width == newSize && ballParams.height == newSize) {
            return;
        }
        int centerX = ballParams.x + ballParams.width / 2;
        int centerY = ballParams.y + ballParams.height / 2;
        ballParams.width = newSize;
        ballParams.height = newSize;
        ballParams.x = centerX - newSize / 2;
        ballParams.y = centerY - newSize / 2;
        clampToScreen(ballParams, newSize, newSize);
        try {
            windowManager.updateViewLayout(ballView, ballParams);
        } catch (Exception ignored) {
            // Removed already.
        }
    }

    private void openSettingsDialog() {
        if (settingsDialog != null && settingsDialog.isShowing()) {
            return;
        }
        settingsDialog = new HudSettingsDialog(this, new HudSettingsDialog.Listener() {
            @Override
            public void onEditLayout() {
                settingsDialog = null;
                openInlineEditor();
            }

            @Override
            public void onExportLayout() {
                settingsDialog = null;
                launchTransfer(TRANSFER_EXPORT);
            }

            @Override
            public void onImportLayout() {
                settingsDialog = null;
                launchTransfer(TRANSFER_IMPORT);
            }

            @Override
            public void onSuChanged(String su) {
                settingsDialog = null;
                RootInput.get(OverlayService.this).restart(su);
            }

            @Override
            public void onBallSizeChanged(float scale) {
                updateBallSize(scale);
            }

            @Override
            public void onToggleView() {
                settingsDialog = null;
                setControlsHidden(!controlsHidden);
            }

            @Override
            public boolean isViewHidden() {
                return controlsHidden;
            }

            @Override
            public void onExit() {
                settingsDialog = null;
                Toast.makeText(OverlayService.this, "已退出浮动键盘", Toast.LENGTH_SHORT).show();
                exitFloatingKeyboard();
            }
        });
        settingsDialog.setOnDismiss(() -> settingsDialog = null);
        settingsDialog.show();
    }

    private void openInlineEditor() {
        if (editorOverlay != null) {
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "需要悬浮窗权限才能编辑布局", Toast.LENGTH_LONG).show();
            return;
        }
        if (settingsDialog != null) {
            settingsDialog.dismiss();
            settingsDialog = null;
        }
        if (liveHud != null) {
            liveHud.hide();
        }
        removeAllWindows();
        final AnlandHudEditorOverlay editor = new AnlandHudEditorOverlay(
                this, windowManager, () -> {
                    editorOverlay = null;
                    showAll();
                });
        editorOverlay = editor;
        try {
            editor.show();
        } catch (Exception exception) {
            editorOverlay = null;
            try {
                editor.dismiss(false);
            } catch (Exception ignored) {
                // Not attached.
            }
            showAll();
            Toast.makeText(this, "无法打开布局编辑器：" + exception.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openSettingsFromHud() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception ignored) {
            // Settings remains reachable through the notification.
        }
    }

    private void launchTransfer(String mode) {
        Intent intent = new Intent(this, TransferActivity.class);
        intent.putExtra(EXTRA_TRANSFER_MODE, mode);
        launchScreen(intent);
    }

    private void launchScreen(Intent intent) {
        setSuppressed(true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception exception) {
            setSuppressed(false);
            Toast.makeText(this, "无法打开界面：" + exception.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private WindowManager.LayoutParams baseParams(int width, int height) {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width, height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.windowAnimations = 0;
        return params;
    }

    private void clampToScreen(WindowManager.LayoutParams params, int width, int height) {
        int screenWidth = Ui.screenWidth(this);
        int screenHeight = Ui.screenHeight(this);
        params.x = Math.max(0, Math.min(params.x, Math.max(0, screenWidth - width)));
        params.y = Math.max(0, Math.min(params.y, Math.max(0, screenHeight - height)));
    }

    private void removeAllWindows() {
        if (liveHud != null) {
            liveHud.hide();
        }
        if (ballView != null) {
            safeRemove(ballView);
            ballView = null;
        }
        ballParams = null;
        for (int i = attachedViews.size() - 1; i >= 0; i--) {
            safeRemove(attachedViews.get(i));
        }
        attachedViews.clear();
        stageView = null;
    }

    private void safeRemove(View view) {
        try {
            windowManager.removeViewImmediate(view);
        } catch (Exception ignored) {
            // Already detached by the system.
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (editorOverlay != null) {
            editorOverlay.onConfigurationChanged(newConfig);
        } else if (!suppressed) {
            if (liveHud != null) {
                liveHud.onConfigurationChanged();
            }
            showAll();
        }
    }

    @Override
    public void onDestroy() {
        try {
            unregisterReceiver(receiver);
        } catch (Exception ignored) {
            // Not registered.
        }
        if (settingsDialog != null) {
            settingsDialog.dismiss();
            settingsDialog = null;
        }
        if (editorOverlay != null) {
            editorOverlay.dismiss(false);
            editorOverlay = null;
        }
        removeAllWindows();
        RootInput.get(this).shutdown();
        running = false;
        if (instance == this) {
            instance = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
