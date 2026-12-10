package com.mariana.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.mariana.model.Fish;
import com.mariana.model.FrameStats;
import com.mariana.model.ObjectiveTracker;

/** Immediate-mode presentation; never changes money, catches or campaign state. */
public final class GameHud implements Disposable {
    public static final Color INK = CoastalStyle.SLATE;
    public static final Color SLATE_DARK = CoastalStyle.SLATE_DARK;
    public static final Color PANEL = CoastalStyle.SLATE_LIGHT;
    public static final Color PAPER = CoastalStyle.IVORY;
    public static final Color SAND = CoastalStyle.SAND;
    public static final Color MUTED = CoastalStyle.MIST;
    public static final Color GOLD = CoastalStyle.AMBER;
    public static final Color TEAL = CoastalStyle.SEAFOAM;
    public static final Color RED = CoastalStyle.CORAL;

    public static final Color PAPER_INK = CoastalStyle.NOTEBOOK_INK;
    public static final Color PAPER_SOFT = CoastalStyle.NOTEBOOK_PENCIL;
    public static final Color PAPER_FAINT = CoastalStyle.PAPER_FAINT;
    public static final Color PAPER_TEAL = CoastalStyle.PAPER_TEAL;
    public static final Color PAPER_TEAL_HI = CoastalStyle.PAPER_TEAL_HI;
    public static final Color PAPER_TEAL_DARK = CoastalStyle.PAPER_TEAL_DARK;
    public static final Color PAPER_BRASS = CoastalStyle.PAPER_BRASS;
    public static final Color PAPER_WARN = CoastalStyle.PAPER_WARN;
    public static final Color PAPER_CREAM = CoastalStyle.PAPER_CREAM;

    private final SpriteBatch batch = new SpriteBatch();
    /** Default sprite shading, with alpha thinned near the screen centre so the fishing line stays readable. */
    private static final String SPLASH_FRAGMENT="#ifdef GL_ES\nprecision mediump float;\n#endif\n"
        +"varying vec4 v_color;varying vec2 v_texCoords;uniform sampler2D u_texture;uniform vec2 u_screen;"
        +"void main(){vec2 d=(gl_FragCoord.xy/u_screen-.5)*vec2(u_screen.x/u_screen.y,1.);"
        +"vec4 c=v_color*texture2D(u_texture,v_texCoords);gl_FragColor=vec4(c.rgb,c.a*mix(.3,1.,smoothstep(.1,.45,length(d))));}";
    private final ShaderProgram splashShader;
    private final OrthographicCamera camera = new OrthographicCamera();
    private final ScreenViewport viewport = new ScreenViewport(camera);
    private final BitmapFont body, bold, display, hand;
    private final BitmapFont uiBody, uiBold;

    private final Texture pixel, disk, cursor, emergencyVeil, skyScrimTexture, rainSplashTexture;
    private final Texture roundTexture, smallRoundTexture, ringTexture, smallRingTexture, circleRing, diamondTexture, logoShadowTexture, starTexture;
    private final NinePatch roundFill, roundEdge, smallFill, smallEdge;
    private final CoastalArt art = new CoastalArt();
    private boolean paperMode, menuMode;
    private static final Color PEN = CoastalStyle.NOTEBOOK_INK, PENCIL = CoastalStyle.NOTEBOOK_PENCIL;
    private static final Color MENU_IVORY = Color.valueOf("FFF7E4"), JOURNAL_INK = CoastalStyle.PAPER_TEAL;
    private static final Color SHADOW = Color.valueOf("050D14");
    private static final Color FLOOD_BLUE = Color.valueOf("4E9DB0");
    private static final Color FLOOD_RIPPLE = Color.valueOf("77C5D1");

    private final GlyphLayout layout = new GlyphLayout();
    private final StringBuilder fpsText = new StringBuilder(20);
    private long heapSampleTime, heapUsedMb, heapMaxMb;
    private final Vector2 mouse = new Vector2();
    private final float[] gradientVertices = new float[20];
    private com.mariana.debug.HudInventory inventory;
    public void inventory(com.mariana.debug.HudInventory value) { inventory = value; }
    private boolean clicked, interactive = true, keyboard, activate, lastHot;
    private int focus, buttonIndex, lastButtonCount;
    private float textScale = 1;
    public void textScale(float scale) { textScale = MathUtils.clamp(scale, 1, 1.2f); }
    public float textScale() { return textScale; }
    public void keyboard(boolean enabled) { keyboard = enabled; }
    public void resetFocus() { focus = 0; }
    public void focus(int index) { focus = Math.max(0, index); }
    public boolean lastControlHot() { return lastHot; }
    public boolean paperMode() { return paperMode; }
    public void paperMode(boolean value) { paperMode = value; if (value) menuMode = false; }

    public GameHud() {
        rainSplashTexture = new Texture(Gdx.files.internal("assets/rain-splash-overlay.png"));
        rainSplashTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        ShaderProgram defaults = SpriteBatch.createDefaultShader();
        splashShader = new ShaderProgram(defaults.getVertexShaderSource(), SPLASH_FRAGMENT);
        defaults.dispose();
        if (!splashShader.isCompiled()) throw new IllegalStateException("Rain splash shader: " + splashShader.getLog());

        body = new BitmapFont(Gdx.files.internal("assets/coastal/serif.fnt"));
        bold = new BitmapFont(Gdx.files.internal("assets/coastal/serif-bold.fnt"));
        display = new BitmapFont(Gdx.files.internal("assets/coastal/heading.fnt"));
        hand = new BitmapFont(Gdx.files.internal("assets/coastal/notes.fnt"));
        uiBody = new BitmapFont(Gdx.files.internal("assets/body.fnt"));
        uiBold = new BitmapFont(Gdx.files.internal("assets/bold.fnt"));
        for (BitmapFont font : new BitmapFont[]{body, bold, display, hand, uiBody, uiBold}) {
            font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            font.setUseIntegerPositions(false);
        }

        Pixmap p = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        p.setColor(Color.WHITE);
        p.fill();
        pixel = new Texture(p);
        p.dispose();

        p = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            float d = (float) Math.sqrt((x - 31.5f) * (x - 31.5f) + (y - 31.5f) * (y - 31.5f));
            p.setColor(1, 1, 1, MathUtils.clamp(31.5f - d, 0, 1));
            p.drawPixel(x, y);
        }
        disk = new Texture(p);
        p.dispose();

        p = new Pixmap(20, 28, Pixmap.Format.RGBA8888);
        p.setColor(Color.BLACK); p.fillTriangle(1, 1, 1, 24, 18, 17); p.fillTriangle(7, 16, 13, 27, 18, 25);
        p.setColor(Color.WHITE); p.fillTriangle(3, 5, 3, 21, 14, 16); p.fillTriangle(10, 18, 14, 25, 15, 24);
        cursor = new Texture(p);
        p.dispose();

        emergencyVeil = createEmergencyVeil();
        skyScrimTexture = createSkyScrim();

        int r = (int) CoastalStyle.RADIUS, sr = (int) CoastalStyle.SMALL_RADIUS;
        roundTexture = roundedTexture(r * 2 + 4, r, 0);
        ringTexture = roundedTexture(r * 2 + 4, r, 1.35f);
        smallRoundTexture = roundedTexture(sr * 2 + 4, sr, 0);
        smallRingTexture = roundedTexture(sr * 2 + 4, sr, 1.25f);
        roundFill = new NinePatch(roundTexture, r + 1, r + 1, r + 1, r + 1);
        roundEdge = new NinePatch(ringTexture, r + 1, r + 1, r + 1, r + 1);
        smallFill = new NinePatch(smallRoundTexture, sr + 1, sr + 1, sr + 1, sr + 1);
        smallEdge = new NinePatch(smallRingTexture, sr + 1, sr + 1, sr + 1, sr + 1);
        circleRing = shapeTexture(64, (x, y) -> { float d = (float) Math.hypot(x, y); return d <= 31 && d >= 25; });
        diamondTexture = shapeTexture(64, (x, y) -> Math.abs(x) + Math.abs(y) <= 31);
        starTexture = shapeTexture(64, (x, y) -> {
            float ax = Math.abs(x), ay = Math.abs(y);
            // 4-point compass star silhouette
            return (ax * 3.8f + ay <= 30f && ay * 3.8f + ax <= 30f)
                || (ax * 0.25f + ay <= 30f && ay * 0.25f + ax <= 30f && ax * ay <= 78f);
        });
        logoShadowTexture = createLogoShadow();
    }

    private interface Shape { boolean inside(float x, float y); }

    private static Texture shapeTexture(int size, Shape shape) {
        Pixmap mask = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        mask.setBlending(Pixmap.Blending.None);
        float c = size / 2f;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int hits = 0;
            for (int sy = 0; sy < 4; sy++) for (int sx = 0; sx < 4; sx++) {
                if (shape.inside(x + (sx + .5f) / 4f - c, y + (sy + .5f) / 4f - c)) hits++;
            }
            mask.setColor(1, 1, 1, hits / 16f);
            mask.drawPixel(x, y);
        }
        Texture texture = new Texture(mask);
        mask.dispose();
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }

    private static Texture roundedTexture(int size, float radius, float stroke) {
        float half = size / 2f - .5f;
        return shapeTexture(size, (x, y) -> {
            float qx = Math.abs(x) - (half - radius), qy = Math.abs(y) - (half - radius);
            float outside = (float) Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - radius;
            return outside <= 0 && (stroke <= 0 || outside >= -stroke);
        });
    }

    private static Texture createLogoShadow() {
        Pixmap mask = new Pixmap(128, 48, Pixmap.Format.RGBA8888);
        mask.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < 48; y++) for (int x = 0; x < 128; x++) {
            float dx = (x - 63.5f) / 64f, dy = (y - 23.5f) / 24f, d = dx * dx + dy * dy;
            float a = MathUtils.clamp(1 - d, 0, 1);
            mask.setColor(CoastalStyle.SLATE.r, CoastalStyle.SLATE.g, CoastalStyle.SLATE.b, a * a);
            mask.drawPixel(x, y);
        }
        Texture texture = new Texture(mask);
        mask.dispose();
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }

    private static Texture createEmergencyVeil() {
        Pixmap mask = new Pixmap(48, 24, Pixmap.Format.RGBA8888);
        mask.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < mask.getHeight(); y++) {
            float vertical = MathUtils.clamp(Math.min(y, mask.getHeight() - 1 - y) / 7f, 0, 1);
            for (int x = 0; x < mask.getWidth(); x++) {
                float horizontal = MathUtils.clamp(Math.min(x, mask.getWidth() - 1 - x) / 9f, 0, 1);
                mask.setColor(.03f, .07f, .10f, .78f * vertical * horizontal);
                mask.drawPixel(x, y);
            }
        }
        Texture texture = new Texture(mask);
        mask.dispose();
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }

    /** Soft top-center + top-left sky feather scrim leaving top-right 100% open sky. */
    private static Texture createSkyScrim() {
        int w = 256, h = 64;
        Pixmap mask = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        mask.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) {
            // y=0 is top of image in Pixmap
            float py = y / (float) (h - 1);
            for (int x = 0; x < w; x++) {
                float px = x / (float) (w - 1);
                float dxC = (px - 0.50f) / 0.36f;
                float dyC = py / 0.86f;
                float aC = MathUtils.clamp(1f - (float) Math.hypot(dxC, dyC), 0f, 1f);
                aC = aC * aC * 0.84f;

                float dxL = px / 0.33f;
                float dyL = py / 0.98f;
                float aL = MathUtils.clamp(1f - (float) Math.hypot(dxL, dyL), 0f, 1f);
                aL = aL * aL * 0.82f;

                float a = MathUtils.clamp(1f - (1f - aC) * (1f - aL), 0f, 0.88f);
                mask.setColor(8f / 255f, 20f / 255f, 29f / 255f, a);
                mask.drawPixel(x, y);
            }
        }
        Texture texture = new Texture(mask);
        mask.dispose();
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }

    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        viewport.setUnitsPerPixel(Math.max(1280f / width, 720f / height));
        viewport.update(width, height, true);
        camera.position.set(640, 360, 0);
        camera.update();
    }

    public float left() { return (1280 - viewport.getWorldWidth()) / 2; }
    public float bottom() { return (720 - viewport.getWorldHeight()) / 2; }
    public float worldWidth() { return viewport.getWorldWidth(); }
    public float worldHeight() { return viewport.getWorldHeight(); }

    public void begin() {
        paperMode = false;
        menuMode = false;
        lastHot = false;
        if (inventory != null) inventory.begin();
        lastButtonCount = buttonIndex;
        buttonIndex = 0;
        if (keyboard && lastButtonCount > 0) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN) || Gdx.input.isKeyJustPressed(Input.Keys.S)
                || (Gdx.input.isKeyJustPressed(Input.Keys.TAB) && !Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT))) {
                focus = (focus + 1) % lastButtonCount;
            }
            if (Gdx.input.isKeyJustPressed(Input.Keys.UP) || Gdx.input.isKeyJustPressed(Input.Keys.W)
                || (Gdx.input.isKeyJustPressed(Input.Keys.TAB) && Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT))) {
                focus = Math.floorMod(focus - 1, lastButtonCount);
            }
        }
        activate = keyboard && (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
            || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
            || Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)
            || Gdx.input.isKeyJustPressed(Input.Keys.LEFT)
            || Gdx.input.isKeyJustPressed(Input.Keys.A)
            || Gdx.input.isKeyJustPressed(Input.Keys.D));
        viewport.apply();
        batch.setProjectionMatrix(camera.combined);
        mouse.set(Gdx.input.getX(), Gdx.input.getY());
        viewport.unproject(mouse);
        clicked = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        batch.begin();
    }

    public void end() {
        if (Gdx.graphics.isFullscreen() && !Gdx.input.isCursorCatched()) {
            batch.setColor(Color.WHITE);
            batch.draw(cursor, mouse.x, mouse.y - 28, 20, 28);
        }
        batch.end();
    }

    public void image(TextureRegion region, float x, float y, float width, float height, float alpha) {
        batch.setColor(1, 1, 1, MathUtils.clamp(alpha, 0, 1));
        batch.draw(region, x, y, width, height);
    }

    public void setInteractive(boolean interactive) { this.interactive = interactive; }

    public void rect(float x, float y, float w, float h, Color color, float alpha) {
        batch.setColor(color.r, color.g, color.b, MathUtils.clamp(alpha, 0, 1));
        batch.draw(pixel, x, y, w, h);
    }

    public void fill(Color color, float alpha) {
        rect(left(), bottom(), viewport.getWorldWidth(), viewport.getWorldHeight(), color, alpha);
    }

    public void letterbox(float height) {
        float x = left(), w = viewport.getWorldWidth(), b = bottom();
        rect(x, b, w, height, Color.BLACK, 1);
        rect(x, b + viewport.getWorldHeight() - height, w, height, Color.BLACK, 1);
    }

    public void horizontalGradient(float x, float y, float w, float h, Color color, float leftAlpha, float rightAlpha) {
        if (y == 0 && h == 720) { y = bottom(); h = viewport.getWorldHeight(); }
        if (x + w == 1280) w -= left();
        if (x == 0) { x = left(); w -= left(); }
        float leftCol = Color.toFloatBits(color.r, color.g, color.b, MathUtils.clamp(leftAlpha, 0, 1));
        float rightCol = Color.toFloatBits(color.r, color.g, color.b, MathUtils.clamp(rightAlpha, 0, 1));
        float[] v = gradientVertices;
        v[0] = x; v[1] = y; v[2] = leftCol; v[3] = 0; v[4] = 1;
        v[5] = x; v[6] = y + h; v[7] = leftCol; v[8] = 0; v[9] = 0;
        v[10] = x + w; v[11] = y + h; v[12] = rightCol; v[13] = 1; v[14] = 0;
        v[15] = x + w; v[16] = y; v[17] = rightCol; v[18] = 1; v[19] = 1;
        batch.draw(pixel, v, 0, v.length);
    }

    public void verticalGradient(float x, float y, float w, float h, Color color, float bottomAlpha, float topAlpha) {
        float botCol = Color.toFloatBits(color.r, color.g, color.b, MathUtils.clamp(bottomAlpha, 0, 1));
        float topCol = Color.toFloatBits(color.r, color.g, color.b, MathUtils.clamp(topAlpha, 0, 1));
        float[] v = gradientVertices;
        v[0] = x; v[1] = y; v[2] = botCol; v[3] = 0; v[4] = 1;
        v[5] = x; v[6] = y + h; v[7] = topCol; v[8] = 0; v[9] = 0;
        v[10] = x + w; v[11] = y + h; v[12] = topCol; v[13] = 1; v[14] = 0;
        v[15] = x + w; v[16] = y; v[17] = botCol; v[18] = 1; v[19] = 1;
        batch.draw(pixel, v, 0, v.length);
    }

    /** Soft localized top-center & top-left scrim over sky; leaves top-right open. */
    public void hudSkyScrim(float alpha) {
        if (alpha <= 0) return;
        batch.setColor(1, 1, 1, MathUtils.clamp(alpha, 0, 1));
        batch.draw(skyScrimTexture, left(), 720 - 152, viewport.getWorldWidth(), 152 + Math.max(0, -bottom()));
    }

    public void floodWater(float level, float time) {
        level = MathUtils.clamp(level, 0, 1);
        if (level <= 0f) return;
        float x = left(), y = bottom(), width = viewport.getWorldWidth(), halfHeight = viewport.getWorldHeight() * .5f;
        float height = halfHeight * level, amplitude = 16f * level * (1f - level), step = width / 96f;
        for (int i = 0; i < 96; i++) {
            float from = x + i * step;
            float surface = height + amplitude * (.65f * MathUtils.sin(from * .018f - time * 1.3f)
                + .35f * MathUtils.sin(from * .037f + time * .8f));
            surface = MathUtils.clamp(surface, 0, halfHeight);
            rect(from, y, step + .1f, surface, FLOOD_BLUE, .24f + level * .12f);
            rect(from, y + surface - 1.5f, step + .1f, 1.5f, PAPER, .35f * level);
        }
    }

    public void panel(float x, float y, float w, float h, float alpha) {
        surface(smallFill, smallEdge, x, y, w, h, INK, alpha * .86f, PAPER, alpha * CoastalStyle.HAIRLINE);
    }

    public void card(float x, float y, float w, float h, float alpha) {
        surface(roundFill, roundEdge, x, y, w, h, INK, alpha * CoastalStyle.CARD, PAPER, alpha * CoastalStyle.HAIRLINE);
    }

    public void chromeBar(float x, float y, float w, float h, boolean brassBorder) {
        surface(roundFill, roundEdge, x, y, w, h, SLATE_DARK, .95f, brassBorder ? GOLD : PAPER, brassBorder ? .40f : .16f);
    }

    private void surface(NinePatch fill, NinePatch edge, float x, float y, float w, float h, Color tint, float fillAlpha, Color line, float lineAlpha) {
        float min = fill == smallFill ? CoastalStyle.SMALL_RADIUS * 2 + 2 : CoastalStyle.RADIUS * 2 + 2;
        if (w < min || h < min) { fill = smallFill; edge = smallEdge; }
        if (fillAlpha > 0) { batch.setColor(tint.r, tint.g, tint.b, MathUtils.clamp(fillAlpha, 0, 1)); fill.draw(batch, x, y, w, h); }
        if (lineAlpha > 0) { batch.setColor(line.r, line.g, line.b, MathUtils.clamp(lineAlpha, 0, 1)); edge.draw(batch, x, y, w, h); }
    }

    /** Full-screen two-material harbor modal shell: dark top header, ledger-paper body, dark bottom bar. */
    public void ledgerShell(String title, String subtitle, String purseLabel, String purseValue, boolean showPurse) {
        paperMode = false;
        menuMode = false;
        dim(CoastalStyle.SHEET_DIM);

        // Top chrome bar: x=52..1228, y=644..698 (h=54)
        chromeBar(52, 644, 1176, 54, true);
        text("display", title, 76, 686, 28, PAPER);
        float titleW = textWidth("display", title, 28);
        if (subtitle != null && !subtitle.isEmpty()) {
            text("uibold", subtitle, 76 + titleW + 16, 677, 14.5f, GOLD);
        }
        if (showPurse && purseValue != null && !purseValue.isEmpty()) {
            float lblW = textWidth("uibold", purseLabel, 13f);
            float valW = textWidth("bold", purseValue, 19.5f);
            float pw = lblW + valW + 38;
            float px = 1228 - 22 - pw;
            surface(smallFill, smallEdge, px, 653, pw, 36, PAPER, .06f, GOLD, .42f);
            text("uibold", purseLabel, px + 14, 676, 13f, MUTED);
            text("bold", purseValue, px + 14 + lblW + 10, 679, 19.5f, GOLD);
        }

        // Bottom chrome bar: x=52..1228, y=22..68 (h=46)
        chromeBar(52, 22, 1176, 46, false);

        // Center ledger-paper body: x=52..1228, y=78..634 (h=556)
        rect(56, 74, 1176, 556, SHADOW, .45f);
        image(art.paper, 52, 78, 1176, 556, 1f);
        drawLedgerFrame(52, 78, 1176, 556);
        paperMode = true;
    }

    /** Compact centered modal dialog on ledger-paper with dark harbor chrome header & bottom bar. */
    public void ledgerDialog(float x, float y, float w, float h, String title, String subtitle) {
        paperMode = false;
        menuMode = false;
        dim(CoastalStyle.SHEET_DIM);
        float topH = 54f, botH = 48f, gap = 8f;
        float bodyY = y + botH + gap;
        float bodyH = h - topH - botH - gap * 2;
        chromeBar(x, y + h - topH, w, topH, true);
        text("display", title, x + 22, y + h - 12, 27, PAPER);
        if (subtitle != null && !subtitle.isEmpty()) {
            textRight("uibold", subtitle, x + w - 22, y + h - 20, 14f, GOLD);
        }
        chromeBar(x, y, w, botH, false);
        rect(x + 4, bodyY - 4, w, bodyH, SHADOW, .42f);
        image(art.paper, x, bodyY, w, bodyH, 1f);
        drawLedgerFrame(x, bodyY, w, bodyH);
        paperMode = true;
    }

    /** Double inset sailor's ink drafting frame around a ledger sheet. */
    public void drawLedgerFrame(float x, float y, float w, float h) {
        drawRectStroke(x + 16, y + 14, w - 32, h - 28, 1.5f, PAPER_INK, .28f);
        drawRectStroke(x + 20, y + 18, w - 40, h - 36, 1.0f, PAPER_INK, .12f);
    }

    public void drawRectStroke(float x, float y, float w, float h, float t, Color c, float a) {
        rect(x, y, w, t, c, a);
        rect(x, y + h - t, w, t, c, a);
        rect(x, y, t, h, c, a);
        rect(x + w - t, y, t, h, c, a);
    }

    /** Soft vertical book spine fold shadow between two logbook pages. */
    public void drawBookSpine(float centerX, float y, float h) {
        horizontalGradient(centerX - 18, y, 18, h, PAPER_INK, 0f, .24f);
        horizontalGradient(centerX, y, 18, h, PAPER_INK, .24f, 0f);
        rect(centerX - .5f, y, 1f, h, PAPER_INK, .18f);
    }

    /** Dotted receipt leader line between a left label and right value on paper. */
    public void dottedLeader(float x1, float x2, float y, Color color, float alpha) {
        for (float x = x1; x < x2 - 2; x += 6f) {
            rect(x, y, 2f, 1.5f, color, alpha);
        }
    }

    /** Angled harbor ink stamp seal (e.g. PROVISION MET / SHORTFALL / PRACTICE). */
    public void harborStamp(String label, float x, float y, Color color) {
        float w = textWidth("uibold", label, 13.5f) + 28f;
        float h = 30f;
        drawRectStroke(x, y, w, h, 2.2f, color, .86f);
        drawRectStroke(x + 3, y + 3, w - 6, h - 6, 1f, color, .35f);
        boolean wasPaper = paperMode;
        paperMode = true;
        centered("uibold", label, x + w / 2, y + h / 2 + 5.5f, 13.5f, color);
        paperMode = wasPaper;
    }

    public void statusMetric(String label, String value, float x, float y, float width) {
        if (paperMode) {
            rect(x, y, width, 66, PAPER_INK, .05f);
            drawRectStroke(x, y, width, 66, 1f, PAPER_INK, .20f);
            rect(x + 10, y + 14, 2.5f, 38, PAPER_TEAL, .85f);
            text("uibold", label, x + 22, y + 54, 13f, PAPER_SOFT);
            text("bold", value, x + 22, y + 30, 22f, PAPER_INK);
        } else {
            panel(x, y, width, 74, .85f);
            rect(x + 10, y + 16, 2, 42, TEAL, .75f);
            text("uibold", label, x + 22, y + 61, 13.5f, TEAL);
            text("bold", value, x + 22, y + 34, 24, PAPER);
        }
    }

    /** Top-center unified horizon compass-clock instrument (top-right stays 100% open sky). */
    public void horizonBar(String dayLabel, String phaseLabel, float progress, String iconKind,
                           String clockText, String weatherText, float alpha) {
        if (alpha <= 0) return;
        float cx = 640f;
        float baseY = 668f;
        float arcHalfW = 57f;
        float arcH = 26f;

        // Soft feathered wash behind the horizon bar so it reads cleanly against bright sunrise clouds
        image(art.inkWashStrip, cx - 224f, 650f, 448f, 70f, 0.52f * alpha);

        // Left: Day + Phase (right-aligned)
        textRight("bold", dayLabel, cx - 88, 701, 16.5f, fade(GOLD, alpha));
        textRight("uibold", phaseLabel, cx - 88, 681, 12.5f, fade(MUTED, alpha));

        // Center: Horizon baseline + dashed sun-arc + dawn/noon/dusk ticks
        rect(cx - 67, baseY, 134, 1.2f, PAPER, .34f * alpha);
        int segs = 16;
        for (int i = 0; i < segs; i += 2) {
            float t0 = i / (float) segs;
            float t1 = Math.min(1f, (i + 1.15f) / segs);
            float x0 = arcX(cx, arcHalfW, t0), y0 = arcY(baseY, arcH, t0);
            float x1 = arcX(cx, arcHalfW, t1), y1 = arcY(baseY, arcH, t1);
            line(x0, y0, x1, y1, 1.6f, PAPER, .68f * alpha);
        }
        // Dawn, noon (brass), dusk ticks
        rect(cx - arcHalfW - .6f, baseY - 4, 1.3f, 8, PAPER, .58f * alpha);
        rect(cx - .75f, baseY + arcH - 1, 1.5f, 6, GOLD, .88f * alpha);
        rect(cx + arcHalfW - .6f, baseY - 4, 1.3f, 8, PAPER, .58f * alpha);

        // Moving sun/cloud/storm icon with soft brass radial glow
        float p = MathUtils.clamp(progress, 0f, 1f);
        float ox = arcX(cx, arcHalfW, p);
        float oy = arcY(baseY, arcH, p);
        circle(ox, oy, 16f, GOLD, .26f * alpha);
        inkIcon(iconKind, ox - 14f, oy - 14f, 28f, PAPER, alpha);

        // Right: Tabular clock + weather
        text("uibold", clockText, cx + 88, 703, 20f, fade(PAPER, alpha));
        text("body", weatherText, cx + 88, 681, 13.5f, fade(SAND, alpha));
    }

    private static float arcX(float cx, float halfW, float t) {
        return cx - halfW + 2f * halfW * t;
    }

    private static float arcY(float baseY, float arcH, float t) {
        // Quadratic Bezier with control point at (cx, baseY + 2*arcH): y(t) = baseY + 4*arcH*t*(1-t)
        return baseY + 4f * arcH * t * (1f - t);
    }

    /** Bottom-left tight vessel cluster: feathered boat wash, rocking bangka, 8 timber planks, bilge/sun trough. */
    public void vesselCorner(float durability, float flood, float heat, boolean storm,
                             boolean reducedMotion, float time, float alpha) {
        if (alpha <= 0) return;
        float x = 18f, y = 14f, w = 286f, h = 92f;
        image(art.boatWash, x, y, w, h, alpha);

        // Left: gently rocking hand-inked bangka icon + sea-foam waterline
        float bx = x + 46f, by = y + 48f;
        float angle = reducedMotion ? 0f : (storm ? MathUtils.sin(time * 3.3f) * 5.0f : MathUtils.sin(time * 1.5f) * 2.1f);
        float bob = reducedMotion ? 0f : (storm ? MathUtils.sin(time * 3.3f) * 2.0f : MathUtils.sin(time * 1.5f) * 1.2f);
        TextureRegion hullIcon = art.icon("hull");
        float scale = 52f / Math.max(hullIcon.getRegionWidth(), hullIcon.getRegionHeight());
        float iw = hullIcon.getRegionWidth() * scale, ih = hullIcon.getRegionHeight() * scale;
        batch.setColor(PAPER.r, PAPER.g, PAPER.b, alpha);
        batch.draw(hullIcon, bx - iw / 2, by - ih / 2 + bob, iw / 2, ih * 0.38f, iw, ih, 1f, 1f, angle);
        // Subtle wavy waterline beneath bangka
        for (int i = 0; i < 8; i++) {
            float x0 = x + 18 + i * 7f, x1 = x0 + 7f;
            float y0 = y + 20 + MathUtils.sin(i * 1.1f + (reducedMotion ? 0f : time * 1.6f)) * 1.4f;
            float y1 = y + 20 + MathUtils.sin((i + 1) * 1.1f + (reducedMotion ? 0f : time * 1.6f)) * 1.4f;
            line(x0, y0, x1, y1, 1.3f, TEAL, .65f * alpha);
        }

        // Right: Hull 8-plank gauge + Bilge/Sun heat trough
        float gx = x + 84f, gw = 176f;
        int durPct = Math.round(MathUtils.clamp(durability, 0, 100));
        String hullWord = durPct >= 75 ? "Good" : durPct >= 45 ? "Steady" : durPct >= 25 ? "Leaking" : "Critical";
        Color hullCol = durPct < 35 ? RED : durPct < 60 ? GOLD : TEAL;
        text("uibold", "Hull", gx, y + 76, 12.5f, fade(PAPER, alpha));
        textRight("uibold", hullWord + " " + durPct + "%", gx + gw, y + 76, 12f, fade(durPct < 35 ? RED : MUTED, alpha));

        int litPlanks = MathUtils.clamp(Math.round(durability / 100f * 8f), 0, 8);
        float pGap = 3.5f, pW = (gw - pGap * 7f) / 8f;
        for (int i = 0; i < 8; i++) {
            float px = gx + i * (pW + pGap);
            boolean on = i < litPlanks;
            Color pc = on ? hullCol : PAPER;
            float pa = on ? alpha : .16f * alpha;
            rect(px, y + 51, pW, 8f, pc, pa);
            drawRectStroke(px, y + 51, pW, 8f, 1f, PAPER, (on ? .34f : .22f) * alpha);
        }

        // Secondary gauge: Bilge water when taking water, otherwise Sun heat
        boolean showBilge = flood > 1f;
        String secLbl = showBilge ? "Bilge water" : "Sun heat";
        float secVal = showBilge ? MathUtils.clamp(flood, 0, 100) : MathUtils.clamp(heat, 0, 100);
        boolean secWarn = secVal > 60f;
        text("uibold", secLbl, gx, y + 40, 12.5f, fade(PAPER, alpha));
        textRight("uibold", Math.round(secVal) + "%", gx + gw, y + 40, 12f, fade(secWarn ? RED : MUTED, alpha));

        float ty = y + 17f, th = 8.5f;
        rect(gx, ty, gw, th, SLATE_DARK, .66f * alpha);
        float fillW = gw * (secVal / 100f);
        if (fillW > 0.5f) {
            if (showBilge) {
                rect(gx, ty, fillW, th, FLOOD_BLUE, alpha);
                // Animated water ripple stripes inside bilge trough
                float phase = reducedMotion ? 0f : (time * 22f) % 14f;
                for (float rx = gx - 14f + phase; rx < gx + fillW; rx += 14f) {
                    float sx = Math.max(gx, rx);
                    float ex = Math.min(gx + fillW, rx + 6f);
                    if (ex > sx) rect(sx, ty + 1f, ex - sx, th - 2f, FLOOD_RIPPLE, .65f * alpha);
                }
            } else {
                Color heatCol = secWarn ? RED : GOLD;
                rect(gx, ty, fillW, th, heatCol, alpha);
            }
        }
        drawRectStroke(gx, ty, gw, th, 1f, PAPER, .24f * alpha);
    }

    /** Bottom-center compact deck tool dock with 4 hand-inked tiles and spring-lifted active slot. */
    public void deckToolDock(String[] icons, String[] keys, String[] names, int activeIndex, float alpha) {
        if (alpha <= 0) return;
        float tileSize = 60f, gap = 8f, padX = 10f;
        float rowW = icons.length * tileSize + (icons.length - 1) * gap + padX * 2;
        float rowX = 640f - rowW / 2f;
        float rowY = 16f;

        // Active tool name centered cleanly above dock
        if (activeIndex >= 0 && activeIndex < names.length) {
            centered("bold", names[activeIndex], 640f, rowY + tileSize + 24f, 14f, fade(PAPER, alpha));
        }

        // Subtle dark rail under tiles
        surface(smallFill, smallEdge, rowX, rowY, rowW, tileSize + 6f, SLATE_DARK, .46f * alpha, PAPER, .14f * alpha);

        for (int i = 0; i < icons.length; i++) {
            boolean active = i == activeIndex;
            float sx = rowX + padX + i * (tileSize + gap);
            float sy = rowY + 3f + (active ? 6f : 0f);
            image(active ? art.toolTileActive : art.toolTile, sx, sy, tileSize, tileSize, alpha);
            float iconSize = active ? 35f : 32f;
            inkIcon(icons[i], sx + (tileSize - iconSize) / 2f, sy + (tileSize - iconSize) / 2f - 1f,
                iconSize, PAPER, alpha * (active ? 1f : .86f));
            text("uibold", keys[i], sx + 7f, sy + tileSize - 6f, 11f, fade(active ? GOLD : PAPER, alpha * (active ? 1f : .72f)));
        }
    }

    /** Lower-centre slot for a looked-at interaction prompt, well clear of the reticle at y = 360. */
    public static final float PROMPT_Y = 150f, PROMPT_H = 32f;
    /** Text top of the faint in-reach hint, tucked under the prompt slot. */
    public static final float HINT_TOP = 126f;

    /** Interaction prompt in the lower-centre slot; a null key draws the faint keyless hint instead. */
    public void reticlePrompt(String keyLabel, String actionText, float alpha) {
        reticlePrompt(keyLabel, actionText, alpha, keyLabel == null ? HINT_TOP : PROMPT_Y);
    }

    /**
     * Interaction prompt at {@code y}: a slim slate pill around keycap and words. A null key is the in-reach hint:
     * small muted words with no backing, where {@code y} is the text top.
     */
    public void reticlePrompt(String keyLabel, String actionText, float alpha, float y) {
        if (alpha <= 0 || actionText == null || actionText.isEmpty()) return;
        if (keyLabel == null) {
            centered("uibold", actionText, 640f, y, 13f, fade(MENU_IVORY, alpha));
            return;
        }
        promptPill(keyLabel, actionText, 640f, y, alpha);
    }

    private void promptPill(String keyLabel, String actionText, float cx, float y, float alpha) {
        if (inventory != null) inventory.text(actionText);
        float keyH = 20f;
        float keyW = keyLabel != null && !keyLabel.isEmpty() ? measureKeycap(keyLabel, keyH) : 0f;
        float textW = textWidth("uibold", actionText, 14.5f);
        float gap = keyW > 0 ? 9f : 0f;
        float contentW = keyW + gap + textW;
        float w = contentW + 30f, h = PROMPT_H;
        surface(smallFill, smallEdge, cx - w / 2f, y, w, h, SLATE_DARK, .62f * alpha, PAPER, .16f * alpha);
        float startX = cx - contentW / 2f;
        if (keyW > 0) keycap(keyLabel, startX, y + (h - keyH) / 2f + 1f, keyH, true, false, alpha);
        text("uibold", actionText, startX + keyW + gap, y + h / 2f + 5.5f, 14.5f, fade(PAPER, alpha));
    }

    /** Tactile game keycap; returns total rendered width. */
    public float keycap(String label, float x, float y, float h, boolean brass, boolean onPaper, float alpha) {
        float fontSize = Math.max(10.5f, h * 0.56f);
        float w = measureKeycap(label, h);
        // Bottom bevel lip
        rect(x + 1, y - 2, w - 2, 2.5f, onPaper ? PAPER_INK : SHADOW, (onPaper ? .32f : .85f) * alpha);
        if (onPaper) {
            surface(smallFill, smallEdge, x, y, w, h, PAPER_CREAM, .94f * alpha, PAPER_INK, .52f * alpha);
            boolean wasPaper = paperMode;
            paperMode = true;
            centered("uibold", label, x + w / 2f, y + h / 2f + fontSize * 0.36f, fontSize, fade(PAPER_INK, alpha));
            paperMode = wasPaper;
        } else {
            Color bg = brass ? Color.valueOf("1F4557") : Color.valueOf("152F3E");
            Color bd = brass ? GOLD : PAPER;
            surface(smallFill, smallEdge, x, y, w, h, bg, .94f * alpha, bd, (brass ? .90f : .48f) * alpha);
            rect(x + 3, y + h - 2.2f, w - 6, 1.2f, PAPER, .22f * alpha);
            boolean wasPaper = paperMode;
            paperMode = false;
            centered("uibold", label, x + w / 2f, y + h / 2f + fontSize * 0.36f, fontSize, fade(MENU_IVORY, alpha));
            paperMode = wasPaper;
        }
        return w;
    }

    public float measureKeycap(String label, float h) {
        float fontSize = Math.max(10.5f, h * 0.56f);
        return Math.max(h + 2f, textWidth("uibold", label, fontSize) + 14f);
    }

    /** Helper to draw "[key] Label" inline on dark chrome or paper; returns advance X. */
    public float keyLegendItem(String keyLabel, String label, float x, float y, float alpha) {
        float kw = keycap(keyLabel, x, y, 21f, false, false, alpha);
        text("uibold", label, x + kw + 7f, y + 16f, 13.5f, fade(PAPER, alpha));
        return kw + 7f + textWidth("uibold", label, 13.5f) + 18f;
    }

    public void frameStats(FrameStats stats, float y) {
        if (stats.size() == 0) return;
        float x = 28;
        panel(x, y, 388, 156, .88f);
        BitmapFont title = font("uibold", 14.5f);
        title.setColor(PAPER);
        frameStat(title, "FPS", x + 10, y + 147, Math.round(stats.currentFps()), false);
        frameStat(title, "Avg", x + 103, y + 147, Math.round(stats.averageFps()), false);
        frameStat(title, "High", x + 196, y + 147, Math.round(stats.maxFps()), false);
        frameStat(title, "Low", x + 289, y + 147, Math.round(stats.minFps()), false);

        BitmapFont detail = font("ui", 13);
        detail.setColor(GOLD);
        frameStat(detail, "ms", x + 10, y + 125, Math.round(stats.frameMs() * 10), true);
        frameStat(detail, "Avg", x + 103, y + 125, Math.round(stats.averageMs() * 10), true);
        frameStat(detail, "Best", x + 196, y + 125, Math.round(stats.minMs() * 10), true);
        frameStat(detail, "Worst", x + 289, y + 125, Math.round(stats.maxMs() * 10), true);

        long now = System.nanoTime();
        if (heapMaxMb == 0 || now - heapSampleTime >= 250_000_000L) {
            Runtime runtime = Runtime.getRuntime();
            heapUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
            heapMaxMb = runtime.maxMemory() / (1024 * 1024);
            heapSampleTime = now;
        }
        detail.setColor(MUTED);
        detail.draw(batch, "JVM heap", x + 10, y + 107);
        frameStatValue(detail, x + 10, y + 107, 114, heapUsedMb, false);
        detail.draw(batch, "/", x + 130, y + 107);
        frameStatValue(detail, x + 140, y + 107, 44, heapMaxMb, false);
        detail.draw(batch, "MB", x + 190, y + 107);

        float graphX = x + 10, graphY = y + 12, graphWidth = 257;
        float graphMax = Math.max(50, stats.maxMs());
        int bars = Math.min(stats.size(), 96);
        float step = graphWidth / 96;
        for (int i = 0; i < bars; i++) {
            float peak = 0;
            int limit = (i + 1) * stats.size() / bars;
            for (int j = i * stats.size() / bars; j < limit; j++) peak = Math.max(peak, stats.frameMsAt(j));
            rect(graphX + (96 - bars + i) * step, graphY, step - .6f, frameGraphHeight(peak, graphMax), TEAL, .8f);
        }

        float sixtyY = graphY + frameGraphHeight(16.7f, graphMax), thirtyY = graphY + 48;
        rect(graphX, sixtyY, graphWidth, 1, PAPER, .45f);
        rect(graphX, thirtyY, graphWidth, 1, PAPER, .45f);
        rect(graphX, graphY + frameGraphHeight(stats.averageMs(), graphMax), graphWidth, 1.5f, GOLD, 1);
        BitmapFont axis = font("ui", 11);
        axis.setColor(PAPER);
        float labelX = graphX + graphWidth + 5;
        axis.draw(batch, "33.3", labelX, thirtyY + 5);
        axis.draw(batch, "16.7", labelX, sixtyY + 5);
    }

    private static float frameGraphHeight(float ms, float maxMs) {
        return ms <= 33.3f ? 48 * ms / 33.3f : 48 + 26 * (ms - 33.3f) / (maxMs - 33.3f);
    }

    private void frameStat(BitmapFont font, String label, float x, float y, long value, boolean tenths) {
        font.draw(batch, label, x, y);
        frameStatValue(font, x, y, 89, value, tenths);
    }

    private void frameStatValue(BitmapFont font, float x, float y, float width, long value, boolean tenths) {
        fpsText.setLength(0);
        if (tenths) fpsText.append(value / 10).append('.').append(value % 10);
        else fpsText.append(value);
        font.draw(batch, fpsText, x, y, width, Align.right, false);
    }

    public void hudPanel(float x, float y, float w, float h, float alpha) {
        card(x, y, w, h, alpha * .90f);
    }

    public void titlePlaque(float x, float y, float w, float h) {
        inkRule(x, y + h * .15f, w * .6f, GOLD, .7f);
    }

    /** Dark harbor slate modal sheet (used by debug spawn menu & backdrop edge checks). */
    public void sheet(float x, float y, float w, float h) {
        paperMode = false;
        menuMode = false;
        dim(CoastalStyle.SHEET_DIM);
        surface(roundFill, roundEdge, x, y, w, h, INK, .94f, GOLD, .34f);
        rect(x + 20, y + h - 2f, Math.min(180, w - 40), 2f, GOLD, .7f);
    }

    public void waves(float x, float y, float width, Color color) {
        for (int row = 0; row < 3; row++) for (int i = 0; i < 24; i++) {
            float a = i / 24f * width, b = (i + 1) / 24f * width;
            line(x + a, y + row * 7 + MathUtils.sin(i * MathUtils.PI / 6) * 2,
                x + b, y + row * 7 + MathUtils.sin((i + 1) * MathUtils.PI / 6) * 2, 1.5f, color, .8f);
        }
    }

    public void singleWave(float cx, float y, float width, Color color, float alpha) {
        int segs = 18;
        float x0 = cx - width / 2f;
        for (int i = 0; i < segs; i++) {
            float a = i / (float) segs * width, b = (i + 1) / (float) segs * width;
            float ya = MathUtils.sin(i * MathUtils.PI * 2f / segs) * 2.2f;
            float yb = MathUtils.sin((i + 1) * MathUtils.PI * 2f / segs) * 2.2f;
            line(x0 + a, y + ya, x0 + b, y + yb, 1.5f, color, alpha);
        }
    }

    public void daylight(float x, float y, float radius, float progress) {
        for (int i = 0; i < 24; i++) {
            float a = MathUtils.PI * (1 - i / 24f), b = MathUtils.PI * (1 - (i + 1) / 24f);
            line(x + MathUtils.cos(a) * radius, y + MathUtils.sin(a) * radius,
                x + MathUtils.cos(b) * radius, y + MathUtils.sin(b) * radius, 2, i / 24f < progress ? GOLD : MUTED, i / 24f < progress ? 1 : .3f);
        }
        float angle = MathUtils.PI * (1 - MathUtils.clamp(progress, 0, 1));
        circle(x + MathUtils.cos(angle) * radius, y + MathUtils.sin(angle) * radius, 4, GOLD, 1);
    }

    public void line(float x1, float y1, float x2, float y2, float thickness, Color color, float alpha) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
        batch.setColor(color.r, color.g, color.b, MathUtils.clamp(alpha, 0, 1));
        batch.draw(pixel, x1, y1, 0, thickness / 2, len, thickness, 1, 1, MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees, 0, 0, 1, 1, false, false);
    }

    public void circle(float x, float y, float radius, Color color, float alpha) {
        batch.setColor(color.r, color.g, color.b, MathUtils.clamp(alpha, 0, 1));
        batch.draw(disk, x - radius, y - radius, 2 * radius, 2 * radius);
    }

    public void ring(float cx, float cy, float diameter, Color color, float alpha) {
        batch.setColor(color.r, color.g, color.b, MathUtils.clamp(alpha, 0, 1));
        batch.draw(circleRing, cx - diameter / 2f, cy - diameter / 2f, diameter, diameter);
    }

    private BitmapFont font(String type, float size) {
        BitmapFont f = switch (type) {
            case "hand" -> hand;
            case "display" -> display;
            case "bold" -> bold;
            case "ui" -> uiBody;
            case "uibold" -> uiBold;
            default -> body;
        };
        float nativeSize = switch (type) {
            case "hand", "display" -> 80f;
            case "ui" -> 28f;
            case "uibold" -> 30f;
            default -> 40f;
        };
        f.getData().setScale(size / nativeSize * textScale);
        return f;
    }

    public float textWidth(String type, String text, float size) {
        if (text == null || text.isEmpty()) return 0;
        BitmapFont f = font(type, size);
        layout.setText(f, text);
        return layout.width;
    }

    public void text(String text, float x, float top, float size, Color color) { text("body", text, x, top, size, color); }

    public void text(String type, String text, float x, float top, float size, Color color) {
        if (text == null || text.isEmpty()) return;
        if (inventory != null) inventory.text(text);
        BitmapFont f = font(type, size);
        if (menuMode) {
            f.setColor(SHADOW.r, SHADOW.g, SHADOW.b, color.a * .28f);
            for (int i = 0; i < 8; i++) f.draw(batch, text, x + MathUtils.cosDeg(i * 45) * 1.6f, top + MathUtils.sinDeg(i * 45) * 1.6f);
            f.setColor(SHADOW.r, SHADOW.g, SHADOW.b, color.a * .75f);
            f.draw(batch, text, x + 1.2f, top - 1.6f);
        } else if (!paperMode) {
            f.setColor(SHADOW.r, SHADOW.g, SHADOW.b, color.a * .88f);
            f.draw(batch, text, x + 1.1f, top - 1.3f);
        }
        f.setColor(color);
        f.draw(batch, text, x, top);
    }

    public void textRight(String type, String text, float right, float top, float size, Color color) {
        if (text == null || text.isEmpty()) return;
        float w = textWidth(type, text, size);
        text(type, text, right - w, top, size, color);
    }

    public void centered(String type, String text, float x, float top, float size, Color color) {
        if (text == null || text.isEmpty()) return;
        BitmapFont f = font(type, size);
        layout.setText(f, text);
        text(type, text, x - layout.width / 2f, top, size, color);
    }

    private final Color noticeColor = new Color();
    public void gameplayNotice(String text, float alpha) {
        if (text == null || text.isEmpty() || alpha <= 0) return;
        if (inventory != null) inventory.text(text);
        float textW = textWidth("uibold", text, 15f);
        float w = Math.max(240f, textW + 64f);
        image(art.promptWash, 640 - w / 2f, 404, w, 40, alpha);
        rect(640 - textW / 2f - 12, 417, 2.5f, 14, GOLD, alpha * .92f);
        centered("uibold", text, 640, 430, 15f, noticeColor.set(PAPER.r, PAPER.g, PAPER.b, alpha));
    }

    public void diamond(float cx, float cy, float size, Color color, float alpha) {
        batch.setColor(color.r, color.g, color.b, MathUtils.clamp(alpha * color.a, 0, 1));
        batch.draw(diamondTexture, cx - size / 2, cy - size / 2, size, size);
    }

    public void compassStar(float cx, float cy, float size, Color color, float alpha) {
        batch.setColor(color.r, color.g, color.b, MathUtils.clamp(alpha * color.a, 0, 1));
        batch.draw(starTexture, cx - size / 2, cy - size / 2, size, size);
    }

    /** Slender unboxed top-left objective rail with delicate tapered brass mast line. */
    public float objectiveTracker(ObjectiveTracker.Snapshot tracker, String heading, float x, float top, float alpha) {
        return objectiveRail(tracker, heading, x, top, alpha, null, false);
    }

    /** Unboxed objective rail with optional Finish Day keycap chip attached directly underneath. */
    public float objectiveRail(ObjectiveTracker.Snapshot tracker, String heading, float x, float top, float alpha,
                               String finishKey, boolean showFinishDay) {
        if (tracker == null || tracker.empty() || alpha <= 0) return top;
        float lineSize = 15f, lineHeight = 25f;
        float contentX = x + 14f;
        float listH = tracker.objectives().size() * lineHeight;
        float mastH = 26f + listH;

        // Delicate tapered vertical brass mast line (2px wide)
        verticalGradient(x, top - mastH, 2f, mastH - 4f, GOLD, 0f, alpha);

        text("bold", heading, contentX, top - 2f, 14.5f, fade(GOLD, alpha));
        float lineTop = top - 27f;
        for (var obj : tracker.objectives()) {
            float cy = lineTop - lineHeight * 0.44f;
            if (obj.status()) {
                circle(contentX + 6f, cy, 3f, TEAL, alpha);
            } else if (obj.optional()) {
                drawRectStroke(contentX, cy - 6f, 12f, 12f, 1.3f, GOLD, (obj.done() ? .5f : .82f) * alpha);
                if (obj.done()) checkMark(contentX + 6f, cy, TEAL, alpha);
            } else if (obj.done()) {
                drawRectStroke(contentX, cy - 6f, 12f, 12f, 1.3f, PAPER, .52f * alpha);
                checkMark(contentX + 6f, cy, TEAL, alpha);
            } else {
                drawRectStroke(contentX, cy - 6f, 12f, 12f, 1.5f, PAPER, .90f * alpha);
            }

            // Highlight trailing numeric fraction (e.g. "10 / 10") in sea-foam
            String raw = obj.text();
            String main = raw;
            String count = "";
            int idx = raw.lastIndexOf("  ");
            if (idx > 0 && raw.substring(idx).contains("/")) {
                main = raw.substring(0, idx).trim();
                count = raw.substring(idx).trim().replace(" / ", "/");
            }
            Color ink = obj.done() ? fade(PAPER, .84f * alpha) : fade(obj.optional() ? SAND : PAPER, alpha);
            String fontType = obj.optional() ? "body" : "uibold";
            float textX = contentX + 20f;
            text(fontType, main, textX, lineTop - 3f, lineSize, ink);
            float mainW = textWidth(fontType, main, lineSize);
            if (obj.done()) {
                rect(textX, cy - 1f, mainW, 1.3f, PAPER, .58f * alpha);
            }
            if (!count.isEmpty()) {
                text("uibold", count, textX + mainW + 8f, lineTop - 3f, 14f, fade(TEAL, alpha));
            }
            lineTop -= lineHeight;
        }

        if (showFinishDay && finishKey != null && !finishKey.isEmpty()) {
            float fy = lineTop - 28f;
            float kw = measureKeycap(finishKey, 20f);
            float lblW = textWidth("uibold", "Finish Day", 14f);
            float fw = kw + lblW + 24f;
            surface(smallFill, smallEdge, contentX, fy, fw, 29f, SLATE_DARK, .74f * alpha, GOLD, .52f * alpha);
            keycap(finishKey, contentX + 6f, fy + 4.5f, 20f, true, false, alpha);
            text("uibold", "Finish Day", contentX + 14f + kw, fy + 20f, 14f, fade(MENU_IVORY, alpha));
            return fy;
        }
        return lineTop;
    }

    private void checkMark(float cx, float cy, Color color, float alpha) {
        line(cx - 4.2f, cy + .2f, cx - 1.0f, cy - 3.2f, 2.1f, color, alpha);
        line(cx - 1.0f, cy - 3.2f, cx + 5.6f, cy + 4.4f, 2.1f, color, alpha);
    }

    private final Color fadeColor = new Color();
    private final Color shadowColor = new Color();
    private Color fade(Color color, float alpha) { return fadeColor.set(color.r, color.g, color.b, color.a * alpha); }
    private Color shadow(float alpha) { return shadowColor.set(SHADOW.r, SHADOW.g, SHADOW.b, MathUtils.clamp(alpha, 0, 1)); }

    /** World-space compass star waypoint with borderless warm brass label and distance. */
    public void waypoint(float screenX, float screenY, boolean behind, String label, String detail, float alpha) {
        if (alpha <= 0) return;
        Vector2 at = viewport.unproject(new Vector2(screenX, Gdx.graphics.getHeight() - screenY));
        float minX = left() + 46, maxX = left() + viewport.getWorldWidth() - 46;
        float minY = bottom() + 130, maxY = bottom() + viewport.getWorldHeight() - 120;
        float dx = at.x - 640, dy = at.y - 360;
        if (behind) {
            dx = -dx; dy = -dy;
            if (Math.abs(dx) < 1 && Math.abs(dy) < 1) dy = -1;
            dy = Math.min(dy, -Math.abs(dx) * .2f);
        }
        boolean onScreen = !behind && at.x >= minX && at.x <= maxX && at.y >= minY && at.y <= maxY;
        float px = at.x, py = at.y;
        if (!onScreen) {
            float scale = Float.MAX_VALUE;
            if (dx > 0) scale = Math.min(scale, (maxX - 640) / dx);
            if (dx < 0) scale = Math.min(scale, (minX - 640) / dx);
            if (dy > 0) scale = Math.min(scale, (maxY - 360) / dy);
            if (dy < 0) scale = Math.min(scale, (minY - 360) / dy);
            if (scale == Float.MAX_VALUE) scale = 0;
            px = 640 + dx * scale;
            py = 360 + dy * scale;
        }
        float pulse = onScreen ? 1f + 0.06f * MathUtils.sin(System.nanoTime() * 1e-9f * 2.1f) : 1f;
        circle(px, py, 16f * pulse, SHADOW, .45f * alpha);
        compassStar(px, py, 29f * pulse, GOLD, alpha);
        circle(px, py, 3.2f, PAPER, alpha);
        if (!onScreen) {
            float angle = MathUtils.atan2(dy, dx);
            float cx = px + MathUtils.cos(angle) * 22, cy = py + MathUtils.sin(angle) * 22;
            float back = angle + MathUtils.PI, spread = .65f;
            line(cx, cy, cx + MathUtils.cos(back - spread) * 9, cy + MathUtils.sin(back - spread) * 9, 2.2f, GOLD, alpha);
            line(cx, cy, cx + MathUtils.cos(back + spread) * 9, cy + MathUtils.sin(back + spread) * 9, 2.2f, GOLD, alpha);
        }
        float lx = MathUtils.clamp(px, minX + 40, maxX - 40);
        centered("bold", label, lx, py - 20f, 14.5f, fade(Color.valueOf("FFE4A6"), alpha));
        if (!detail.isEmpty()) centered("uibold", detail, lx, py - 37f, 12.5f, fade(PAPER, alpha));
    }

    /** Slim interaction prompt pill sized to its words. */
    public void prompt(String text, float center, float y) {
        promptPill(null, text, center, y, 1f);
    }

    /** Legacy Finish Day corner hint kept as no-op when attached to objective rail, or compact fallback. */
    public void finishDayHint(String key, boolean ready) {
        if (!ready) return;
        float x = 1104, y = 24, w = 150, h = 42;
        surface(smallFill, smallEdge, x, y, w, h, SLATE_DARK, .74f, GOLD, .55f);
        keycap(key, x + 10, y + 10, 21f, true, false, 1f);
        text("uibold", "Finish Day", x + 44, y + 27, 14.5f, MENU_IVORY);
    }

    /** Bottom of the spoken Line's paper when nothing else claims the foot of the screen. */
    public static final float DIALOGUE_FLOOR = 20f;
    private static final float DIALOGUE_TEXT_W = 560f, DIALOGUE_SIZE = 18.5f;

    /** Height of the paper a spoken Line needs, or 0 when there is no line. */
    public float dialogueHeight(String speaker, String line) {
        if (line == null || line.isEmpty()) return 0f;
        layout.setText(font("body", DIALOGUE_SIZE), line, PAPER, DIALOGUE_TEXT_W, Align.center, true);
        boolean named = speaker != null && !speaker.isEmpty();
        // Named: name, divider and body above a bottom margin that always leaves the Skip keycap its own row.
        return named ? Math.max(112f, layout.height + 92f) : Math.max(88f, layout.height + 64f);
    }

    /** Top edge of the paper a spoken Line would occupy with its bottom at {@code bottom}, or 0 when there is no line. */
    public float dialogueTop(String speaker, String line, float bottom) {
        float h = dialogueHeight(speaker, line);
        return h <= 0 ? 0f : bottom + h;
    }

    public float dialogue(String speaker, String line, int shown, float bottom, float alpha) {
        return dialogue(speaker, line, shown, bottom, alpha, false);
    }

    /**
     * Screen-space spoken Line for every speaker: torn cream paper strip at bottom-centre with the speaker's name
     * in teal hand lettering over a faint rule, and ink serif words. Returns the strip's top edge.
     */
    public float dialogue(String speaker, String line, int shown, float bottom, float alpha, boolean showSkipHint) {
        if (alpha <= 0 || line == null || line.isEmpty()) return 0f;
        boolean named = speaker != null && !speaker.isEmpty();
        float stripH = dialogueHeight(speaker, line);
        float textW = layout.width;
        float textH = layout.height;
        // Capped so the left edge (>= 304) clears the vessel cluster at x 18..304.
        float stripW = MathUtils.clamp(textW + 112f, 656f, 672f);
        float stripY = bottom;
        float top = stripY + stripH;
        image(art.thoughtStrip, 640 - stripW / 2f, stripY, stripW, stripH, alpha);
        boolean wasPaper = paperMode;
        paperMode = true;
        float bodyTop;
        if (named) {
            centered("hand", speaker, 640, top - 16f, 22f, fade(PAPER_TEAL, alpha));
            float ruleW = stripW - 170f;
            rect(640 - ruleW / 2f, top - 45f, ruleW, 1f, PAPER_INK, .18f * alpha);
            bodyTop = top - 56f;
        } else {
            // Centre the words in the space above the Skip row.
            bodyTop = stripY + 38f + (stripH - 38f - 26f - textH) / 2f + textH;
        }
        centeredWrap("body", line, shown, 640, bodyTop, DIALOGUE_TEXT_W, DIALOGUE_SIZE, fade(PAPER_INK, alpha));
        if (showSkipHint) {
            float kw = measureKeycap("Click", 18f);
            float sx = 640 + stripW / 2f - 46f - kw - 6f - textWidth("uibold", "Skip", 11.5f);
            keycap("Click", sx, stripY + 12f, 18f, false, true, alpha * .85f);
            text("uibold", "Skip", sx + kw + 6f, stripY + 25f, 11.5f, fade(PAPER_SOFT, alpha * .85f));
        }
        paperMode = wasPaper;
        return top;
    }

    public void emergencyNotice(String icon, String label, String detail, float right, float top) {
        float textRight = right - 27;
        float mainWidth = textWidth("uibold", label, 17f);
        float detWidth = detail.isEmpty() ? 0 : textWidth("ui", detail, 14.5f);
        float shadeLeft = textRight - Math.max(mainWidth + 33, detWidth) - 36;
        float shadeBottom = top - (detail.isEmpty() ? 31 : 54);
        batch.setColor(Color.WHITE);
        batch.draw(emergencyVeil, shadeLeft, shadeBottom, right + 32 - shadeLeft, top + 14 - shadeBottom);
        float leftEdge = emergencyLabel(label, "uibold", textRight, top, 17f);
        inkIcon(icon, leftEdge - 33, top - 20, 24, PAPER, 1);
        line(right - 16, top - 10, right, top - 10, 2f, RED, 1);
        if (!detail.isEmpty()) emergencyLabel(detail, "ui", textRight, top - 23, 14.5f);
    }

    private float emergencyLabel(String label, String type, float right, float top, float size) {
        if (inventory != null) inventory.text(label);
        BitmapFont f = font(type, size);
        f.setColor(MENU_IVORY);
        layout.setText(f, label);
        float leftEdge = right - layout.width;
        f.draw(batch, layout, leftEdge, top);
        return leftEdge;
    }

    /** Feathered open ink wash behind the taut fishing line (no hard dialog box!). */
    void fishingWash(float x, float y, float width, float height, float alpha) {
        image(art.inkWashStrip, x, y, width, height, alpha);
    }

    void fishingBand(float x, float y, float width, float height) {
        image(art.fishingBand, x, y, width, height, .85f);
    }

    void fishingMouseIcon(float x, float y, float height, float alpha) {
        float width = height * art.fishingMouse.getRegionWidth() / art.fishingMouse.getRegionHeight();
        image(art.fishingMouse, x, y, width, height, alpha);
    }

    float fishingMouseWidth(float height) {
        return height * art.fishingMouse.getRegionWidth() / art.fishingMouse.getRegionHeight();
    }

    void fishingKeyPrompt(String key, float center, float centerY, Color text, Color border) {
        if (inventory != null) { inventory.text("Press"); inventory.text(key); }
        float pressW = textWidth("uibold", "Press", 20f);
        float capH = 34f * textScale;
        float capW = measureKeycap(key, capH);
        float gap = 12f;
        float startX = center - (pressW + gap + capW) / 2f;
        text("uibold", "Press", startX, centerY + 8f, 20f, text);
        keycap(key, startX + pressW + gap, centerY - capH / 2f, capH, true, false, 1f);
    }

    void fishingLabel(String label, float center, float top, float size, Color color, boolean strong, boolean mouseIcon) {
        if (inventory != null) inventory.text(label);
        String fontType = strong ? "bold" : "uibold";
        float width = textWidth(fontType, label, size);
        float iconSpace = mouseIcon ? fishingMouseWidth(19f * textScale) + 8f : 0f;
        float drawSize = size;
        if (width + iconSpace > 430f) {
            drawSize = size * (430f - iconSpace) / Math.max(1f, width);
            width = textWidth(fontType, label, drawSize);
        }
        float leftX = center - (width + iconSpace) / 2f;
        if (mouseIcon) {
            float ih = 19f * textScale;
            fishingMouseIcon(leftX, top - ih + 1f, ih, 1f);
        }
        text(fontType, label, leftX + iconSpace, top, drawSize, color);
    }

    public float wrap(String text, float x, float top, float width, float size, Color color) {
        return wrap("body", text, x, top, width, size, color);
    }

    public float wrap(String type, String text, float x, float top, float width, float size, Color color) {
        if (text == null || text.isEmpty()) return 0;
        if (inventory != null) inventory.text(text);
        BitmapFont f = font(type, size);
        if (!paperMode) {
            layout.setText(f, text, shadow(color.a * .82f), width, Align.left, true);
            f.draw(batch, layout, x + 1f, top - 1.2f);
        }
        layout.setText(f, text, color, width, Align.left, true);
        f.draw(batch, layout, x, top);
        return layout.height;
    }

    public float centeredWrap(String type, String text, float x, float top, float width, float size, Color color) {
        if (text == null || text.isEmpty()) return 0;
        if (inventory != null) inventory.text(text);
        BitmapFont f = font(type, size);
        if (!paperMode) {
            layout.setText(f, text, shadow(color.a * .82f), width, Align.center, true);
            f.draw(batch, layout, x - width / 2, top - 1.2f);
        }
        layout.setText(f, text, color, width, Align.center, true);
        f.draw(batch, layout, x - width / 2, top);
        return layout.height;
    }

    public float centeredWrap(String type, String text, int shown, float x, float top, float width, float size, Color color) {
        if (shown >= text.length()) return centeredWrap(type, text, x, top, width, size, color);
        if (inventory != null) inventory.text(text);
        BitmapFont f = font(type, size);
        boolean markup = f.getData().markupEnabled;
        f.getData().markupEnabled = true;
        String hidden = "[#" + new Color(color.r, color.g, color.b, 0) + "]";
        String shownText = text.substring(0, Math.max(0, shown)).replace("[", "[[");
        String rest = text.substring(Math.max(0, shown)).replace("[", "[[");
        try {
            if (!paperMode) {
                layout.setText(f, shownText + hidden + rest, shadow(color.a * .82f), width, Align.center, true);
                f.draw(batch, layout, x - width / 2 + 1f, top - 1.2f);
            }
            layout.setText(f, shownText + hidden + rest, color, width, Align.center, true);
            f.draw(batch, layout, x - width / 2, top);
        } finally {
            f.getData().markupEnabled = markup;
        }
        return layout.height;
    }

    public void label(String text, float x, float top, Color color) { text("uibold", text, x, top, 11.5f, color); }

    public void bar(float x, float y, float width, float height, float fraction, Color color) {
        rect(x, y, width, height, paperMode ? PAPER_INK : PAPER, paperMode ? .14f : .14f);
        rect(x, y, width * MathUtils.clamp(fraction, 0, 1), height, color, 1);
    }

    private void registerButton(String label, float x, float y, float w, float h, boolean enabled) {
        if (inventory != null) {
            Vector2 a = viewport.project(new Vector2(x, y + h)), b = viewport.project(new Vector2(x + w, y));
            inventory.button(label, a.x, Gdx.graphics.getHeight() - a.y, b.x - a.x, a.y - b.y, enabled && interactive);
        }
    }

    private boolean hovered(float x, float y, float w, float h) {
        return interactive && mouse.x >= x && mouse.x <= x + w && mouse.y >= y && mouse.y <= y + h;
    }

    /** Unified Title / Pause navigation item: brass compass diamond + warm brass underline on hover/focus. */
    public boolean navItem(String label, String sub, float x, float y, float w, float h, boolean enabled, boolean secondary) {
        registerButton(label, x, y, w, h, enabled);
        int index = buttonIndex++;
        boolean focused = keyboard && index == focus;
        boolean hover = hovered(x, y, w, h);
        boolean lit = enabled && (hover || focused);
        lastHot = lit;

        float nudge = lit ? 6f : 0f;
        float fontSize = secondary ? 19.5f : 23.5f;
        float labelX = x + 22f + nudge;
        float labelTop = y + h - (sub.isEmpty() ? (h - fontSize * 0.72f) / 2f : 8f);

        if (lit) {
            diamond(x + 6f + nudge, labelTop - fontSize * 0.34f, 9f, GOLD, 1f);
        }
        String type = lit ? "bold" : "body";
        Color fg = !enabled ? MUTED : (lit ? Color.WHITE : fade(PAPER, .84f));
        float availW = w - 28f;
        float rawW = textWidth(type, label, fontSize);
        float drawSize = fontSize * Math.min(1f, availW / Math.max(1f, rawW));
        text(type, label, labelX, labelTop, drawSize, fg);
        if (lit) {
            float lineW = Math.min(availW, textWidth(type, label, drawSize) + 12f);
            horizontalGradient(labelX, labelTop - drawSize - 2f, lineW, 2f, GOLD, 1f, 0f);
        }
        if (!sub.isEmpty()) {
            text("ui", sub, labelX, labelTop - drawSize - 5f, 13f, MUTED);
        }
        if (enabled && interactive && ((hover && clicked) || (focused && activate))) {
            clicked = false; activate = false; focus = index;
            return true;
        }
        return false;
    }

    /** Primary maritime teal button on ledger paper (e.g. Install upgrade, Begin return trip). */
    public boolean tealButton(String label, String keyHint, float x, float y, float w, float h, boolean enabled) {
        registerButton(label, x, y, w, h, enabled);
        int index = buttonIndex++;
        boolean focused = keyboard && index == focus;
        boolean hover = hovered(x, y, w, h);
        boolean lit = enabled && (hover || focused);
        lastHot = lit;

        boolean wasPaper = paperMode;
        if (enabled) {
            rect(x + 1, y - 2, w - 2, 2.5f, PAPER_TEAL_DARK, .85f);
            surface(smallFill, smallEdge, x, y, w, h, lit ? PAPER_TEAL_HI : PAPER_TEAL, 1f,
                lit ? GOLD : PAPER_TEAL_DARK, lit ? .85f : 1f);
        } else {
            surface(smallFill, smallEdge, x, y, w, h, PAPER_INK, .08f, PAPER_INK, .24f);
        }

        float kw = (keyHint != null && !keyHint.isEmpty() && enabled) ? measureKeycap(keyHint, 20f) + 9f : 0f;
        float fontSize = 15.5f;
        float lblW = textWidth("uibold", label, fontSize);
        float drawSize = fontSize * Math.min(1f, (w - kw - 20f) / Math.max(1f, lblW));
        lblW = textWidth("uibold", label, drawSize);
        float startX = x + (w - (kw + lblW)) / 2f;
        if (kw > 0) {
            keycap(keyHint, startX, y + (h - 20f) / 2f, 20f, false, false, 1f);
        }
        paperMode = !enabled;
        text("uibold", label, startX + kw, y + h / 2f + drawSize * 0.36f, drawSize, enabled ? PAPER : PAPER_FAINT);
        paperMode = wasPaper;

        if (enabled && interactive && ((hover && clicked) || (focused && activate))) {
            clicked = false; activate = false; focus = index;
            return true;
        }
        return false;
    }

    /** Dark harbor chrome bar button (for docked bottom/top bars). */
    public boolean chromeButton(String label, String keyHint, float x, float y, float w, float h, boolean enabled, boolean primary) {
        registerButton(label, x, y, w, h, enabled);
        int index = buttonIndex++;
        boolean focused = keyboard && index == focus;
        boolean hover = hovered(x, y, w, h);
        boolean lit = enabled && (hover || focused);
        lastHot = lit;

        boolean wasPaper = paperMode;
        paperMode = false;
        Color fill = !enabled ? SLATE_DARK : primary ? (lit ? PAPER_TEAL_HI : PAPER_TEAL) : (lit ? PANEL : PAPER);
        float fillA = !enabled ? .45f : primary ? .95f : (lit ? .88f : .08f);
        Color edge = !enabled ? MUTED : (lit || primary) ? GOLD : PAPER;
        float edgeA = !enabled ? .18f : lit ? .92f : (primary ? .70f : .28f);
        surface(smallFill, smallEdge, x, y, w, h, fill, fillA, edge, edgeA);

        float kw = (keyHint != null && !keyHint.isEmpty()) ? measureKeycap(keyHint, 19f) + 8f : 0f;
        float fontSize = 14f;
        float lblW = textWidth("uibold", label, fontSize);
        float drawSize = fontSize * Math.min(1f, (w - kw - 18f) / Math.max(1f, lblW));
        lblW = textWidth("uibold", label, drawSize);
        float startX = x + (w - (kw + lblW)) / 2f;
        if (kw > 0) {
            keycap(keyHint, startX, y + (h - 19f) / 2f, 19f, false, false, enabled ? 1f : .5f);
        }
        text("uibold", label, startX + kw, y + h / 2f + drawSize * 0.36f, drawSize,
            !enabled ? MUTED : (lit ? MENU_IVORY : PAPER));
        paperMode = wasPaper;

        if (enabled && interactive && ((hover && clicked) || (focused && activate))) {
            clicked = false; activate = false; focus = index;
            return true;
        }
        return false;
    }

    /** Paper category/list row button with maritime teal diamond marker when selected. */
    public boolean paperCategory(String label, float x, float y, float w, float h, boolean selected) {
        registerButton(label, x, y, w, h, true);
        int index = buttonIndex++;
        boolean focused = keyboard && index == focus;
        boolean hover = hovered(x, y, w, h);
        boolean lit = hover || focused;
        lastHot = lit;

        if (selected) {
            surface(smallFill, smallEdge, x, y, w, h, PAPER_TEAL, .14f, PAPER_TEAL, .40f);
            diamond(x + 12f, y + h / 2f, 7.5f, PAPER_TEAL, 1f);
        } else if (lit) {
            surface(smallFill, smallEdge, x, y, w, h, PAPER_INK, .06f, PAPER_INK, .14f);
        }
        String type = selected ? "bold" : "body";
        float fontSize = 16.5f;
        float drawSize = fontSize * Math.min(1f, (w - 30f) / Math.max(1f, textWidth(type, label, fontSize)));
        text(type, label, x + 24f, y + h / 2f + drawSize * 0.34f, drawSize, selected || lit ? PAPER_INK : PAPER_SOFT);
        if (interactive && ((hover && clicked) || (focused && activate))) {
            clicked = false; activate = false; focus = index;
            return true;
        }
        return false;
    }

    /** Interactive selectable row region on paper (caller renders interior); returns true on click/activate. */
    public boolean paperSelectRow(String registerLabel, float x, float y, float w, float h, boolean selected, boolean enabled) {
        registerButton(registerLabel, x, y, w, h, enabled);
        int index = buttonIndex++;
        boolean focused = keyboard && index == focus;
        boolean hover = hovered(x, y, w, h);
        boolean lit = enabled && (hover || focused);
        lastHot = lit;

        if (selected) {
            surface(smallFill, smallEdge, x, y, w, h, PAPER_TEAL, .13f, PAPER_TEAL, .44f);
            diamond(x + 10f, y + h / 2f, 7.5f, PAPER_TEAL, 1f);
        } else if (lit) {
            surface(smallFill, smallEdge, x, y, w, h, PAPER_INK, .06f, PAPER_INK, .18f);
        } else {
            rect(x + 4, y, w - 8, 1f, PAPER_INK, .13f);
        }
        if (enabled && interactive && ((hover && clicked) || (focused && activate))) {
            clicked = false; activate = false; focus = index;
            return true;
        }
        return false;
    }

    /**
     * Mechanical settings row on ledger paper: returns -1 for step-left, +1 for step-right/click, 0 for no change.
     * Supports stepper (`< val >`), notched slider (fraction >= 0), and inked square checkbox (`toggle != null`).
     */
    public int paperSettingRow(String label, String value, float x, float y, float w, float h, boolean enabled,
                               float sliderFraction, Boolean checkboxState) {
        registerButton(label + ": " + value, x, y, w, h, enabled);
        int index = buttonIndex++;
        boolean focused = keyboard && index == focus;
        boolean hover = hovered(x, y, w, h);
        boolean lit = enabled && (hover || focused);
        lastHot = lit;

        if (lit) {
            surface(smallFill, smallEdge, x, y, w, h, PAPER_INK, .06f, PAPER_TEAL, .32f);
        }
        rect(x + 6, y, w - 12, 1f, PAPER_INK, .14f);

        float ctrlW = Math.min(208f, w * 0.44f);
        float ctrlX = x + w - ctrlW - 10f;
        float labelMaxW = ctrlX - (x + 12f) - 10f;
        float lblSize = Math.min(16f, h * 0.44f);
        float rawW = textWidth("bold", label, lblSize);
        float drawLblSize = lblSize * Math.min(1f, labelMaxW / Math.max(1f, rawW));
        text("bold", label, x + 12f, y + h / 2f + drawLblSize * 0.34f, drawLblSize, enabled ? PAPER_INK : PAPER_FAINT);

        float cy = y + h / 2f;
        int delta = 0;

        if (checkboxState != null) {
            float boxS = Math.min(20f, h - 10f);
            float bx = ctrlX;
            float by = cy - boxS / 2f;
            surface(smallFill, smallEdge, bx, by, boxS, boxS, PAPER_CREAM, .76f, enabled ? PAPER_INK : PAPER_FAINT, .85f);
            if (checkboxState) checkMark(bx + boxS / 2f, by + boxS / 2f, PAPER_TEAL, 1f);
            text("uibold", value, bx + boxS + 10f, cy + 5.5f, 14f, enabled ? PAPER_INK : PAPER_FAINT);
        } else if (sliderFraction >= 0f) {
            float valW = 46f;
            float trackW = Math.max(60f, ctrlW - valW - 10f);
            float trackH = 7f;
            float ty = cy - trackH / 2f;
            rect(ctrlX, ty, trackW, trackH, PAPER_INK, .16f);
            drawRectStroke(ctrlX, ty, trackW, trackH, 1f, PAPER_INK, .28f);
            float f = MathUtils.clamp(sliderFraction, 0f, 1f);
            rect(ctrlX, ty, trackW * f, trackH, enabled ? PAPER_TEAL : PAPER_FAINT, 1f);
            // Notched mechanical thumb
            float tx = ctrlX + trackW * f;
            rect(tx - 6f, cy - 8f, 12f, 16f, PAPER_CREAM, 1f);
            drawRectStroke(tx - 6f, cy - 8f, 12f, 16f, 1.8f, enabled ? PAPER_TEAL_DARK : PAPER_FAINT, 1f);
            textRight("uibold", value, ctrlX + ctrlW, cy + 5.5f, 13.5f, enabled ? PAPER_INK : PAPER_FAINT);
        } else {
            // Mechanical < value > stepper
            float stH = Math.min(30f, h - 6f);
            float sy = cy - stH / 2f;
            surface(smallFill, smallEdge, ctrlX, sy, ctrlW, stH, PAPER_CREAM, .68f, enabled ? PAPER_INK : PAPER_FAINT, .38f);
            text("uibold", "<", ctrlX + 9f, cy + 5.5f, 14f, enabled ? PAPER_TEAL : PAPER_FAINT);
            textRight("uibold", ">", ctrlX + ctrlW - 9f, cy + 5.5f, 14f, enabled ? PAPER_TEAL : PAPER_FAINT);
            float valAvail = ctrlW - 44f;
            float vs = 13.5f * Math.min(1f, valAvail / Math.max(1f, textWidth("uibold", value, 13.5f)));
            centered("uibold", value, ctrlX + ctrlW / 2f, cy + vs * 0.36f, vs, enabled ? PAPER_INK : PAPER_FAINT);
        }

        if (enabled && interactive) {
            if (hover && clicked) {
                clicked = false;
                focus = index;
                // Clicking left third of stepper decrements, otherwise increments
                if (checkboxState == null && sliderFraction < 0f && mouse.x >= ctrlX && mouse.x <= ctrlX + 34f) delta = -1;
                else delta = 1;
            } else if (focused && activate) {
                boolean leftKey = Gdx.input.isKeyJustPressed(Input.Keys.LEFT) || Gdx.input.isKeyJustPressed(Input.Keys.A);
                activate = false;
                focus = index;
                delta = leftKey ? -1 : 1;
            }
        }
        return delta;
    }

    public boolean button(String label, String sub, float x, float y, float w, float h, boolean enabled, boolean primary) {
        return button(label, sub, x, y, w, h, enabled, primary, false, 18);
    }

    boolean tab(String label, float x, float y, float w, float h, boolean selected) {
        return button(label, "", x, y, w, h, true, false, selected, 18);
    }

    private boolean button(String label, String sub, float x, float y, float w, float h, boolean enabled, boolean primary, boolean selected, float labelInset) {
        registerButton(label, x, y, w, h, enabled);
        int index = buttonIndex++;
        boolean focused = keyboard && index == focus;
        boolean hover = hovered(x, y, w, h);
        boolean emphasize = enabled && (hover || focused || primary || selected);
        lastHot = enabled && (hover || focused);
        Color fg = paperMode ? (enabled ? (emphasize ? JOURNAL_INK : PEN) : PENCIL)
            : (enabled ? (emphasize ? MENU_IVORY : PAPER) : MUTED);
        String type = paperMode ? (primary ? "uibold" : "hand") : enabled && (primary || selected) ? "uibold" : "ui";
        float baseSize = paperMode ? (primary ? 15.5f : 21f) : menuMode ? 22f : 15.5f;
        int split = label.indexOf(": ");
        boolean hasValue = split > 0 && sub.isEmpty() && !paperMode && !menuMode;
        String name = hasValue ? label.substring(0, split).stripTrailing() : label;
        float rawW = textWidth(type, name, hasValue ? 14 : baseSize);
        float labelWidth = Math.min(w - labelInset - 18, rawW);
        float size = baseSize * Math.min(1, (w - labelInset - 18) / Math.max(1, rawW));
        float top = y + h - (sub.isEmpty() ? (h - size * .74f) / 2f : 10f);
        if (paperMode || hasValue) rect(x + 12, y, w - 24, 1, paperMode ? PEN : MUTED, paperMode ? .14f : .1f);
        if (!paperMode) {
            boolean lit = enabled && (hover || focused);
            if (menuMode) {
                if (lit) diamond(x + labelInset - 11, top - size * .36f, 9, GOLD, 1);
            } else if (!hasValue || lit) {
                surface(smallFill, smallEdge, x, y, w, h, lit ? PANEL : SLATE_DARK, lit ? .90f : hasValue ? .0f : .72f,
                    lit || primary && enabled || selected ? GOLD : PAPER, lit ? .80f : primary && enabled || selected ? .55f : CoastalStyle.HAIRLINE);
            }
        } else if (enabled && (hover || focused)) {
            surface(smallFill, smallEdge, x, y, w, h, PAPER_TEAL, .10f, PAPER_TEAL, .32f);
        }
        if (hasValue) {
            String value = label.substring(split + 2);
            float available = w * .44f - 24;
            float valueSize = 14 * Math.min(1, available / Math.max(1, textWidth("uibold", value, 14)));
            text(type, name, x + 18, top, 14, fg);
            text("uibold", value, x + w * .56f, top, valueSize, enabled ? TEAL : MUTED);
        } else {
            text(type, label, x + labelInset, top, size, fg);
        }
        if (!sub.isEmpty()) text("ui", sub, x + labelInset, menuMode ? top - size - 3 : y + 19, 12.5f, paperMode ? PENCIL : menuMode ? SAND : MUTED);
        if (enabled && (paperMode ? selected || focused : selected && !menuMode)) {
            Color ink = paperMode ? (selected ? JOURNAL_INK : PEN) : (selected ? GOLD : MENU_IVORY);
            rect(x + labelInset, y + 5, Math.min(labelWidth, selected ? 112 : 56), 2, ink, 1);
        }
        if (enabled && interactive && ((hover && clicked) || (focused && activate))) {
            clicked = false; activate = false; focus = index;
            return true;
        }
        return false;
    }

    public void key(String key, float x, float y, Color color) {
        keycap(key, x, y, 24f, color == GOLD, paperMode, color.a);
    }

    public void fishIcon(float x, float y, float size, Color color) {
        fishSketch(Fish.Species.SARDINE, x - size * 1.1f, y, size * 2.2f, Color.WHITE);
    }

    public void stormIcon(float x, float y, float size, Color color) {
        circle(x, y, size * .32f, color, 1);
        circle(x + size * .3f, y + size * .14f, size * .38f, color, 1);
        circle(x + size * .63f, y, size * .28f, color, 1);
        for (int i = 0; i < 3; i++) line(x + i * size * .25f, y - size * .42f, x + i * size * .25f - size * .12f, y - size * .64f, 2, color, .8f);
    }

    public void rainSplash(float alpha, float phase, Color tint) {
        if (alpha <= 0f) return;
        batch.setShader(splashShader);
        splashShader.setUniformf("u_screen", Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        splashLayer(alpha, phase, tint, false);
        splashLayer(alpha, (phase + .5f) % 1f, tint, true);
        batch.setShader(null);
    }

    private void splashLayer(float alpha, float phase, Color tint, boolean mirrored) {
        float w = viewport.getWorldWidth(), h = viewport.getWorldHeight(), zw = w * 1.2f, zh = h * 1.2f;
        batch.setColor(tint.r, tint.g, tint.b, Math.min(alpha, 1f) * .75f * (1f - Math.abs(2f * phase - 1f)));
        batch.draw(rainSplashTexture, left() - (zw - w) / 2, bottom() - (zh - h) * phase, zw, zh,
            0, 0, rainSplashTexture.getWidth(), rainSplashTexture.getHeight(), mirrored, false);
    }

    public void inkRule(float x, float y, float width, Color color, float alpha) {
        for (int i = 0; i < 12; i++) {
            line(x + width * i / 12, y + MathUtils.sin(i * 1.7f) * .45f,
                x + width * (i + 1) / 12, y + MathUtils.sin((i + 1) * 1.7f) * .45f, 1, color, alpha);
        }
    }

    public void menuStyle(boolean value) { menuMode = value; if (value) paperMode = false; }

    public void dim(float alpha) { rect(left(), bottom(), viewport.getWorldWidth(), viewport.getWorldHeight(), INK, alpha); }

    public void logo(float x, float y, float width) { logo(x, y, width, 0); }

    public void logo(float x, float y, float width, float shade) {
        float height = width * art.logo.getRegionHeight() / art.logo.getRegionWidth();
        if (shade > 0) {
            batch.setColor(1, 1, 1, shade);
            batch.draw(logoShadowTexture, x - width * .08f, y - height * .35f, width * 1.16f, height * 1.7f);
            batch.setColor(SHADOW.r, SHADOW.g, SHADOW.b, .65f * shade);
            batch.draw(art.logo, x + 1.5f, y - 2, width, height);
        }
        image(art.logo, x, y, width, height, 1);
    }

    public void journal(float x, float y, float w, float h) {
        dim(CoastalStyle.SHEET_DIM);
        image(art.book, x, y, w, h, 1);
        paperMode = true;
        menuMode = false;
    }

    public void paper(float x, float y, float w, float h) {
        dim(CoastalStyle.SHEET_DIM);
        image(art.paper, x, y, w, h, 1);
        paperMode = true;
        menuMode = false;
    }

    public boolean journalChoice(String label, float x, float y, float w, float h, boolean selected) {
        return button(label, "", x, y, w, h, true, false, selected, 94);
    }

    public float handWrap(String text, float x, float top, float width, float size, Color color) {
        if (inventory != null) inventory.text(text);
        BitmapFont f = font("hand", size);
        layout.setText(f, text, color, width, Align.left, true);
        f.draw(batch, layout, x, top);
        return layout.height;
    }

    public void inkIcon(String kind, float x, float y, float size, Color c, float alpha) {
        if (kind.equals("alert-bird")) {
            float middle = x + size * .5f, low = y + size * .32f, high = y + size * .62f, stroke = size * .09f;
            line(x + size * .08f, y + size * .54f, x + size * .32f, high, stroke, c, alpha);
            line(x + size * .32f, high, middle, low, stroke, c, alpha);
            line(middle, low, x + size * .68f, high, stroke, c, alpha);
            line(x + size * .68f, high, x + size * .92f, y + size * .54f, stroke, c, alpha);
            return;
        }
        TextureRegion region = art.icon(kind);
        float scale = size / Math.max(region.getRegionWidth(), region.getRegionHeight());
        float w = region.getRegionWidth() * scale, h = region.getRegionHeight() * scale;
        batch.setColor(c.r, c.g, c.b, MathUtils.clamp(alpha * c.a, 0, 1));
        batch.draw(region, x + (size - w) / 2, y + (size - h) / 2, w, h);
    }

    public void fishSketch(Fish.Species species, float x, float y, float w, Color color) {
        TextureRegion region = art.fish(species);
        float scale = Math.min(w / region.getRegionWidth(), w * .46f / region.getRegionHeight());
        float width = region.getRegionWidth() * scale, height = region.getRegionHeight() * scale;
        batch.setColor(1, 1, 1, MathUtils.clamp(color.a, 0, 1));
        batch.draw(region, x + (w - width) / 2, y - height / 2, width, height);
    }

    public void vignette(float strength) {
        float x = left(), y = bottom(), w = viewport.getWorldWidth(), h = viewport.getWorldHeight();
        for (int i = 0; i < 20; i++) {
            float alpha = strength * (1 - i / 20f) * .045f;
            rect(x + i * 7, y, 7, h, INK, alpha * 8);
            rect(x + w - 7 - i * 7, y, 7, h, INK, alpha * 8);
            rect(x, y + i * 5, w, 5, INK, alpha * 6);
            rect(x, y + h - 5 - i * 5, w, 5, INK, alpha * 6);
        }
    }

    public void dispose() {
        roundTexture.dispose(); smallRoundTexture.dispose(); ringTexture.dispose(); smallRingTexture.dispose();
        circleRing.dispose(); diamondTexture.dispose(); starTexture.dispose(); logoShadowTexture.dispose();
        skyScrimTexture.dispose(); emergencyVeil.dispose();
        batch.dispose(); body.dispose(); bold.dispose(); display.dispose(); hand.dispose();
        uiBody.dispose(); uiBold.dispose();
        pixel.dispose(); disk.dispose(); cursor.dispose(); art.dispose();
        rainSplashTexture.dispose(); splashShader.dispose();
    }
}
