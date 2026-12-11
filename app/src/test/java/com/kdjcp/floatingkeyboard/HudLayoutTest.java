package com.kdjcp.floatingkeyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class HudLayoutTest {

    @Test
    public void defaultLayoutHasControls() {
        HudLayout layout = HudLayout.defaultLayout();
        assertEquals(10, layout.buttons.size());
        assertTrue(layout.buttons.get(0).action.pressCodes().contains(158));
    }

    @Test
    public void roundTripKeepsPositionsAndActions() {
        HudLayout layout = new HudLayout();
        HudButton button = new HudButton("测试", HudAction.combo(
                java.util.Arrays.asList(29, 46)), 0.25f, 0.75f);
        button.widthDp = 73;
        layout.buttons.add(button);

        HudLayout parsed = HudLayout.fromJson(layout.toJson());
        assertEquals(1, parsed.buttons.size());
        assertEquals("测试", parsed.buttons.get(0).label);
        assertEquals(0.25f, parsed.buttons.get(0).posXPercent, 0.0001f);
        assertEquals(0.75f, parsed.buttons.get(0).posYPercent, 0.0001f);
        assertEquals(73, parsed.buttons.get(0).widthDp);
        assertEquals(HudAction.TYPE_COMBO, parsed.buttons.get(0).action.type);
        assertEquals(2, parsed.buttons.get(0).action.comboKeys.size());
    }

    @Test
    public void importsAnlandPortraitLayout() {
        String json = "{\"format\":\"anland-hud-layout\",\"version\":1,\"layout\":{"
                + "\"portrait\":{\"floating_buttons\":["
                + "{\"id\":\"a\",\"widget_type\":\"button\",\"label\":\"BACK\","
                + "\"pos_x_pct\":0.2,\"pos_y_pct\":0.8,\"width_dp\":58,\"height_dp\":38,"
                + "\"action\":{\"type\":\"key\",\"code\":158}},"
                + "{\"id\":\"b\",\"widget_type\":\"super_gesture\",\"label\":\"SUPER\","
                + "\"pos_x_pct\":0.8,\"pos_y_pct\":0.8,\"width_dp\":120,\"height_dp\":32,"
                + "\"action\":{\"type\":\"combo\",\"combo_keys\":[125,105]}}"
                + "],\"dock_items\":[]},"
                + "\"landscape\":{\"floating_buttons\":[]}}}";
        HudLayout layout = HudLayout.fromImported(json, false);
        assertNotNull(layout);
        assertEquals(2, layout.buttons.size());
        assertEquals(158, layout.buttons.get(0).action.keyCode);
        assertEquals(HudAction.TYPE_COMBO, layout.buttons.get(1).action.type);
        assertTrue(layout.buttons.get(1).action.comboKeys.contains(125));
    }

    @Test
    public void invalidJsonReturnsNull() {
        assertEquals(null, HudLayout.fromImported("not-json", false));
    }

    @Test
    public void importedSizesAreClamped() {
        HudLayout layout = HudLayout.fromImported("{\"buttons\":[{\"pos_x_pct\":-4,"
                + "\"pos_y_pct\":9,\"width_dp\":999,\"height_dp\":1,\"label\":\"X\"}]}", false);
        assertNotNull(layout);
        assertEquals(0.02f, layout.buttons.get(0).posXPercent, 0.0001f);
        assertEquals(0.98f, layout.buttons.get(0).posYPercent, 0.0001f);
        assertEquals(220, layout.buttons.get(0).widthDp);
        assertEquals(30, layout.buttons.get(0).heightDp);
    }

    @Test
    public void actionJsonIsStable() {
        JSONObject object = HudAction.key(580).toJson();
        HudAction parsed = HudAction.fromJson(object);
        assertEquals(580, parsed.keyCode);
    }
}
