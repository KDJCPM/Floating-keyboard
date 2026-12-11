package com.kdjcp.floatingkeyboard;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import com.kdjcp.floatingkeyboard.hud.HudLayout;
import com.kdjcp.floatingkeyboard.hud.HudLayoutProfile;
import com.kdjcp.floatingkeyboard.hud.HudOverlayView;
import com.kdjcp.floatingkeyboard.hud.HudProfileStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Invisible SAF bridge for importing and exporting Anland HUD profiles. */
public final class TransferActivity extends Activity {
    private static final int REQUEST_EXPORT = 501;
    private static final int REQUEST_IMPORT = 502;
    private static final int MAX_IMPORT_BYTES = 4 * 1024 * 1024;

    private String mode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mode = getIntent().getStringExtra(OverlayService.EXTRA_TRANSFER_MODE);
        if (savedInstanceState != null) {
            mode = savedInstanceState.getString("mode", mode);
        }
        HudRepository.notifyUiVisibility(this, false);
        if (savedInstanceState != null) {
            return;
        }
        if (OverlayService.TRANSFER_EXPORT.equals(mode)) {
            launchExport();
        } else if (OverlayService.TRANSFER_IMPORT.equals(mode)) {
            launchImport();
        } else {
            finish();
        }
    }

    private void launchExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "anland-hud-profile.json");
        try {
            startActivityForResult(intent, REQUEST_EXPORT);
        } catch (Exception exception) {
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void launchImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/json", "text/plain", "application/octet-stream"
        });
        try {
            startActivityForResult(intent, REQUEST_IMPORT);
        } catch (Exception exception) {
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            finish();
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            Toast.makeText(this, "未选择文件", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (requestCode == REQUEST_EXPORT) {
            exportTo(uri);
        } else if (requestCode == REQUEST_IMPORT) {
            importFrom(uri);
        } else {
            finish();
        }
    }

    private void exportTo(Uri uri) {
        try {
            HudLayoutProfile profile = HudProfileStore.getProfile(this);
            String json = profile.toJSON().toString(2);
            try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                if (output == null) throw new IllegalStateException("输出流为空");
                output.write(json.getBytes(StandardCharsets.UTF_8));
                output.flush();
            }
            Toast.makeText(this, "已导出 Anland HUD 配置（3 套布局）", Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            Toast.makeText(this, "导出失败：" + exception.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            finish();
        }
    }

    private void importFrom(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IllegalStateException("无法读取文件");
            String text = readLimited(input);
            JSONObject root = new JSONObject(text);
            int imported;
            if (root.has("portrait_layout") || root.has("landscape_layout")) {
                HudLayoutProfile profile = HudLayoutProfile.fromJSON(text);
                HudProfileStore.saveProfileJson(this, profile.toJSON().toString());
                imported = count(profile);
            } else {
                HudLayout layout = parseSingleLayout(root);
                if (layout == null) {
                    Toast.makeText(this, "不是有效的 HUD 布局 JSON", Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                HudLayoutProfile profile = HudProfileStore.getProfile(this);
                boolean landscape = getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_LANDSCAPE;
                if (landscape) profile.landscapeLayout = layout;
                else profile.portraitLayout = layout;
                HudProfileStore.saveProfileJson(this, profile.toJSON().toString());
                imported = layout.floatingButtons.size();
            }
            HudRepository.notifyLayoutChanged(this);
            Toast.makeText(this, "已导入 " + imported + " 个控件", Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            Toast.makeText(this, "导入失败：" + exception.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            finish();
        }
    }

    private HudLayout parseSingleLayout(JSONObject root) {
        try {
            if (root.has("floating_buttons")) {
                return HudLayout.fromJSON(root);
            }
            if (root.has("buttons")) {
                JSONObject wrapper = new JSONObject();
                wrapper.put("dock_enabled", false);
                wrapper.put("floating_buttons", root.getJSONArray("buttons"));
                return HudLayout.fromJSON(wrapper);
            }
            JSONObject layoutNode = root.optJSONObject("layout");
            if (layoutNode != null) {
                boolean landscape = getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_LANDSCAPE;
                JSONObject orientation = layoutNode.optJSONObject(
                        landscape ? "landscape" : "portrait");
                if (orientation == null) orientation = layoutNode.optJSONObject("portrait");
                if (orientation == null) orientation = layoutNode.optJSONObject("landscape");
                if (orientation != null) return HudLayout.fromJSON(orientation);
            }
            return null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private int count(HudLayoutProfile profile) {
        int total = 0;
        for (int slot = 0; slot < 3; slot++) {
            total += profile.getLayout(slot, false, HudOverlayView.LAYER_HUD).floatingButtons.size();
            total += profile.getLayout(slot, true, HudOverlayView.LAYER_HUD).floatingButtons.size();
        }
        return total;
    }

    private String readLimited(InputStream input) throws Exception {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            char[] buffer = new char[8192];
            int total = 0;
            int read;
            while ((read = reader.read(buffer)) >= 0) {
                total += read;
                if (total > MAX_IMPORT_BYTES) {
                    throw new IllegalStateException("文件超过 4 MB 限制");
                }
                builder.append(buffer, 0, read);
            }
        }
        return builder.toString();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("mode", mode);
    }

    @Override
    protected void onDestroy() {
        HudRepository.notifyUiVisibility(this, true);
        super.onDestroy();
    }
}
