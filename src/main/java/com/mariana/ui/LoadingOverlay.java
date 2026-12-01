package com.mariana.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

/**
 * Dynamically assembled, reusable loading screen overlay for Mariana.
 *
 * <p>Components are composed procedurally at render time so the screen adapts to any viewport
 * resolution and can be adjusted independently:
 * <ul>
 *   <li>Pure black backdrop ({@code #000000})</li>
 *   <li>Centered sea-ink radial glow ({@code rgba(16, 35, 46, 0.42)} fading to transparent at 82%)</li>
 *   <li>Optional centered Mariana logo ({@code assets/coastal/mariana-logo.png})</li>
 *   <li>Bottom-right 3-line seafoam wave indicator ({@code #91C7BB}) moving uniformly in lockstep</li>
 * </ul>
 */
public final class LoadingOverlay implements Disposable {
    private static final float GLOW_R = 16f / 255f;
    private static final float GLOW_G = 35f / 255f;
    private static final float GLOW_B = 46f / 255f;
    private static final float GLOW_MAX_ALPHA = 0.42f;
    private static final float GLOW_FALLOFF_RADIUS = 0.82f;

    private static final float WAVE_R = 145f / 255f;
    private static final float WAVE_G = 199f / 255f;
    private static final float WAVE_B = 187f / 255f;
    private static final float[] WAVE_ROW_ALPHAS = {0.90f, 0.58f, 0.32f};
    private static final float WAVE_AMP_RATIO = 1.8f / 22f;
    private static final float WAVE_FREQ = 0.24f;
    private static final float WAVE_SPEED = 2.2f;
    private static final int WAVE_SEGMENTS = 44;

    private static final float LOGO_OPACITY = 0.92f;

    private final Matrix4 projection = new Matrix4();
    private SpriteBatch batch;
    private ShapeRenderer shapes;
    private Texture pixel;
    private Texture glowTexture;
    private Texture ownedLogoTexture;
    private TextureRegion logoRegion;

    /** Creates an overlay that lazily loads {@code assets/coastal/mariana-logo.png} when needed. */
    public LoadingOverlay() {
    }

    /** Creates an overlay reusing an existing logo region (caller retains ownership). */
    public LoadingOverlay(TextureRegion sharedLogo) {
        this.logoRegion = sharedLogo;
    }

    /** Renders the loading overlay driven by {@code state}. */
    public void render(LoadingTransition state, int width, int height) {
        if (state == null || !state.active() || width <= 0 || height <= 0) return;
        render(
            state.backdropAlpha(),
            state.glowAlpha(),
            state.indicatorAlpha(),
            state.logoAlpha(),
            state.elapsed(),
            width,
            height
        );
    }

    /** Renders the loading overlay with explicit channel alphas and animation clock. */
    public void render(
        float backdropAlpha,
        float glowAlpha,
        float indicatorAlpha,
        float logoAlpha,
        float timeSeconds,
        int width,
        int height
    ) {
        if (width <= 0 || height <= 0) return;
        if (backdropAlpha <= 0.001f && glowAlpha <= 0.001f && indicatorAlpha <= 0.001f && logoAlpha <= 0.001f) {
            return;
        }
        ensureResources();
        projection.setToOrtho2D(0, 0, width, height);

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        batch.setProjectionMatrix(projection);
        batch.begin();
        if (backdropAlpha > 0.001f) {
            batch.setColor(0f, 0f, 0f, clamp01(backdropAlpha));
            batch.draw(pixel, 0f, 0f, width, height);
        }
        if (glowAlpha > 0.001f) {
            batch.setColor(1f, 1f, 1f, clamp01(glowAlpha));
            batch.draw(glowTexture, 0f, 0f, width, height);
        }
        if (logoAlpha > 0.001f) {
            TextureRegion logo = resolveLogo();
            if (logo != null) {
                float targetW = Math.min(width * 0.34f, 420f);
                float aspect = (float) logo.getRegionHeight() / Math.max(1f, logo.getRegionWidth());
                float targetH = targetW * aspect;
                float x = (width - targetW) * 0.5f;
                float y = (height - targetH) * 0.5f;
                batch.setColor(1f, 1f, 1f, clamp01(logoAlpha) * LOGO_OPACITY);
                batch.draw(logo, x, y, targetW, targetH);
            }
        }
        batch.setColor(Color.WHITE);
        batch.end();

        if (indicatorAlpha > 0.001f) {
            drawWaveIndicator(width, height, timeSeconds, clamp01(indicatorAlpha));
        }
    }

    private void drawWaveIndicator(int width, int height, float timeSeconds, float alpha) {
        float scale = Math.max(0.85f, Math.min(2.0f, height / 720f));
        float boxW = 48f * scale;
        float boxH = 22f * scale;
        float marginRight = 24f * scale;
        float marginBottom = 20f * scale;
        float originX = width - marginRight - boxW;
        float originY = marginBottom;
        float amp = boxH * WAVE_AMP_RATIO;
        float halfThickness = Math.max(0.75f, 0.72f * scale);

        shapes.setProjectionMatrix(projection);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        // Top-to-bottom rows in screen space (Y-up in LibGDX): highest Y is top row.
        float[] rowY = {
            originY + boxH * (16.5f / 22f),
            originY + boxH * (11.0f / 22f),
            originY + boxH * (5.5f / 22f)
        };

        for (int row = 0; row < rowY.length; row++) {
            float baseAlpha = WAVE_ROW_ALPHAS[row] * alpha;
            float baseY = rowY[row];
            float prevX = 0f;
            float prevY = 0f;
            for (int i = 0; i <= WAVE_SEGMENTS; i++) {
                float u = (float) i / WAVE_SEGMENTS;
                float sampleX = 2f + u * 44f;
                float x = originX + (sampleX / 48f) * boxW;
                float y = baseY + (float) Math.sin(sampleX * WAVE_FREQ - timeSeconds * WAVE_SPEED) * amp;
                if (i > 0) {
                    float midU = (i - 0.5f) / WAVE_SEGMENTS;
                    float segAlpha = baseAlpha * edgeTaper(midU);
                    if (segAlpha > 0.002f) {
                        shapes.setColor(WAVE_R, WAVE_G, WAVE_B, segAlpha);
                        shapes.rectLine(prevX, prevY, x, y, halfThickness * 2f);
                    }
                }
                prevX = x;
                prevY = y;
            }
        }
        shapes.end();
    }

    private static float edgeTaper(float u) {
        if (u < 0.18f) return u / 0.18f;
        if (u > 0.82f) return (1f - u) / 0.18f;
        return 1f;
    }

    private void ensureResources() {
        if (batch == null) batch = new SpriteBatch();
        if (shapes == null) shapes = new ShapeRenderer();
        if (pixel == null) {
            Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            pm.setColor(Color.WHITE);
            pm.fill();
            pixel = new Texture(pm);
            pm.dispose();
        }
        if (glowTexture == null) {
            glowTexture = buildRadialGlowTexture(256, 256);
        }
    }

    private TextureRegion resolveLogo() {
        if (logoRegion != null) return logoRegion;
        if (Gdx.files == null || !Gdx.files.internal("assets/coastal/mariana-logo.png").exists()) {
            return null;
        }
        Pixmap pixels = new Pixmap(Gdx.files.internal("assets/coastal/mariana-logo.png"));
        ownedLogoTexture = new Texture(pixels, true);
        ownedLogoTexture.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        int left = pixels.getWidth(), top = pixels.getHeight(), right = 0, bottom = 0;
        for (int py = 0; py < pixels.getHeight(); py++) {
            for (int px = 0; px < pixels.getWidth(); px++) {
                if ((pixels.getPixel(px, py) & 255) > 16) {
                    left = Math.min(left, px);
                    top = Math.min(top, py);
                    right = Math.max(right, px);
                    bottom = Math.max(bottom, py);
                }
            }
        }
        logoRegion = right >= left && bottom >= top
            ? new TextureRegion(ownedLogoTexture, left, top, right - left + 1, bottom - top + 1)
            : new TextureRegion(ownedLogoTexture);
        pixels.dispose();
        return logoRegion;
    }

    private static Texture buildRadialGlowTexture(int width, int height) {
        Pixmap pm = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        float cx = (width - 1) * 0.5f;
        float cy = (height - 1) * 0.5f;
        for (int y = 0; y < height; y++) {
            float dy = (y - cy) / cy;
            for (int x = 0; x < width; x++) {
                float dx = (x - cx) / cx;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float t = Math.max(0f, Math.min(1f, 1f - dist / GLOW_FALLOFF_RADIUS));
                float a = GLOW_MAX_ALPHA * t * t;
                pm.setColor(GLOW_R, GLOW_G, GLOW_B, a);
                pm.drawPixel(x, y);
            }
        }
        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return tex;
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    @Override
    public void dispose() {
        if (batch != null) { batch.dispose(); batch = null; }
        if (shapes != null) { shapes.dispose(); shapes = null; }
        if (pixel != null) { pixel.dispose(); pixel = null; }
        if (glowTexture != null) { glowTexture.dispose(); glowTexture = null; }
        if (ownedLogoTexture != null) { ownedLogoTexture.dispose(); ownedLogoTexture = null; logoRegion = null; }
    }
}
