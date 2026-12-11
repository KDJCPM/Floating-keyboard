package com.kdjcp.floatingkeyboard;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Full-screen layout editor inspired by Anland's floating HUD canvas. */
public final class HudEditorActivity extends android.app.Activity {
    private FrameLayout root;
    private EditorCanvas canvas;
    private TextView titleView;
    private TextView countView;
    private LinearLayout inspector;
    private EditText labelInput;
    private TextView actionButton;
    private TextView widthValue;
    private TextView heightValue;
    private SeekBar widthBar;
    private SeekBar heightBar;
    private TextView emptyHint;

    private HudLayout layout;
    private String savedSnapshot = "";
    private boolean dirty;
    private boolean binding;
    private HudButton selected;
    private HudControlView selectedView;
    private final Map<String, HudControlView> viewsById = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureWindowFlags();
        layout = HudRepository.loadLayout(this).copy();
        if (savedInstanceState != null) {
            String restored = savedInstanceState.getString("editor_layout");
            if (restored != null) {
                try {
                    HudLayout restoredLayout = HudLayout.fromJson(new JSONObject(restored));
                    layout = restoredLayout;
                    dirty = savedInstanceState.getBoolean("editor_dirty", false);
                } catch (Exception ignored) {
                    // Keep the repository layout.
                }
            }
        }
        savedSnapshot = dirty ? "" : layout.toJson().toString();
        setContentView(buildUi());
        rebuildCanvas();
        hideSystemBars();
        sendVisibility(false);
    }

    /**
     * Window flags are safe before the decor view exists. WindowInsetsController
     * is not: on some Android versions PhoneWindow.getInsetsController() NPEs
     * until setContentView() has created the DecorView. Therefore the inset
     * work is deferred to hideSystemBars() below.
     */
    private void configureWindowFlags() {
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
    }

    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().getDecorView().post(() -> {
                WindowInsetsController controller = getWindow().getInsetsController();
                if (controller != null) {
                    controller.hide(WindowInsets.Type.systemBars());
                    controller.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            });
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private View buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF08080C);

        EditorBackground background = new EditorBackground(this);
        root.addView(background, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        canvas = new EditorCanvas(this);
        canvas.setOnSizeChangedListener(this::positionAllViews);
        root.addView(canvas, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        emptyHint = Ui.text(this, "画布为空\n点击顶部「添加」放置第一个浮动控件", 14,
                Ui.TEXT_MUTED, false);
        emptyHint.setGravity(Gravity.CENTER);
        emptyHint.setLineSpacing(dp(5), 1f);
        root.addView(emptyHint, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        TextView hint = Ui.text(this, "拖动移动控件 · 点击控件编辑属性 · 吸附到画布安全区域", 10,
                0xFF777384, false);
        hint.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(28), Gravity.BOTTOM);
        hintParams.bottomMargin = dp(4);
        root.addView(hint, hintParams);

        LinearLayout toolbar = buildToolbar();
        FrameLayout.LayoutParams toolbarParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        toolbarParams.leftMargin = dp(12);
        toolbarParams.rightMargin = dp(12);
        toolbarParams.topMargin = dp(12);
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

        return root;
    }

    private LinearLayout buildToolbar() {
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.VERTICAL);
        toolbar.setPadding(dp(14), dp(12), dp(14), dp(12));
        toolbar.setBackground(Ui.rounded(this, 18, 0xF217171F, 1, 0x33FFFFFF));
        toolbar.setElevation(dp(10));

        LinearLayout first = new LinearLayout(this);
        first.setOrientation(LinearLayout.HORIZONTAL);
        first.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titleView = Ui.text(this, "编辑浮动控件布局", 16, Ui.TEXT, true);
        TextView subtitle = Ui.text(this, "Anland 风格浮动 HUD · 全屏画布", 10,
                Ui.TEXT_MUTED, false);
        titles.addView(titleView);
        titles.addView(subtitle);
        first.addView(titles, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView exit = Ui.toolbarButton(this, "退出");
        exit.setOnClickListener(v -> requestExit());
        first.addView(exit);
        toolbar.addView(first);

        LinearLayout second = new LinearLayout(this);
        second.setOrientation(LinearLayout.HORIZONTAL);
        second.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams secondParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        secondParams.topMargin = dp(10);

        TextView save = Ui.toolbarButton(this, "保存");
        save.setTextColor(0xFF14141A);
        save.setBackground(Ui.ripple(this, 10, Ui.ACCENT, 0x66FFFFFF, 0, 0));
        save.setOnClickListener(v -> saveLayout(false));
        second.addView(save);

        TextView add = Ui.toolbarButton(this, "添加");
        add.setOnClickListener(v -> showAddDialog());
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        addParams.leftMargin = dp(6);
        second.addView(add, addParams);

        TextView layoutMenu = Ui.toolbarButton(this, "布局");
        layoutMenu.setOnClickListener(v -> showLayoutDialog());
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        layoutParams.leftMargin = dp(6);
        second.addView(layoutMenu, layoutParams);

        countView = Ui.text(this, "", 10, Ui.TEXT_MUTED, false);
        countView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        second.addView(countView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        toolbar.addView(second, secondParams);
        return toolbar;
    }

    private LinearLayout buildInspector() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        panel.setBackground(Ui.rounded(this, 18, 0xFA15151D, 1, 0x3DC7BFFF));
        panel.setElevation(dp(16));
        panel.setClickable(true);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, "控件属性", 14, Ui.ACCENT, true);
        header.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView close = Ui.text(this, "×", 22, Ui.TEXT_MUTED, false);
        close.setGravity(Gravity.CENTER);
        close.setBackground(Ui.ripple(this, 12, 0x00000000, 0x26FFFFFF, 0, 0));
        close.setOnClickListener(v -> hideInspector());
        header.addView(close, new LinearLayout.LayoutParams(dp(34), dp(34)));
        panel.addView(header);

        LinearLayout inputs = new LinearLayout(this);
        inputs.setOrientation(LinearLayout.HORIZONTAL);
        inputs.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams inputRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        inputRowParams.topMargin = dp(9);

        labelInput = new EditText(this);
        labelInput.setSingleLine(true);
        labelInput.setTextSize(13);
        labelInput.setTextColor(Ui.TEXT);
        labelInput.setHintTextColor(0xFF6F6B7A);
        labelInput.setHint("控件标签");
        labelInput.setInputType(InputType.TYPE_CLASS_TEXT);
        labelInput.setPadding(dp(11), 0, dp(11), 0);
        labelInput.setBackground(Ui.rounded(this, 10, Ui.SURFACE_HIGH, 1, 0x22FFFFFF));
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

        actionButton = Ui.text(this, "动作：无", 11, Ui.TEXT, true);
        actionButton.setGravity(Gravity.CENTER);
        actionButton.setSingleLine(true);
        actionButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
        actionButton.setPadding(dp(10), 0, dp(10), 0);
        actionButton.setBackground(Ui.ripple(this, 10, 0x1FC7BFFF, 0x33C7BFFF, 1, 0x33C7BFFF));
        actionButton.setOnClickListener(v -> showActionPicker());
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0, dp(42), 1.25f);
        actionParams.leftMargin = dp(7);
        inputs.addView(actionButton, actionParams);
        panel.addView(inputs, inputRowParams);

        LinearLayout widthRow = new LinearLayout(this);
        widthRow.setOrientation(LinearLayout.HORIZONTAL);
        widthRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams widthRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        widthRowParams.topMargin = dp(7);
        widthValue = Ui.text(this, "宽度 64dp", 10, Ui.TEXT_MUTED, false);
        widthValue.setWidth(dp(86));
        widthBar = new SeekBar(this);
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

        LinearLayout heightRow = new LinearLayout(this);
        heightRow.setOrientation(LinearLayout.HORIZONTAL);
        heightRow.setGravity(Gravity.CENTER_VERTICAL);
        heightValue = Ui.text(this, "高度 48dp", 10, Ui.TEXT_MUTED, false);
        heightValue.setWidth(dp(86));
        heightBar = new SeekBar(this);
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
        LinearLayout.LayoutParams heightRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        panel.addView(heightRow, heightRowParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(8);

        TextView duplicate = Ui.text(this, "复制", 11, Ui.TEXT, true);
        duplicate.setGravity(Gravity.CENTER);
        duplicate.setPadding(dp(14), dp(9), dp(14), dp(9));
        duplicate.setBackground(Ui.ripple(this, 9, Ui.SURFACE_HIGH, 0x33FFFFFF, 1, 0x22FFFFFF));
        duplicate.setOnClickListener(v -> duplicateSelected());
        actions.addView(duplicate);

        TextView delete = Ui.text(this, "删除", 11, Ui.DANGER, true);
        delete.setGravity(Gravity.CENTER);
        delete.setPadding(dp(14), dp(9), dp(14), dp(9));
        delete.setBackground(Ui.ripple(this, 9, 0x1FF38BA8, 0x33F38BA8, 1, 0x33F38BA8));
        delete.setOnClickListener(v -> deleteSelected());
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        deleteParams.leftMargin = dp(6);
        actions.addView(delete, deleteParams);

        TextView done = Ui.text(this, "完成", 11, 0xFF14141A, true);
        done.setGravity(Gravity.CENTER);
        done.setPadding(dp(16), dp(9), dp(16), dp(9));
        done.setBackground(Ui.ripple(this, 9, Ui.ACCENT, 0x55FFFFFF, 0, 0));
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
        positionAllViews();
    }

    private void addControlView(HudButton model) {
        HudControlView view = new HudControlView(this, model);
        view.setTag(model);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                dp(model.widthDp), dp(model.heightDp));
        view.setLayoutParams(params);
        view.setOnTouchListener(new ControlDragListener(model, view));
        canvas.addView(view);
        viewsById.put(model.id, view);
    }

    private void positionAllViews() {
        if (canvas == null || canvas.getWidth() == 0 || canvas.getHeight() == 0) {
            return;
        }
        for (int i = 0; i < canvas.getChildCount(); i++) {
            View child = canvas.getChildAt(i);
            if (!(child instanceof HudControlView)) {
                continue;
            }
            HudControlView view = (HudControlView) child;
            positionView(view, view.getModel());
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

    private void hideInspector() {
        inspector.setVisibility(View.GONE);
        for (HudControlView child : viewsById.values()) {
            child.setSelected(false);
        }
        selected = null;
        selectedView = null;
    }

    private void showAddDialog() {
        final List<KeyCatalog.Entry> entries = KeyCatalog.entries();
        String[] labels = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            labels[i] = entries.get(i).label;
        }
        new AlertDialog.Builder(this)
                .setTitle("添加浮动控件")
                .setItems(labels, (dialog, which) -> {
                    KeyCatalog.Entry entry = entries.get(which);
                    HudButton button = new HudButton(entry.shortLabel,
                            HudAction.key(entry.code), 0.5f, 0.45f);
                    button.widthDp = 62;
                    button.heightDp = 48;
                    layout.buttons.add(button);
                    addControlView(button);
                    updateCounts();
                    positionAllViews();
                    HudControlView view = viewsById.get(button.id);
                    if (view != null) {
                        select(button, view);
                    }
                    markDirty();
                })
                .setNegativeButton("取消", null)
                .show();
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
        new AlertDialog.Builder(this)
                .setTitle("选择按键或动作")
                .setItems(labels, (dialog, which) -> {
                    if (which < entries.size()) {
                        selected.action = HudAction.key(entries.get(which).code);
                        actionChanged();
                    } else if (which == entries.size()) {
                        showCustomCommandDialog();
                    } else {
                        selected.action = HudAction.none();
                        actionChanged();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showCustomCommandDialog() {
        EditText input = new EditText(this);
        input.setHint("例如：input keyevent 3");
        input.setSingleLine(true);
        input.setText(selected != null && selected.action != null
                ? selected.action.command : "");
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(0xFF6F6B7A);
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        input.setBackground(Ui.rounded(this, 10, Ui.SURFACE_HIGH, 1, 0x33FFFFFF));
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(dp(20), dp(8), dp(20), 0);
        wrapper.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));
        new AlertDialog.Builder(this)
                .setTitle("Shell 命令（root）")
                .setView(wrapper)
                .setNegativeButton("取消", null)
                .setPositiveButton("应用", (dialog, which) -> {
                    selected.action = HudAction.command(input.getText().toString());
                    actionChanged();
                })
                .show();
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
        positionAllViews();
        HudControlView view = viewsById.get(duplicate.id);
        if (view != null) {
            select(duplicate, view);
        }
        markDirty();
    }

    private void deleteSelected() {
        if (selected == null) {
            return;
        }
        final HudButton target = selected;
        new AlertDialog.Builder(this)
                .setTitle("删除控件")
                .setMessage("确定删除「" + (target.label.isEmpty() ? target.actionDescription()
                        : target.label) + "」？")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (dialog, which) -> {
                    layout.buttons.remove(target);
                    HudControlView view = viewsById.remove(target.id);
                    if (view != null) {
                        canvas.removeView(view);
                    }
                    hideInspector();
                    updateCounts();
                    markDirty();
                })
                .show();
    }

    private void showLayoutDialog() {
        String[] items = {"恢复默认快捷键布局", "清空当前画布", "取消"};
        new AlertDialog.Builder(this)
                .setTitle("布局")
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        confirmReplace(true);
                    } else if (which == 1) {
                        confirmReplace(false);
                    }
                })
                .show();
    }

    private void confirmReplace(boolean defaults) {
        new AlertDialog.Builder(this)
                .setTitle(defaults ? "恢复默认布局" : "清空画布")
                .setMessage(defaults ? "当前布局会被内置快捷键布局替换，仍可退出时放弃。"
                        : "当前画布上的所有控件会被移除，仍可退出时放弃。")
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", (dialog, which) -> {
                    layout = defaults ? HudLayout.defaultLayout() : new HudLayout();
                    hideInspector();
                    rebuildCanvas();
                    markDirty();
                })
                .show();
    }

    private void saveLayout(boolean exitAfter) {
        if (selected != null && labelInput.getText().toString().trim().isEmpty()) {
            selected.label = selected.actionDescription();
        }
        HudRepository.saveLayout(this, layout);
        savedSnapshot = layout.toJson().toString();
        dirty = false;
        updateDirtyTitle();
        Toast.makeText(this, "HUD 布局已保存，立即生效", Toast.LENGTH_SHORT).show();
        if (exitAfter) {
            finish();
        }
    }

    private void requestExit() {
        if (!dirty) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("有未保存的布局更改")
                .setItems(new String[]{"保存并退出", "放弃更改", "取消"}, (dialog, which) -> {
                    if (which == 0) {
                        saveLayout(true);
                    } else if (which == 1) {
                        finish();
                    }
                })
                .show();
    }

    @Override
    public void onBackPressed() {
        requestExit();
    }

    private void markDirty() {
        dirty = true;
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
        if (savedSnapshot.isEmpty() && !layout.buttons.isEmpty()) {
            emptyHint.setVisibility(View.GONE);
        }
    }

    private void updateCounts() {
        if (countView != null) {
            countView.setText(layout.buttons.size() + " 个控件" + (dirty ? " · 未保存" : ""));
        }
        if (emptyHint != null) {
            emptyHint.setVisibility(layout.buttons.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void sendVisibility(boolean visible) {
        HudRepository.notifyUiVisibility(this, visible);
    }

    @Override
    protected void onResume() {
        super.onResume();
        sendVisibility(false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        sendVisibility(true);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("editor_layout", layout.toJson().toString());
        outState.putBoolean("editor_dirty", dirty);
    }

    private int dp(int value) {
        return Ui.dp(this, value);
    }

    private final class ControlDragListener implements View.OnTouchListener {
        private final HudButton model;
        private final HudControlView view;
        private final int touchSlop;
        private float downRawX;
        private float downRawY;
        private float startX;
        private float startY;
        private boolean moved;

        ControlDragListener(HudButton model, HudControlView view) {
            this.model = model;
            this.view = view;
            this.touchSlop = ViewConfiguration.get(HudEditorActivity.this).getScaledTouchSlop();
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
                    hideInspector();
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

    private static final class EditorCanvas extends FrameLayout {
        interface OnSizeChangedListener {
            void onSizeChanged();
        }

        private OnSizeChangedListener listener;

        EditorCanvas(android.content.Context context) {
            super(context);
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

    private static final class EditorBackground extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        EditorBackground(android.content.Context context) {
            super(context);
            gridPaint.setColor(0x10FFFFFF);
            gridPaint.setStrokeWidth(1f);
            textPaint.setColor(0x12FFFFFF);
            textPaint.setTextSize(context.getResources().getDisplayMetrics().density * 44f);
            textPaint.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                    android.graphics.Typeface.NORMAL));
            textPaint.setTextAlign(Paint.Align.CENTER);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setColor(0x22C7BFFF);
            borderPaint.setStrokeWidth(context.getResources().getDisplayMetrics().density);
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            paint.setShader(new LinearGradient(0, 0, getWidth(), getHeight(),
                    new int[]{0xFF08080C, 0xFF10101A, 0xFF08080C},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setShader(null);

            float gap = 46f * getResources().getDisplayMetrics().density;
            for (float x = 0; x < getWidth(); x += gap) {
                canvas.drawLine(x, 0, x, getHeight(), gridPaint);
            }
            for (float y = 0; y < getHeight(); y += gap) {
                canvas.drawLine(0, y, getWidth(), y, gridPaint);
            }
            float inset = 18f * getResources().getDisplayMetrics().density;
            canvas.drawRoundRect(inset, inset, getWidth() - inset, getHeight() - inset,
                    20f * getResources().getDisplayMetrics().density,
                    20f * getResources().getDisplayMetrics().density, borderPaint);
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
