package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * In-place HUD editor rendered as a single full-screen overlay window.
 *
 * <p>The window is deliberately focusable and touchable and does not use
 * FLAG_NOT_TOUCH_MODAL, so it covers the current app with a semi-transparent
 * scrim while preventing any touch from reaching the app underneath. It never
 * starts an Activity, so editing happens exactly where the orb was tapped.</p>
 */
public final class HudEditorOverlay {
    public interface Listener {
        void onClosed();
    }

    private interface Choice {
        void onChoice(int index);
    }

    private final Context context;
    private final WindowManager windowManager;
    private final Listener listener;
    private final EditorRoot root;
    private EditorCanvas canvas;
    private LinearLayout toolbar;
    private LinearLayout inspector;
    private EditText labelInput;
    private TextView actionButton;
    private TextView widthValue;
    private TextView heightValue;
    private SeekBar widthBar;
    private SeekBar heightBar;
    private TextView titleView;
    private TextView countView;
    private TextView emptyHint;
    private View modal;

    private HudLayout layout;
    private boolean dirty;
    private boolean binding;
    private HudButton selected;
    private HudControlView selectedView;
    private final Map<String, HudControlView> viewsById = new HashMap<>();
    private WindowManager.LayoutParams windowParams;
    private boolean showing;
    private int screenWidth;
    private int screenHeight;

    public HudEditorOverlay(Context context, WindowManager windowManager, Listener listener) {
        this.context = context;
        this.windowManager = windowManager;
        this.listener = listener;
        this.layout = HudRepository.loadLayout(context).copy();
        this.root = new EditorRoot(context);
        this.root.setBackgroundColor(0xB308080C);
        this.root.setFocusableInTouchMode(true);
        this.root.setClickable(true);
        buildUi();
    }

    public void show() {
        if (showing) {
            return;
        }
        screenWidth = Ui.screenWidth(context);
        screenHeight = Ui.screenHeight(context);
        windowParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        windowParams.gravity = Gravity.TOP | Gravity.START;
        windowParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        windowParams.setTitle("FloatingKeyboardEditor");
        windowManager.addView(root, windowParams);
        showing = true;
        root.requestFocus();
        root.post(() -> {
            screenWidth = root.getWidth();
            screenHeight = root.getHeight();
            positionAll();
        });
    }

    public boolean isShowing() {
        return showing;
    }

    public void dismiss() {
        dismiss(true);
    }

    public void dismiss(boolean notifyListener) {
        if (!showing) {
            return;
        }
        hideKeyboard();
        closeModal();
        try {
            windowManager.removeViewImmediate(root);
        } catch (Exception ignored) {
            // Already detached.
        }
        showing = false;
        if (notifyListener) {
            listener.onClosed();
        }
    }

    public void onConfigurationChanged() {
        if (!showing) {
            return;
        }
        root.post(() -> {
            screenWidth = root.getWidth();
            screenHeight = root.getHeight();
            positionAll();
        });
    }

    private void buildUi() {
        root.addView(new GridBackdrop(context), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        canvas = new EditorCanvas(context);
        canvas.setOnSizeChangedListener(this::onCanvasSizeChanged);
        root.addView(canvas, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        emptyHint = Ui.text(context, "画布为空\n点击顶部「添加」放置第一个浮动控件", 14,
                Ui.TEXT_MUTED, false);
        emptyHint.setGravity(Gravity.CENTER);
        emptyHint.setLineSpacing(dp(5), 1f);
        root.addView(emptyHint, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        TextView hint = Ui.text(context, "点击松手编辑属性 · 拖动只移动位置 · 背景已锁定", 10,
                0xFF777384, false);
        hint.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(28), Gravity.BOTTOM);
        hintParams.bottomMargin = dp(4);
        root.addView(hint, hintParams);

        toolbar = buildToolbar();
        FrameLayout.LayoutParams toolbarParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        toolbarParams.leftMargin = dp(12);
        toolbarParams.rightMargin = dp(12);
        toolbarParams.topMargin = dp(26);
        root.addView(toolbar, toolbarParams);

        inspector = buildInspector();
        inspector.setVisibility(View.GONE);
        FrameLayout.LayoutParams inspectorParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        inspectorParams.leftMargin = dp(12);
        inspectorParams.rightMargin = dp(12);
        inspectorParams.bottomMargin = dp(34);
        root.addView(inspector, inspectorParams);

        rebuildCanvas();
    }

    private LinearLayout buildToolbar() {
        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(dp(14), dp(12), dp(14), dp(12));
        bar.setBackground(Ui.rounded(context, 18, 0xF217171F, 1, 0x33FFFFFF));
        bar.setElevation(dp(12));

        LinearLayout first = new LinearLayout(context);
        first.setOrientation(LinearLayout.HORIZONTAL);
        first.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(context);
        titles.setOrientation(LinearLayout.VERTICAL);
        titleView = Ui.text(context, "编辑浮动控件布局", 16, Ui.TEXT, true);
        TextView subtitle = Ui.text(context, "原地编辑 · 背景不可操作", 10,
                Ui.TEXT_MUTED, false);
        titles.addView(titleView);
        titles.addView(subtitle);
        first.addView(titles, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView exit = Ui.toolbarButton(context, "退出");
        exit.setOnClickListener(v -> requestExit());
        first.addView(exit);
        bar.addView(first);

        LinearLayout second = new LinearLayout(context);
        second.setOrientation(LinearLayout.HORIZONTAL);
        second.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams secondParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        secondParams.topMargin = dp(10);

        TextView save = Ui.toolbarButton(context, "保存");
        save.setTextColor(0xFF14141A);
        save.setBackground(Ui.ripple(context, 10, Ui.ACCENT, 0x66FFFFFF, 0, 0));
        save.setOnClickListener(v -> saveLayout());
        second.addView(save);

        TextView add = Ui.toolbarButton(context, "添加");
        add.setOnClickListener(v -> showAddSheet());
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        addParams.leftMargin = dp(6);
        second.addView(add, addParams);

        TextView layoutButton = Ui.toolbarButton(context, "布局");
        layoutButton.setOnClickListener(v -> showLayoutSheet());
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        layoutParams.leftMargin = dp(6);
        second.addView(layoutButton, layoutParams);

        countView = Ui.text(context, "", 10, Ui.TEXT_MUTED, false);
        countView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        second.addView(countView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(second, secondParams);
        return bar;
    }

    private LinearLayout buildInspector() {
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        panel.setBackground(Ui.rounded(context, 18, 0xFA15151D, 1, 0x3DC7BFFF));
        panel.setElevation(dp(16));
        panel.setClickable(true);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(context, "控件属性", 14, Ui.ACCENT, true);
        header.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView close = Ui.text(context, "×", 22, Ui.TEXT_MUTED, false);
        close.setGravity(Gravity.CENTER);
        close.setBackground(Ui.ripple(context, 12, 0x00000000, 0x26FFFFFF, 0, 0));
        close.setOnClickListener(v -> hideInspector());
        header.addView(close, new LinearLayout.LayoutParams(dp(34), dp(34)));
        panel.addView(header);

        LinearLayout inputs = new LinearLayout(context);
        inputs.setOrientation(LinearLayout.HORIZONTAL);
        inputs.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams inputRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        inputRowParams.topMargin = dp(9);

        labelInput = new EditText(context);
        labelInput.setSingleLine(true);
        labelInput.setTextSize(13);
        labelInput.setTextColor(Ui.TEXT);
        labelInput.setHintTextColor(0xFF6F6B7A);
        labelInput.setHint("控件标签");
        labelInput.setInputType(InputType.TYPE_CLASS_TEXT);
        labelInput.setPadding(dp(11), 0, dp(11), 0);
        labelInput.setBackground(Ui.rounded(context, 10, Ui.SURFACE_HIGH, 1, 0x22FFFFFF));
        labelInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (binding || selected == null) {
                    return;
                }
                selected.label = s.toString().trim();
                if (selectedView != null) {
                    selectedView.invalidate();
                }
                markDirty();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        inputs.addView(labelInput, new LinearLayout.LayoutParams(0, dp(42), 1f));

        actionButton = Ui.text(context, "动作：无", 11, Ui.TEXT, true);
        actionButton.setGravity(Gravity.CENTER);
        actionButton.setSingleLine(true);
        actionButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
        actionButton.setPadding(dp(10), 0, dp(10), 0);
        actionButton.setBackground(Ui.ripple(context, 10, 0x1FC7BFFF, 0x33C7BFFF, 1, 0x33C7BFFF));
        actionButton.setOnClickListener(v -> showActionPicker());
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0, dp(42), 1.25f);
        actionParams.leftMargin = dp(7);
        inputs.addView(actionButton, actionParams);
        panel.addView(inputs, inputRowParams);

        LinearLayout widthRow = new LinearLayout(context);
        widthRow.setOrientation(LinearLayout.HORIZONTAL);
        widthRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams widthRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        widthRowParams.topMargin = dp(7);
        widthValue = Ui.text(context, "宽度 64dp", 10, Ui.TEXT_MUTED, false);
        widthValue.setWidth(dp(86));
        widthBar = new SeekBar(context);
        widthBar.setMax(140);
        widthBar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        widthBar.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        widthBar.setProgressBackgroundTintList(ColorStateList.valueOf(0x33FFFFFF));
        widthBar.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (binding || selected == null) {
                    return;
                }
                selected.widthDp = 40 + progress;
                widthValue.setText("宽度 " + selected.widthDp + "dp");
                updateSelectedGeometry();
                markDirty();
            }
        });
        widthRow.addView(widthValue);
        widthRow.addView(widthBar, new LinearLayout.LayoutParams(0, dp(34), 1f));
        panel.addView(widthRow, widthRowParams);

        LinearLayout heightRow = new LinearLayout(context);
        heightRow.setOrientation(LinearLayout.HORIZONTAL);
        heightRow.setGravity(Gravity.CENTER_VERTICAL);
        heightValue = Ui.text(context, "高度 48dp", 10, Ui.TEXT_MUTED, false);
        heightValue.setWidth(dp(86));
        heightBar = new SeekBar(context);
        heightBar.setMax(90);
        heightBar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        heightBar.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        heightBar.setProgressBackgroundTintList(ColorStateList.valueOf(0x33FFFFFF));
        heightBar.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (binding || selected == null) {
                    return;
                }
                selected.heightDp = 30 + progress;
                heightValue.setText("高度 " + selected.heightDp + "dp");
                updateSelectedGeometry();
                markDirty();
            }
        });
        heightRow.addView(heightValue);
        heightRow.addView(heightBar, new LinearLayout.LayoutParams(0, dp(34), 1f));
        panel.addView(heightRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(8);

        TextView duplicate = Ui.text(context, "复制", 11, Ui.TEXT, true);
        duplicate.setGravity(Gravity.CENTER);
        duplicate.setPadding(dp(14), dp(9), dp(14), dp(9));
        duplicate.setBackground(Ui.ripple(context, 9, Ui.SURFACE_HIGH, 0x33FFFFFF, 1, 0x22FFFFFF));
        duplicate.setOnClickListener(v -> duplicateSelected());
        actions.addView(duplicate);

        TextView delete = Ui.text(context, "删除", 11, Ui.DANGER, true);
        delete.setGravity(Gravity.CENTER);
        delete.setPadding(dp(14), dp(9), dp(14), dp(9));
        delete.setBackground(Ui.ripple(context, 9, 0x1FF38BA8, 0x33F38BA8, 1, 0x33F38BA8));
        delete.setOnClickListener(v -> confirmDelete());
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        deleteParams.leftMargin = dp(6);
        actions.addView(delete, deleteParams);

        TextView done = Ui.text(context, "完成", 11, 0xFF14141A, true);
        done.setGravity(Gravity.CENTER);
        done.setPadding(dp(16), dp(9), dp(16), dp(9));
        done.setBackground(Ui.ripple(context, 9, Ui.ACCENT, 0x55FFFFFF, 0, 0));
        done.setOnClickListener(v -> hideInspector());
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        doneParams.leftMargin = dp(6);
        actions.addView(done, doneParams);
        panel.addView(actions, actionsParams);
        return panel;
    }

    private void rebuildCanvas() {
        canvas.removeAllViews();
        viewsById.clear();
        for (HudButton button : layout.buttons) {
            addControlView(button);
        }
        updateCounts();
        positionAll();
    }

    private void addControlView(HudButton model) {
        HudControlView view = new HudControlView(context, model);
        view.setTag(model);
        view.setLayoutParams(new FrameLayout.LayoutParams(dp(model.widthDp), dp(model.heightDp)));
        view.setOnTouchListener(new ControlTouch(model, view));
        canvas.addView(view);
        viewsById.put(model.id, view);
    }

    private void onCanvasSizeChanged() {
        screenWidth = canvas.getWidth();
        screenHeight = canvas.getHeight();
        positionAll();
    }

    private void positionAll() {
        if (canvas == null || canvas.getWidth() == 0 || canvas.getHeight() == 0) {
            return;
        }
        for (int i = 0; i < canvas.getChildCount(); i++) {
            View child = canvas.getChildAt(i);
            if (child instanceof HudControlView) {
                HudControlView view = (HudControlView) child;
                positionView(view, view.getModel());
            }
        }
    }

    private void positionView(HudControlView view, HudButton model) {
        if (canvas.getWidth() == 0 || canvas.getHeight() == 0) {
            return;
        }
        int width = dp(model.widthDp);
        int height = dp(model.heightDp);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        if (params == null) {
            params = new FrameLayout.LayoutParams(width, height);
        }
        params.width = width;
        params.height = height;
        params.leftMargin = Math.max(0, Math.min(
                Math.round(model.posXPercent * canvas.getWidth() - width / 2f),
                Math.max(0, canvas.getWidth() - width)));
        params.topMargin = Math.max(0, Math.min(
                Math.round(model.posYPercent * canvas.getHeight() - height / 2f),
                Math.max(0, canvas.getHeight() - height)));
        view.setLayoutParams(params);
    }

    private void updateSelectedGeometry() {
        if (selected == null || selectedView == null) {
            return;
        }
        positionView(selectedView, selected);
        selectedView.invalidate();
    }

    private void select(HudButton model, HudControlView view) {
        for (HudControlView child : viewsById.values()) {
            child.setSelected(child == view);
        }
        selected = model;
        selectedView = view;
        bindInspector();
        inspector.setVisibility(View.VISIBLE);
        view.bringToFront();
    }

    private void clearSelection() {
        for (HudControlView child : viewsById.values()) {
            child.setSelected(false);
        }
        selected = null;
        selectedView = null;
        if (inspector != null) {
            inspector.setVisibility(View.GONE);
        }
        hideKeyboard();
    }

    private void hideInspector() {
        clearSelection();
    }

    private void bindInspector() {
        binding = true;
        labelInput.setText(selected == null ? "" : selected.label);
        labelInput.setSelection(labelInput.getText().length());
        actionButton.setText("动作：" + (selected == null ? "无" : selected.actionDescription()));
        int width = selected == null ? 64 : selected.widthDp;
        int height = selected == null ? 48 : selected.heightDp;
        widthBar.setProgress(Math.max(0, width - 40));
        heightBar.setProgress(Math.max(0, height - 30));
        widthValue.setText("宽度 " + width + "dp");
        heightValue.setText("高度 " + height + "dp");
        binding = false;
    }

    private void showAddSheet() {
        final List<KeyCatalog.Entry> entries = KeyCatalog.entries();
        String[] labels = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            labels[i] = entries.get(i).label;
        }
        showChoiceSheet("添加浮动控件", labels, which -> {
            KeyCatalog.Entry entry = entries.get(which);
            HudButton button = new HudButton(entry.shortLabel, HudAction.key(entry.code),
                    0.5f, 0.45f);
            button.widthDp = 62;
            button.heightDp = 48;
            layout.buttons.add(button);
            addControlView(button);
            updateCounts();
            positionAll();
            HudControlView view = viewsById.get(button.id);
            if (view != null) {
                select(button, view);
            }
            markDirty();
        });
    }

    private void showActionPicker() {
        if (selected == null) {
            return;
        }
        final List<KeyCatalog.Entry> entries = KeyCatalog.entries();
        String[] labels = new String[entries.size() + 2];
        for (int i = 0; i < entries.size(); i++) {
            labels[i] = entries.get(i).label;
        }
        labels[entries.size()] = "自定义 Shell 命令（root）";
        labels[entries.size() + 1] = "清除动作";
        showChoiceSheet("选择按键或动作", labels, which -> {
            if (which < entries.size()) {
                selected.action = HudAction.key(entries.get(which).code);
                actionChanged();
            } else if (which == entries.size()) {
                showCommandSheet();
            } else {
                selected.action = HudAction.none();
                actionChanged();
            }
        });
    }

    private void showCommandSheet() {
        closeModal();
        FrameLayout scrim = new FrameLayout(context);
        scrim.setBackgroundColor(0xB3000000);
        scrim.setClickable(true);
        scrim.setOnClickListener(v -> closeModal());

        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(16), dp(18), dp(14));
        panel.setBackground(Ui.rounded(context, 18, 0xFF15151D, 1, 0x3DC7BFFF));
        panel.setClickable(true);
        panel.setOnClickListener(v -> {
        });

        TextView title = Ui.text(context, "Shell 命令（root）", 15, Ui.TEXT, true);
        panel.addView(title);
        TextView hint = Ui.text(context,
                "命令会以 root 身份执行，请只运行可信内容。", 10, Ui.TEXT_MUTED, false);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(4);
        panel.addView(hint, hintParams);

        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setText(selected != null && selected.action != null ? selected.action.command : "");
        input.setHint("例如：input keyevent 3");
        input.setTextSize(13);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(0xFF6F6B7A);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setPadding(dp(12), dp(9), dp(12), dp(9));
        input.setBackground(Ui.rounded(context, 10, Ui.SURFACE_HIGH, 1, 0x33FFFFFF));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        inputParams.topMargin = dp(12);
        panel.addView(input, inputParams);

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(12);
        TextView cancel = Ui.text(context, "取消", 12, Ui.TEXT_MUTED, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(14), dp(9), dp(14), dp(9));
        cancel.setOnClickListener(v -> closeModal());
        actions.addView(cancel);
        TextView apply = Ui.text(context, "应用", 12, 0xFF14141A, true);
        apply.setGravity(Gravity.CENTER);
        apply.setPadding(dp(16), dp(9), dp(16), dp(9));
        apply.setBackground(Ui.ripple(context, 9, Ui.ACCENT, 0x55FFFFFF, 0, 0));
        apply.setOnClickListener(v -> {
            if (selected != null) {
                selected.action = HudAction.command(input.getText().toString());
                actionChanged();
            }
            closeModal();
        });
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        applyParams.leftMargin = dp(6);
        actions.addView(apply, applyParams);
        panel.addView(actions, actionsParams);

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        panelParams.leftMargin = dp(24);
        panelParams.rightMargin = dp(24);
        scrim.addView(panel, panelParams);
        root.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        modal = scrim;
        input.requestFocus();
        root.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) context.getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 160);
    }

    private void actionChanged() {
        if (selected == null) {
            return;
        }
        actionButton.setText("动作：" + selected.actionDescription());
        if (selectedView != null) {
            selectedView.invalidate();
        }
        markDirty();
    }

    private void duplicateSelected() {
        if (selected == null) {
            return;
        }
        HudButton duplicate = selected.copy();
        duplicate.posXPercent = HudButton.clamp(selected.posXPercent + 0.035, 0.02f, 0.98f);
        duplicate.posYPercent = HudButton.clamp(selected.posYPercent + 0.035, 0.02f, 0.98f);
        layout.buttons.add(duplicate);
        addControlView(duplicate);
        updateCounts();
        positionAll();
        HudControlView view = viewsById.get(duplicate.id);
        if (view != null) {
            select(duplicate, view);
        }
        markDirty();
    }

    private void confirmDelete() {
        if (selected == null) {
            return;
        }
        showChoiceSheet("删除控件", new String[]{"删除", "取消"}, which -> {
            if (which != 0 || selected == null) {
                return;
            }
            HudButton target = selected;
            layout.buttons.remove(target);
            HudControlView view = viewsById.remove(target.id);
            if (view != null) {
                canvas.removeView(view);
            }
            hideInspector();
            updateCounts();
            markDirty();
        });
    }

    private void showLayoutSheet() {
        showChoiceSheet("布局", new String[]{"恢复默认快捷键布局", "清空当前画布", "取消"}, which -> {
            if (which == 0) {
                layout = HudLayout.defaultLayout();
                hideInspector();
                rebuildCanvas();
                markDirty();
            } else if (which == 1) {
                layout = new HudLayout();
                hideInspector();
                rebuildCanvas();
                markDirty();
            }
        });
    }

    private void saveLayout() {
        if (selected != null && labelInput.getText().toString().trim().isEmpty()) {
            selected.label = selected.actionDescription();
        }
        HudRepository.saveLayout(context, layout);
        dirty = false;
        updateDirtyTitle();
        Toast.makeText(context, "HUD 布局已保存，退出编辑后生效", Toast.LENGTH_SHORT).show();
    }

    private void requestExit() {
        if (!dirty) {
            dismiss();
            return;
        }
        showChoiceSheet("有未保存的布局更改",
                new String[]{"保存并退出", "放弃更改", "取消"}, which -> {
                    if (which == 0) {
                        saveLayout();
                        dismiss();
                    } else if (which == 1) {
                        dismiss();
                    }
                });
    }

    private void showChoiceSheet(String title, String[] items, Choice choice) {
        closeModal();
        FrameLayout scrim = new FrameLayout(context);
        scrim.setBackgroundColor(0x99000000);
        scrim.setClickable(true);
        scrim.setOnClickListener(v -> closeModal());

        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(10));
        panel.setBackground(Ui.rounded(context, 20, 0xFF15151D, 1, 0x33FFFFFF));
        panel.setClickable(true);
        panel.setOnClickListener(v -> {
        });

        TextView heading = Ui.text(context, title, 15, Ui.TEXT, true);
        panel.addView(heading);

        ScrollView scroll = new ScrollView(context);
        scroll.setClipToPadding(false);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        listParams.topMargin = dp(8);
        scroll.addView(list, listParams);
        for (int i = 0; i < items.length; i++) {
            final int index = i;
            TextView row = Ui.text(context, items[i], 13, Ui.TEXT, false);
            row.setPadding(dp(12), dp(11), dp(12), dp(11));
            row.setBackground(Ui.ripple(context, 10, 0x0AFFFFFF, 0x26C7BFFF, 0, 0));
            row.setOnClickListener(v -> {
                closeModal();
                choice.onChoice(index);
            });
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = dp(2);
            list.addView(row, rowParams);
        }
        panel.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView cancel = Ui.text(context, "取消", 12, Ui.TEXT_MUTED, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(12), dp(10), dp(12), dp(10));
        cancel.setBackground(Ui.ripple(context, 10, 0x0FFFFFFF, 0x22FFFFFF, 1, 0x1FFFFFFF));
        cancel.setOnClickListener(v -> closeModal());
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        cancelParams.topMargin = dp(6);
        panel.addView(cancel, cancelParams);

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                Math.min(dp(520), Math.round(screenHeight * 0.72f)),
                Gravity.BOTTOM);
        panelParams.leftMargin = dp(12);
        panelParams.rightMargin = dp(12);
        panelParams.bottomMargin = dp(20);
        scrim.addView(panel, panelParams);
        root.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        modal = scrim;
    }

    private void closeModal() {
        if (modal != null) {
            root.removeView(modal);
            modal = null;
        }
        hideKeyboard();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) context.getSystemService(
                Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(root.getWindowToken(), 0);
        }
    }

    private void markDirty() {
        dirty = true;
        updateDirtyTitle();
    }

    private void updateCounts() {
        updateDirtyTitle();
    }

    private void updateDirtyTitle() {
        if (titleView != null) {
            titleView.setText(dirty ? "编辑浮动控件布局 ·" : "编辑浮动控件布局");
        }
        if (countView != null) {
            countView.setText(layout.buttons.size() + " 个控件" + (dirty ? " · 未保存" : ""));
        }
        if (emptyHint != null) {
            emptyHint.setVisibility(layout.buttons.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private int dp(int value) {
        return Ui.dp(context, value);
    }

    private final class ControlTouch implements View.OnTouchListener {
        private final HudButton model;
        private final HudControlView view;
        private final int touchSlop;
        private float downRawX;
        private float downRawY;
        private float startX;
        private float startY;
        private boolean moved;

        ControlTouch(HudButton model, HudControlView view) {
            this.model = model;
            this.view = view;
            this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        }

        @Override
        public boolean onTouch(View touched, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRawX = event.getRawX();
                    downRawY = event.getRawY();
                    startX = model.posXPercent;
                    startY = model.posYPercent;
                    moved = false;
                    clearSelection();
                    view.setPressedState(true);
                    view.bringToFront();
                    view.getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - downRawX;
                    float dy = event.getRawY() - downRawY;
                    if (!moved && Math.hypot(dx, dy) > touchSlop) {
                        moved = true;
                    }
                    if (moved && canvas.getWidth() > 0 && canvas.getHeight() > 0) {
                        model.posXPercent = HudButton.clamp(
                                startX + dx / canvas.getWidth(), 0.02f, 0.98f);
                        model.posYPercent = HudButton.clamp(
                                startY + dy / canvas.getHeight(), 0.02f, 0.98f);
                        positionView(view, model);
                        markDirty();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    view.setPressedState(false);
                    if (!moved) {
                        select(model, view);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    view.setPressedState(false);
                    return true;
                default:
                    return false;
            }
        }
    }

    private final class EditorRoot extends FrameLayout {
        EditorRoot(Context context) {
            super(context);
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    if (modal != null) {
                        closeModal();
                    } else {
                        requestExit();
                    }
                }
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
    }

    private static final class EditorCanvas extends FrameLayout {
        interface OnSizeChangedListener {
            void onSizeChanged();
        }

        private OnSizeChangedListener listener;

        EditorCanvas(Context context) {
            super(context);
            setClickable(true);
        }

        void setOnSizeChangedListener(OnSizeChangedListener listener) {
            this.listener = listener;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (listener != null) {
                listener.onSizeChanged();
            }
        }
    }

    private static final class GridBackdrop extends View {
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        GridBackdrop(Context context) {
            super(context);
            linePaint.setColor(0x14FFFFFF);
            linePaint.setStrokeWidth(1f);
            textPaint.setColor(0x1FFFFFFF);
            textPaint.setTextSize(context.getResources().getDisplayMetrics().density * 42f);
            textPaint.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                    android.graphics.Typeface.NORMAL));
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float gap = 46f * getResources().getDisplayMetrics().density;
            for (float x = 0; x < getWidth(); x += gap) {
                canvas.drawLine(x, 0, x, getHeight(), linePaint);
            }
            for (float y = 0; y < getHeight(); y += gap) {
                canvas.drawLine(0, y, getWidth(), y, linePaint);
            }
            canvas.drawText("HUD  CANVAS", getWidth() / 2f, getHeight() / 2f, textPaint);
        }
    }

    private abstract static class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }
}
