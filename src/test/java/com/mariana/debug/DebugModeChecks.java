package com.mariana.debug;

import com.mariana.model.GameSession;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class DebugModeChecks {
    public static void verify() throws Exception {
        options(); script(); scriptBoundariesRejected(); scenarioResetDoesNotRetainSessionState();
        frozenFramesDoNotAdvance(); stepCountHasExactTickCount(); invalidLiveDeltasDoNotPoisonClock(); telemetry();
    }
    private static void options() {
        DebugOptions defaults = DebugOptions.parse(new String[0]);
        check(!defaults.debug() && !defaults.smoke() && defaults.width() == 1440 && defaults.height() == 810, "normal defaults");
        reject(() -> DebugOptions.parse(new String[]{"--debug-script", "x"}));
        for (String option : new String[]{"--smoke", "--save-dir", "--screenshots"}) {
            String[] args = option.equals("--smoke") ? new String[]{"--debug", option} : new String[]{option, "x", "--debug"};
            reject(() -> DebugOptions.parse(args));
        }
        reject(() -> DebugOptions.parse(new String[]{"--size"}));
    }
    private static void script() {
        String script = "{\"version\":1,\"commands\":[{\"action\":\"scenario\",\"name\":\"rough\"},{\"action\":\"overlay\",\"name\":\"water\",\"enabled\":true},{\"action\":\"step\",\"count\":180},{\"action\":\"capture\"},{\"action\":\"quit\"}]}";
        check(DebugScript.parse(script).commands().size() == 5, "valid fixture");
        reject(() -> DebugScript.parse("{version:1,commands:[{action:quit}]}"));
        reject(() -> DebugScript.parse(script + " garbage"));
        for (String invalid : new String[]{script.replace("rough", "invalid"), script.replace("\"capture\"", "\"invalid\""),
                script.replace("\"count\":180", "\"count\":1.5"), script.replace("\"count\":180", "\"count\":601"),
                script.replace("true", "\"true\""), script.replace("\"version\":1", "\"version\":3"),
                script.replace("\"count\":180", "\"count\":180,\"bad\":1"), script.replace(",{\"action\":\"quit\"}", "")})
            reject(() -> DebugScript.parse(invalid));
        reject(() -> DebugScript.parse(" ".repeat(65537)));
        reject(() -> DebugScript.parse("{\"version\":1,\"commands\":[" + "{\"action\":\"capture\"},".repeat(128) + "{\"action\":\"quit\"}]}"));
    }
    private static void scriptBoundariesRejected() {
        String prefix = "{\"version\":1,\"commands\":[";
        String capture = "{\"action\":\"capture\"},";
        String quit = "{\"action\":\"quit\"}]}";
        check(DebugScript.parse(prefix + capture.repeat(127) + quit).commands().size() == 128, "128 commands accepted");
        reject(() -> DebugScript.parse(prefix + capture.repeat(128) + quit));
        for (String value : new String[]{"0", "601", "1.5", "\"1\"", "true", "NaN", "Infinity", "1e999"})
            reject(() -> DebugScript.parse(prefix + "{\"action\":\"step\",\"count\":" + value + "}," + quit));
        for (String document : new String[]{"{\"commands\":[{\"action\":\"quit\"}]}",
                "{\"version\":\"1\",\"commands\":[{\"action\":\"quit\"}]}",
                prefix + "{\"action\":\"overlay\",\"name\":\"water\",\"enabled\":1}," + quit,
                prefix + "{\"action\":\"overlay\",\"name\":\"water\"}," + quit})
            reject(() -> DebugScript.parse(document));
        try {
            DebugScript.parse(prefix + capture + "{\"action\":\"unknown\"}," + quit);
            throw new AssertionError("Unknown action accepted");
        } catch (IllegalArgumentException expected) { check(expected.getMessage().contains("Command 1"), "error identifies command index"); }
    }
    private static void scenarioResetDoesNotRetainSessionState() throws Exception {
        DebugController controller = new DebugController();
        check(controller.session().practiceMode() && controller.session().phase() == GameSession.Phase.PLAYING, "fresh practice");
        GameSession old = controller.session();
        old.tick(1, 0, 0, false);
        check(controller.reset("calm") != old && controller.session().timeRemaining() > old.timeRemaining(), "fresh reset");
        Path save = Files.createTempFile("debug-save", ".properties");
        Files.writeString(save, "sentinel");
        try { controller.session().save(save); throw new AssertionError("practice save accepted"); }
        catch (IOException expected) { check(Files.readString(save).equals("sentinel"), "campaign sentinel"); }
        finally { Files.deleteIfExists(save); }
        controller.cycleScenario(); check(controller.scenario() == DebugScenario.ROUGH && controller.session().dayNumber() == 5, "rough cycle");
        controller.cycleScenario(); check(controller.scenario() == DebugScenario.FISHING && controller.session().dayNumber() == 1, "fishing cycle");
        controller.cycleScenario(); check(controller.scenario() == DebugScenario.CALM, "calm cycle");
        reject(() -> controller.reset("invalid"));
        controller.setOverlay("water", true); controller.setOverlay("water", true); check(controller.overlay("water"), "overlay idempotent");
        GameSession first = controller.reset("rough");
        float initialTime = first.timeRemaining(), initialFlood = first.flood(), initialHeat = first.heat();
        first.tick(2, 0, 0, false);
        GameSession second = controller.reset("rough");
        check(second != first && second.seed() == DebugController.SEED && second.dayNumber() == 5
                && second.timeRemaining() == initialTime && second.flood() == initialFlood && second.heat() == initialHeat,
                "same scenario and seed reproduce fresh model observations");
        GameSession unchanged = controller.session();
        reject(() -> controller.reset("unknown"));
        check(controller.session() == unchanged && controller.scenario() == DebugScenario.ROUGH, "unknown scenario cannot change state");
    }
    private static void frozenFramesDoNotAdvance() {
        DebugController controller = new DebugController();
        GameSession session = controller.session();
        float start = session.timeRemaining();
        for (int i = 0; i < 180; i++) {
            float dt = controller.clock().nextDelta(true);
            if (dt > 0) session.tick(dt, 0, 0, false, 0);
        }
        check(session.timeRemaining() == start && controller.clock().steps() == 0, "frozen frames cannot advance session");
    }
    private static void stepCountHasExactTickCount() {
        DebugController controller = new DebugController();
        GameSession session = controller.session();
        GameSession reference = new GameSession(DebugController.SEED);
        reference.startPracticeDay(1); reference.startDay();
        float start = session.timeRemaining();
        DebugClock clock = controller.clock();
        clock.requestSteps(180);
        check(clock.nextDelta(false) == 0 && clock.pending() == 180, "modal pause cannot consume step");
        for (int i = 0; i < 180; i++) {
            float dt = clock.nextDelta(true);
            check(dt == DebugClock.STEP, "each frame receives exactly one sixtieth");
            session.tick(dt, 0, 0, false, 0);
            reference.tick(DebugClock.STEP, 0, 0, false, 0);
        }
        check(clock.steps() == 180 && clock.pending() == 0 && clock.nextDelta(true) == 0, "exactly 180 steps");
        check(Math.abs((start - session.timeRemaining()) - 3f) < .001f && session.timeRemaining() == reference.timeRemaining()
                && session.flood() == reference.flood() && session.heat() == reference.heat(), "real seeded session advances three seconds deterministically");
        clock.setFrozen(false);
        check(clock.nextDelta(true) == DebugClock.STEP && clock.steps() == 181, "resume does not catch up wall time");
    }
    private static void invalidLiveDeltasDoNotPoisonClock() {
        DebugClock clock = new DebugClock();
        clock.setFrozen(false);
        for (float invalid : new float[]{0f, -1f, Float.NaN, Float.POSITIVE_INFINITY})
            check(clock.liveDelta(invalid, true) == 0f, "invalid live frame delta is ignored");
        check(clock.steps() == 0 && clock.time() == 0d, "invalid live frame deltas cannot poison clock state");
        check(clock.liveDelta(.04f, true) == .04f && clock.steps() == 1, "valid live frame delta still advances");
    }
    private static void telemetry() {
        DebugTelemetry telemetry = new DebugTelemetry();
        check(!telemetry.enabled(), "telemetry disabled");
        telemetry.setEnabled(true);
        for (int i = 0; i < 121; i++) { telemetry.recordInput(i, i, i, 1, 1, true); telemetry.recordFrame(i); }
        check(telemetry.inputs().size() == 120 && telemetry.inputs().get(0).timestampNanos() == 1 && telemetry.frames().get(0) == 1, "bounded ordered telemetry");
        telemetry.recordInput(122, 1000, 1000, 0, 0, false); telemetry.recordInput(123, 0, 0, 0, 0, true);
        check(telemetry.inputs().get(119).rawDx() == 0 && telemetry.timingKind().equals("CPU wall time"), "capture baseline and timing label");
        telemetry.captureChanged(); telemetry.recordInput(124, 500, 500, 0, 0, true);
        check(telemetry.inputs().get(119).rawDx() == 0, "capture transition resets telemetry baseline");
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void reject(Runnable action) { try { action.run(); throw new AssertionError("Expected rejection"); } catch (IllegalArgumentException expected) {} }
}
