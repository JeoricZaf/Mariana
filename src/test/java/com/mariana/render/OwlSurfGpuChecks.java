package com.mariana.render;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.lwjgl.opengl.GL43.*;

/** Runs the live village surf functions and the pinned OWL reference in one GL dispatch. */
public final class OwlSurfGpuChecks extends ApplicationAdapter {
    private static final int STRIDE = 24;
    private static final int COUNT = 32 * 24 * 12 * 7;
    private static final float TOLERANCE = 0.00006f;
    private static final String[] FIELDS = {
        "height", "push.x", "push.z", "grad.x", "grad.z", "foam", "breaking", "phase",
        "dir.x", "dir.z", "density", "footprint", "cover", "shade", "foamHeight", "swash",
        "color.r", "color.g", "color.b", "bubbles", "trough"
    };
    private static final String INPUTS = """
        uniform int profile;
        uniform int deviation;
        uniform float roughness;
        float checkDepth(vec2 p) {
            if (profile == 4) return shoreDepth(p);
            if (profile == 3) return 2.1;
            vec2 axis = profile == 0 ? vec2(1, 0) :
                        (profile == 1 ? normalize(vec2(.6, .8)) : normalize(vec2(.9, -.4)));
            float crossShore = dot(p, axis);
            float alongShore = dot(p, vec2(-axis.y, axis.x));
            if (profile != 2) return max(0.0, crossShore * (profile == 0 ? .068 : .11));
            return max(0.0, .07 * crossShore + .001 * crossShore * crossShore + .45 * sin(alongShore * .09) - 1.0);
        }
        """;
    private static final String KERNEL = """
        layout(local_size_x = 64) in;
        layout(std430, binding = 0) writeonly buffer Results { vec4 values[]; };
        const float waveHs = 1.6484204;
        const vec2 windDir = vec2(.8660254, -.5);

        void main() {
            uint i = gl_GlobalInvocationID.x;
            int x = int(i % 32u), z = int(i / 32u % 24u), t = int(i / 768u % 12u), f = int(i / 9216u);
            float span = deviation == 2 ? 85.0 : 48.0;
            vec2 p = vec2(-3.7 + float(x) * 3.63, mix(-span, span, float(z) / 23.0));
            float time = float(t) * 1.135 + float(z) * .023;
            const float footprints[7] = float[7](.005, .017, .05, .125, .42, .85, 2.0);
            float pix = footprints[f];
            float angle = float(z) * .17;
            vec2 dx = pix * 2.0 * vec2(cos(angle), sin(angle));
            vec2 dy = pix * .5 * vec2(-sin(angle), cos(angle)) + dx * .3;
            float fp = owlFoamFootprint(dx, dy);
            float refFp = sqrt(abs(dx.x * dy.y - dx.y * dy.x));

            WaterSurf s = waterSurf(p, time, roughness);
            RefWaterSurf ref = refwaterSurf(p, time);
            bool undefinedTrough = any(isnan(ref.grad));
            if (undefinedTrough) {
                float h = checkDepth(p);
                float h0 = clamp(1.5613 * uSurf.y * uSurf.y * .06, 3.0, 14.0);
                float tau = 2.0 * sqrt(h / 9.81) / 0.068;
                float vary = 0.6 * sin(dot(p, vec2(.031, -.024))) + 0.4 * sin(dot(p, vec2(-.013, .041)));
                float psi = 6.2831853 * (time + tau) / uSurf.y + vary;
                if (h >= h0 && (0.5 + 0.5 * cos(psi)) == 0.0) {
                    // OWL's unmodified pow(0, 0) is undefined. Use the linear crest derivative
                    // to derive the expected finite normal and report this comparison separately.
                    vec2 a = vec2(1.5, 0.0);
                    vec2 g = vec2(checkDepth(p+a.xy)-checkDepth(p-a.xy), checkDepth(p+a.yx)-checkDepth(p-a.yx))/3.0;
                    float H = min(uSurf.x * pow(h0 / max(h, .05), .25) * smoothstep(h0 * 1.8, h0, h), uSurf.z * h);
                    vec2 phaseGrad = (6.2831853 / uSurf.y) / (.068 * sqrt(9.81 * max(h, .05))) * g;
                    ref.grad = H * (-.5 * sin(psi)) * phaseGrad * smoothstep(0.0, .35, h);
                }
            }
            if (deviation == 2) {
                float u = clamp((abs(p.y) - 50.0) / 22.0, 0.0, 1.0);
                float taper = 1.0 - u * u * (3.0 - 2.0 * u);
                ref.height *= taper;
                ref.push *= taper;
                ref.grad *= taper;
                ref.foam *= taper;
                ref.breaking *= taper;
            }
            float density = waterSurfFoamDensity(s), refDensity = refwaterSurfFoamDensity(ref);
            float h = max(checkDepth(p), 0.0);
            float swash = clamp(owlSwashFoamDensity(p, h, time, OWL_WAVE_HS, shoreSurfHeight(roughness)), 0.0, 1.0);
            float refSwash = 0.0;
            if (h < 2.5) {
                float sh = 1.0 - h / 2.5;
                float phase = h * 5.0 + time * 1.5 + 5.0 * refwaterNoise(p * 0.12);
                float band = pow(sin(phase) * 0.5 + 0.5, 3.0);
                refSwash = clamp(sh * sh * (0.2 + 0.8 * band) * clamp(max(waveHs, uSurf.x) * 1.5, 0.3, 1.0) * uSurf.w, 0.0, 1.0);
            }
            float background = max(swash, float(x % 4) * .115);
            float refBackground = max(refSwash, float(x % 4) * .115);
            WaterFoam fl = owlShoreFoam(p, s, density, background, fp);
            RefWaterFoam rfl = refwaterFoamLayer(p, windDir, refBackground, 0.0, refFp);
            RefWaterFoam fs = refwaterFoamLayer(refwaterSurfFoamPos(p, ref), ref.dir, refDensity, 0.0,
                                                refFp * max(uSurfFoam.z, 0.05));
            if (fs.cover > rfl.cover) rfl = fs;
            float bubbles = max(background, density), refBubbles = max(refBackground, refDensity);

            vec3 vx = vec3(dx.x, pix * .13, dx.y), vy = vec3(dy.x, pix * .047, dy.y);
            vec3 N = normalize(vec3(-s.grad.x, 1, -s.grad.y));
            vec3 refN = normalize(vec3(-ref.grad.x, 1, -ref.grad.y));
            // Vary the injected pixel-height differences with the measured foam-layer height.
            vec3 Nf = waterBumpNormal(N, vx, vy, fl.height * .19, fl.height * -.1);
            vec3 rNf = refwaterBumpNormal(refN, vx, vy, rfl.height * .19, rfl.height * -.1);
            vec3 V = normalize(vec3(.25, .58, -.12)), L = normalize(vec3(.3958, .7880, .4716));
            vec3 sun = vec3(3.4, 2.9, 2.5), amb = vec3(.13, .22, .31);
            vec3 refl = vec3(.41, .56, .7), refr = vec3(.67, .42, .22);
            float thick = h * .74, lost = pix * .02;
            vec3 col = owlShoreShade(N, Nf, V, L, sun, amb, refl, refr, thick, s.height,
                                      fl, bubbles, lost, p, fp, time);
            RefWaterMaterial m = RefWaterMaterial(vec3(.34, .05, .05), (vec3(13, 134, 208) / 255.0) * .045,
                                                  (vec3(40, 224, 180) / 255.0) * .5, 1.5, .1052253831, vec3(.92), 1.0);
            float crest = clamp(ref.height / (.6 * waveHs + .05) + .2, 0.0, 1.0);
            float alpha = sqrt(refwaterAlpha2(m.roughness, lost));
            float glitter = refwaterGlints(p, refFp, time, refwaterGlintChance(refN, V, L, alpha * alpha));
            vec3 rcol = refwaterShadeFoam(refN, rNf, V, L, sun, amb, refl * .8, refr, thick, crest,
                                          rfl.cover, rfl.shade, refBubbles, glitter, lost, m);

            uint j = i * 12;
            values[j]     = vec4(s.height, s.push, s.grad.x);
            values[j + 1] = vec4(s.grad.y, s.foam, s.breaking, s.phase);
            values[j + 2] = vec4(s.dir, density, fp);
            values[j + 3] = vec4(fl.cover, fl.shade, fl.height, swash);
            values[j + 4] = vec4(col, bubbles);
            values[j + 5] = vec4(float(undefinedTrough), 0, 0, 0);
            values[j + 6] = vec4(ref.height, ref.push, ref.grad.x);
            values[j + 7] = vec4(ref.grad.y, ref.foam, ref.breaking, ref.phase);
            values[j + 8] = vec4(ref.dir, refDensity, refFp);
            values[j + 9] = vec4(rfl.cover, rfl.shade, rfl.height, refSwash);
            values[j + 10] = vec4(rcol, refBubbles);
            values[j + 11] = vec4(float(undefinedTrough), 0, 0, 0);
        }
        """;

    @Override public void create() {
        System.out.println(glGetString(GL_RENDERER) + " / " + glGetString(GL_VERSION));
        String coast = Gdx.files.internal("shaders/coast.glsl").readString();
        // Redirect the production depth entry point to exercise other profiles. Profile 4
        // forwards back to the untouched runtime sampler, bound to WaterCoast's real texture.
        String production = Gdx.files.internal("shaders/owl_surf.glsl").readString()
            .replace("shoreDepth(", "checkDepth(");
        Path pinned = Path.of("third-party-sources", "ocean-water-lab");
        String reference;
        try {
            reference = Files.readString(pinned.resolve("water_surf.glsl")) + "\n"
                      + Files.readString(pinned.resolve("water_shading.glsl"));
        } catch (IOException e) {
            throw new IllegalStateException("Run from the repo root with the pinned OWL sources present", e);
        }
        // Namespace only. The original reference function bodies are compiled untouched.
        reference = reference.replaceAll("\\b(water[A-Z]\\w*|Water[A-Z]\\w*|WATER_PI|WATER_F0)\\b", "Ref$1")
            .replace("Refwater", "refwater");
        String source = "#version 430\n" + coast + INPUTS + production + "\n"
            + "#define WATER_SURF_DEPTH(p) checkDepth(p)\n#define WATER_SURF_SLOPE 0.068\n"
            + reference + KERNEL;
        // The production slope is a GLSL constant; the reference accepts the value as a preprocessor macro.
        int program = SpectralOcean.computeSource(source);
        int output = glGenBuffers();
        WaterCoast terrain = new WaterCoast();
        try {
            glBindBuffer(GL_SHADER_STORAGE_BUFFER, output);
            glBufferData(GL_SHADER_STORAGE_BUFFER, (long) COUNT * STRIDE * 2 * Float.BYTES, GL_DYNAMIC_READ);
            glBindBufferBase(GL_SHADER_STORAGE_BUFFER, 0, output);
            glUseProgram(program);
            terrain.bindCompute(program);
            glUniform4f(glGetUniformLocation(program, "uSurfFoam"), .5f, .6f, 1f, .4f);
            for (int profile = 0; profile < 5; profile++) {
                compare(program, profile, 0, 1, 2.4f, 9.5f, "preset with 0.068 slope");
            }
            compare(program, 4, 1, 0, .16f, 6.5f, "weather, calm");
            compare(program, 4, 1, .5f, 1.3918341f, 8.149778f, "weather, intermediate");
            compare(program, 4, 2, 1, 2.4f, 9.5f, "village end taper");
            if (glGetError() != GL_NO_ERROR) throw new AssertionError("OpenGL error during parity check");
        } finally {
            glUseProgram(0);
            terrain.dispose();
            glDeleteBuffers(output);
            glDeleteProgram(program);
        }
        System.out.println("PASS OWL surf parity");
        Gdx.app.exit();
    }

    private static void compare(int program, int profile, int deviation, float roughness,
                                float height, float period, String label) {
        glUniform1i(glGetUniformLocation(program, "profile"), profile);
        glUniform1i(glGetUniformLocation(program, "deviation"), deviation);
        glUniform1f(glGetUniformLocation(program, "roughness"), roughness);
        glUniform4f(glGetUniformLocation(program, "uSurf"), height, period, .8f, 1.4f);
        glDispatchCompute(COUNT / 64, 1, 1);
        glMemoryBarrier(GL_BUFFER_UPDATE_BARRIER_BIT);
        float[] gpu = new float[COUNT * STRIDE * 2];
        glGetBufferSubData(GL_SHADER_STORAGE_BUFFER, 0, gpu);
        float[] max = new float[FIELDS.length];
        int[] worst = new int[FIELDS.length];
        int surf = 0, troughs = 0;
        float troughError = 0;
        for (int i = 0; i < COUNT; i++) {
            int base = i * STRIDE * 2;
            if (gpu[base + 10] > .01f) surf++;
            boolean trough = gpu[base + 20] > 0;
            if (trough) troughs++;
            for (int j = 0; j < FIELDS.length; j++) {
                float actual = gpu[base + j], expected = gpu[base + STRIDE + j];
                float error = Math.abs(actual - expected);
                if (!Float.isFinite(error)) {
                    throw new AssertionError(label + " " + FIELDS[j] + " nonfinite at sample " + i + " actual=" + actual + " expected=" + expected);
                }
                if (trough) troughError = Math.max(troughError, error);
                if (!trough && error > max[j]) {
                    max[j] = error;
                    worst[j] = i;
                }
            }
        }
        System.out.printf(Locale.ROOT, "%s | profile=%d | n=%d | surfDensity>.01=%d | H=%.6f T=%.6f%n",
                          label, profile, COUNT, surf, height, period);
        System.out.printf(Locale.ROOT, "  undefined OWL linear troughs=%d finite-limit maxAbs=%.7g%n", troughs, troughError);
        boolean failed = troughError > TOLERANCE;
        for (int j = 0; j < max.length; j++) {
            int base = worst[j] * STRIDE * 2;
            System.out.printf(Locale.ROOT, "  %-12s maxAbs=%-13.7g sample=%-5d actual=%.8g OWL=%.8g%n",
                              FIELDS[j], max[j], worst[j], gpu[base + j], gpu[base + STRIDE + j]);
            failed |= max[j] > TOLERANCE;
        }
        if (failed) throw new AssertionError("OWL parity exceeded tolerance " + TOLERANCE);
    }

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Mariana OWL surf parity");
        config.setWindowedMode(64, 64);
        config.setInitialVisible(false);
        config.disableAudio(true);
        new Lwjgl3Application(new OwlSurfGpuChecks(), config);
    }
}

