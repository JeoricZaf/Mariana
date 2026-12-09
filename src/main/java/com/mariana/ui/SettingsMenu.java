package com.mariana.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.mariana.SettingsRuntime;
import com.mariana.model.GameSettings;
import com.mariana.model.SettingsEdit;
import java.util.Objects;

import static com.mariana.model.GameSettings.Key.*;
import static com.mariana.ui.GameHud.*;

/** Three-zone PC game settings sheet: left category rail, center mechanical controls, right details pane. */
public final class SettingsMenu {
    public interface Host { void apply(); void cancel(); void keep(); void revert(); }
    private final SettingsEdit edit;
    private final SettingsRuntime runtime;
    private final Host host;
    private int page, bindingPage, lastInfoPage = -1;
    private GameSettings.Action capturing;
    private String message = "Changes are pending until Apply. * Takes effect on next launch.";
    private boolean captureReady, consumed;
    private String infoTitle = "Display mode", infoDesc = "Switch between a desktop window and fullscreen.", infoNote = "Apply previews display changes for 15 seconds.";

    public boolean consumeInput() { boolean value = consumed; consumed = false; return value; }
    public SettingsMenu(SettingsEdit edit, SettingsRuntime runtime, Host host) { this.edit = edit; this.runtime = runtime; this.host = host; }
    public void message(String text) { message = text; }
    public boolean capturing() { return capturing != null; }

    public boolean key(int key) {
        if (capturing == null) return false;
        consumed = true;
        if (key == Input.Keys.ESCAPE) { capturing = null; message = "Binding cancelled."; }
        else bind(key);
        return true;
    }

    public boolean mouse(int button) {
        if (capturing == null || !captureReady) return false;
        consumed = true;
        bind(-1 - button);
        return true;
    }

    private void bind(int code) {
        if (code == Input.Keys.K) { message = "K is reserved for the FPS HUD."; return; }
        try {
            edit.draft(edit.draft().bind(capturing, code));
            capturing = null;
            message = "Binding changed. Apply to use it.";
        } catch (IllegalArgumentException e) {
            message = e.getMessage();
        }
    }

    public static String binding(GameSettings s, GameSettings.Action a) {
        int c = s.binding(a);
        return c < 0 ? switch (c) {
            case -1 -> "Left click";
            case -2 -> "Right click";
            case -3 -> "Middle click";
            default -> "Mouse " + (-c);
        } : Objects.toString(Input.Keys.toString(c), "Key " + c);
    }

    public void draw(GameHud hud) {
        if (edit.trial()) {
            hud.ledgerDialog(220, 170, 840, 380, "Keep display settings?", "Display confirmation");
            hud.wrap("bold", "Keep this display? Reverting in " + edit.seconds(System.nanoTime()) + " seconds.", 268, 444, 744, 21f, PAPER_INK);
            hud.wrap("body", "Press Enter or choose Keep. Escape, Revert, or timeout restores the previous display settings.", 268, 392, 744, 16f, PAPER_SOFT);
            if (hud.tealButton("Keep display", "Enter", 268, 260, 356, 48, true)) host.keep();
            if (hud.chromeButton("Revert", "Esc", 656, 260, 356, 48, true, false)) host.revert();
            hud.paperMode(false);
            hud.keyLegendItem("Enter", "Keep", 244, 183, 1f);
            hud.keyLegendItem("Esc", "Revert", 380, 183, 1f);
            return;
        }

        hud.ledgerShell("Settings", "Pending until Apply  |  * Next launch", "", "", false);
        if (page != lastInfoPage) { lastInfoPage = page; setCategoryDefaultInfo(page); }

        // ============================================================
        // ZONE 1: Left Category Rail (x = 74..276) + Apply button
        // ============================================================
        hud.rect(286f, 94f, 1.5f, 522f, PAPER_INK, .24f);
        String[] tabs = {"Display", "Graphics", "Audio", "Comfort", "Bindings"};
        for (int i = 0; i < tabs.length; i++) {
            if (hud.paperCategory(tabs[i], 80f, 548f - i * 50f, 194f, 42f, page == i)) {
                page = i;
                capturing = null;
                setCategoryDefaultInfo(i);
            }
        }

        // Primary Apply button anchored at bottom of Left Rail (covers (220, 95) for SettingsGpuChecks)
        hud.rect(82f, 146f, 190f, 1f, PAPER_INK, .18f);
        if (hud.tealButton("Apply", "", 80f, 86f, 194f, 44f, capturing == null)) host.apply();

        // ============================================================
        // ZONE 2: Center Controls Column (x = 304..902)
        // ============================================================
        hud.rect(914f, 94f, 1f, 522f, PAPER_INK, .22f);
        GameSettings s = edit.draft();
        float cx = 306f, cw = 590f;

        if (page == 0) {
            settingKeyRow(hud, FULLSCREEN, cx, 554f, cw, 48f, true, true);
            displayRow(hud, "Monitor", runtime.monitorLabel(s.display().monitor()), cx, 500f, cw, 48f,
                () -> {
                    var d = s.display();
                    edit.draft(s.withDisplay(new GameSettings.Display(d.fullscreen(), d.width(), d.height(), (d.monitor() + 1) % runtime.monitors().size(), 0)));
                }, runtime.monitors().size() > 1, "Monitor", "Selects which display Mariana opens on in fullscreen.", "Requires multiple connected displays.");
            displayRow(hud, "Resolution", s.display().width() + " x " + s.display().height(), cx, 446f, cw, 48f,
                () -> {
                    var sizes = runtime.sizes(s);
                    int index = -1;
                    for (int i = 0; i < sizes.size(); i++) if (sizes.get(i)[0] == s.display().width() && sizes.get(i)[1] == s.display().height()) index = i;
                    int[] size = sizes.get((index + 1) % sizes.size());
                    var d = s.display();
                    edit.draft(s.withDisplay(new GameSettings.Display(d.fullscreen(), size[0], size[1], d.monitor(), 0)));
                }, true, "Resolution", "Sets the logical window or fullscreen dimensions.", "UI scales cleanly down to 960 x 540.");
            var rates = runtime.modes(s).stream().filter(m -> m.width == s.display().width() && m.height == s.display().height()).map(m -> m.refreshRate).distinct().toList();
            String hzText = s.display().fullscreen() ? (s.display().hz() == 0 ? "Automatic" : s.display().hz() + " Hz")
                : Gdx.graphics.getDisplayMode().refreshRate + " Hz";
            displayRow(hud, "Refresh rate", hzText, cx, 392f, cw, 48f,
                () -> {
                    var d = s.display();
                    int i = rates.indexOf(d.hz());
                    edit.draft(s.withDisplay(new GameSettings.Display(true, d.width(), d.height(), d.monitor(), rates.get((i + 1) % rates.size()))));
                }, s.display().fullscreen() && rates.size() > 1, "Refresh rate", "Fullscreen display refresh cadence.", "Desktop rate is used in windowed mode.");
            settingKeyRow(hud, VSYNC, cx, 338f, cw, 48f, true, true);
            settingKeyRow(hud, FPS, cx, 284f, cw, 48f, true, false);
            hud.wrap("ui", "Window " + Gdx.graphics.getWidth() + " x " + Gdx.graphics.getHeight()
                + "  |  Backbuffer " + Gdx.graphics.getBackBufferWidth() + " x " + Gdx.graphics.getBackBufferHeight() + " px",
                cx + 8f, 152f, cw - 16f, 13f, PAPER_SOFT);
        } else if (page == 1) {
            displayRow(hud, "Graphics preset", s.preset(), cx, 560f, cw, 42f,
                () -> edit.draft(s.preset(s.preset().equals("Low") ? 1 : s.preset().equals("Medium") ? 2 : 0)),
                true, "Graphics preset", "Applies a balanced Low, Medium, or High quality tier across all 3D effects.", "Custom appears after manual edits.");
            GameSettings.Key[] keys = {MSAA, SCALE, ANISOTROPY, TEXTURES, WATER, REFLECTIONS, CAUSTICS, FLUID,
                WEATHER, EFFECTS, FSR, AMBIENT_OCCLUSION, PIXEL_FILTER, SHADOWS, LOD_DISTANCE};
            float colW = 288f;
            for (int i = 0; i < keys.length; i++) {
                float x = i % 2 == 0 ? cx : cx + colW + 14f;
                float y = 510f - (i / 2) * 44f;
                boolean allowed = keys[i] != ANISOTROPY || runtime.maxAnisotropy() > 1;
                int delta = hud.paperSettingRow(keys[i].label, keys[i].display(s.get(keys[i])), x, y, colW, 38f, allowed, -1f, null);
                if (hud.lastControlHot()) updateKeyInfo(keys[i]);
                if (delta != 0) cycle(keys[i], delta);
            }
            hud.wrap("ui", "MSAA: " + runtime.actualSamples() + "x  |  Anisotropy max: " + runtime.maxAnisotropy() + "x  |  Pixel filter overrides FSR and scale.",
                cx + 6f, 134f, cw - 12f, 12.5f, PAPER_SOFT);
        } else if (page == 2) {
            settingSliderRow(hud, MASTER, cx, 548f, cw, 52f);
            settingKeyRow(hud, MUTE, cx, 490f, cw, 52f, true, true);
            settingSliderRow(hud, SOUND, cx, 432f, cw, 52f);
            settingSliderRow(hud, AMBIENCE, cx, 374f, cw, 52f);
            hud.wrap("body", "Sea, rain, and wind use Ambience. Creaks, bailing, and interaction sounds use Effects. Command-line mute overrides sound for this run.",
                cx + 10f, 332f, cw - 20f, 14.5f, PAPER_SOFT);
        } else if (page == 3) {
            settingSliderRow(hud, SENSITIVITY, cx, 552f, cw, 48f);
            settingKeyRow(hud, INVERT, cx, 500f, cw, 48f, true, true);
            settingKeyRow(hud, STEADY, cx, 448f, cw, 48f, true, true);
            settingSliderRow(hud, FOV, cx, 396f, cw, 48f);
            settingKeyRow(hud, FLASHING, cx, 344f, cw, 48f, true, true);
            settingKeyRow(hud, UI_SCALE, cx, 292f, cw, 48f, true, false);
            settingKeyRow(hud, TOGGLE_WORK, cx, 240f, cw, 48f, true, false);
        } else {
            var actions = GameSettings.Action.values();
            for (int i = 0; i < 8; i++) {
                int index = bindingPage * 8 + i;
                if (index >= actions.length) break;
                var a = actions[index];
                float y = 556f - i * 46f;
                boolean isCap = capturing == a;
                String valText = isCap ? "Press key or mouse..." : binding(s, a);
                if (hud.paperSelectRow(a.label, cx, y, cw, 40f, isCap, true)) {
                    capturing = a;
                    captureReady = false;
                    message = "Escape cancels. Conflicts are rejected; menu keys stay reserved.";
                }
                if (hud.lastControlHot()) {
                    infoTitle = a.label;
                    infoDesc = "Click or press Enter to assign a new keyboard key or mouse button.";
                    infoNote = "Current binding: " + binding(s, a) + ". K stays reserved for the FPS HUD.";
                }
                hud.text("bold", a.label, cx + 22f, y + 26f, 15f, PAPER_INK);
                float kw = hud.measureKeycap(valText, 22f);
                hud.keycap(valText, cx + cw - kw - 12f, y + 9f, 22f, false, true, 1f);
            }
            if (hud.tealButton("Next bindings page (" + (bindingPage + 1) + "/3)", "", cx, 134f, 286f, 38f, true)) bindingPage = (bindingPage + 1) % 3;
            if (hud.tealButton("Reset bindings", "", cx + 304f, 134f, 286f, 38f, true)) { edit.draft(s.resetBindings()); capturing = null; }
            hud.text("ui", "K toggles the FPS HUD in-game.", cx + 6f, 114f, 12.5f, PAPER_SOFT);
        }

        // ============================================================
        // ZONE 3: Right Setting Info & Preview Pane (x = 934..1198)
        // ============================================================
        float ix = 934f, iw = 262f;
        hud.text("bold", "Details", ix, 606f, 14.5f, PAPER_SOFT);
        float titleH = hud.wrap("bold", infoTitle, ix, 574f, iw, 19.5f, PAPER_INK);
        float descTop = 574f - titleH - 12f;
        float descH = hud.wrap("body", infoDesc, ix, descTop, iw, 14.5f, PAPER_SOFT);

        float boxTop = Math.min(descTop - descH - 18f, 434f);
        float boxH = 112f;
        float boxY = Math.max(226f, boxTop - boxH);
        hud.rect(ix, boxY, iw, boxH, PAPER_INK, .048f);
        hud.drawRectStroke(ix, boxY, iw, boxH, 1f, PAPER_INK, .22f);
        hud.text("uibold", "Preview note", ix + 14f, boxY + boxH - 14f, 12f, PAPER_TEAL);
        hud.wrap("body", infoNote, ix + 14f, boxY + boxH - 36f, iw - 28f, 14.5f, PAPER_INK);

        // Status / pending message tucked cleanly at bottom of Details pane
        hud.rect(ix, 196f, iw, 1f, PAPER_INK, .18f);
        hud.wrap("ui", message, ix, 184f, iw, 13f, message.contains("Could not") ? PAPER_WARN : PAPER_BRASS);

        // ============================================================
        // DOCKED BOTTOM CHROME BAR (y = 22..68)
        // ============================================================
        hud.paperMode(false);
        if (hud.chromeButton("Reset defaults", "", 70f, 29f, 152f, 32f, true, false)) {
            edit.reset();
            capturing = null;
            message = "All defaults staged. Apply to keep, Cancel to discard.";
        }
        float lx = 240f;
        float kwA = hud.keycap("A", lx, 35f, 20f, false, false, 1f);
        lx += kwA + 4f;
        lx += hud.keyLegendItem("D", "Adjust", lx, 35f, 1f);
        hud.keyLegendItem("Esc", "Back", lx, 35f, 1f);

        if (hud.chromeButton("Cancel / Back", "Esc", 1030f, 29f, 178f, 32f, true, true)) {
            capturing = null;
            host.cancel();
        }
        if (capturing != null) captureReady = true;
    }

    private void settingKeyRow(GameHud hud, GameSettings.Key k, float x, float y, float w, float h, boolean enabled, boolean asCheckbox) {
        int val = edit.draft().get(k);
        Boolean cb = asCheckbox ? (val != 0) : null;
        int delta = hud.paperSettingRow(k.label, k.display(val), x, y, w, h, enabled, -1f, cb);
        if (hud.lastControlHot()) updateKeyInfo(k);
        if (delta != 0) cycle(k, delta);
    }

    private void settingSliderRow(GameHud hud, GameSettings.Key k, float x, float y, float w, float h) {
        int val = edit.draft().get(k);
        int[] choices = k.choices();
        int idx = 0;
        for (int i = 0; i < choices.length; i++) if (choices[i] == val) { idx = i; break; }
        float frac = choices.length <= 1 ? 1f : idx / (float) (choices.length - 1);
        int delta = hud.paperSettingRow(k.label, k.display(val), x, y, w, h, true, frac, null);
        if (hud.lastControlHot()) updateKeyInfo(k);
        if (delta != 0) cycle(k, delta);
    }

    private void displayRow(GameHud hud, String label, String value, float x, float y, float w, float h,
                            Runnable click, boolean enabled, String title, String desc, String note) {
        int delta = hud.paperSettingRow(label, value, x, y, w, h, enabled, -1f, null);
        if (hud.lastControlHot()) { infoTitle = title; infoDesc = desc; infoNote = note; }
        if (delta != 0) click.run();
    }

    private void cycle(GameSettings.Key k, int step) {
        var s = edit.draft();
        int[] choices = k.choices();
        int at = 0;
        while (at < choices.length - 1 && choices[at] != s.get(k)) at++;
        do {
            at = Math.floorMod(at + step, choices.length);
        } while ((k == ANISOTROPY && choices[at] > runtime.maxAnisotropy()) || (k == MSAA && choices[at] > runtime.maxSamples()));
        edit.draft(s.with(k, choices[at]));
    }

    private void setCategoryDefaultInfo(int tab) {
        switch (tab) {
            case 0 -> { infoTitle = "Display"; infoDesc = "Configure window mode, resolution, monitor, VSync, and frame limit."; infoNote = "Display changes use a 15-second confirmation prompt."; }
            case 1 -> { infoTitle = "Graphics"; infoDesc = "Tune water detail, shadows, reflections, anti-aliasing, and render scale."; infoNote = "* Anti-aliasing and texture quality apply on next launch."; }
            case 2 -> { infoTitle = "Audio"; infoDesc = "Balance overall loudness, ocean ambience, and coastal effects."; infoNote = "Sea, rain, and wind use Ambience; tools use Effects."; }
            case 3 -> { infoTitle = "Comfort"; infoDesc = "Adjust look sensitivity, steady camera, field of view, and text scale."; infoNote = "Text scale 120% stays readable even at 960 x 540."; }
            default -> { infoTitle = "Bindings"; infoDesc = "Rebind movement, deck tools, casting, and interaction inputs."; infoNote = "Menu navigation keys and K (FPS HUD) stay reserved."; }
        }
    }

    private void updateKeyInfo(GameSettings.Key k) {
        infoTitle = k.label;
        infoDesc = switch (k) {
            case FULLSCREEN -> "Switch between desktop windowed mode and fullscreen.";
            case VSYNC -> "Synchronizes frame delivery to your monitor to eliminate tearing.";
            case FPS -> "Caps maximum frame rate when VSync is off.";
            case MSAA -> "Smooths horizon edges, bamboo outriggers, and shoreline silhouettes.";
            case SCALE -> "Renders the 3D world at a lower internal resolution while keeping UI crisp.";
            case FSR -> "AMD FSR 1 spatial upscaling for smoother frame rates.";
            case PIXEL_FILTER -> "Stylized crisp pixel filter over the 3D bay; HUD stays native.";
            case AMBIENT_OCCLUSION -> "Soft contact shading in boat ribs, house corners, and foliage.";
            case SHADOWS -> "Dynamic sunlight shadows across the bangka and village.";
            case ANISOTROPY -> "Sharpens oblique water, wood grain, and shoreline textures.";
            case TEXTURES -> "Controls loaded texture mip resolution (* takes effect on next launch).";
            case WATER -> "Controls ocean wave mesh tessellation density.";
            case LOD_DISTANCE -> "Sets how far away detailed village props remain visible.";
            case REFLECTIONS -> "Adjusts sky and coastline reflection quality on Sogod Bay.";
            case CAUSTICS -> "Controls sunlit underwater caustic shimmer in the shallows.";
            case FLUID -> "Controls splash, spray, and wake detail around the bangka.";
            case WEATHER -> "Controls rain density and storm squall atmosphere.";
            case EFFECTS -> "Controls decorative foam, birds, and surface water accents.";
            case MASTER -> "Controls the overall loudness of ambience, effects, and voice blips.";
            case MUTE -> "Silences all game audio channels immediately.";
            case SOUND -> "Controls tools, line tension, creaks, and interaction audio.";
            case AMBIENCE -> "Controls ocean swells, wind, rain, and coastal shore atmosphere.";
            case SENSITIVITY -> "Adjusts first-person look speed ashore and aboard the bangka.";
            case INVERT -> "Reverses vertical mouse movement when looking up or down.";
            case STEADY -> "Dampens camera heave and calms HUD motion for extra comfort.";
            case FOV -> "Sets horizontal first-person camera field of view.";
            case FLASHING -> "Disables sudden lightning flashes during storm squalls.";
            case UI_SCALE -> "Scales HUD labels, spoken Lines, and ledger typography across every screen.";
            case TOGGLE_WORK -> "Choose whether bailing and hull repairs require holding or toggling input.";
            default -> "Adjusts this game preference.";
        };
        infoNote = "Current value: " + k.display(edit.draft().get(k)) + ".";
    }
}
