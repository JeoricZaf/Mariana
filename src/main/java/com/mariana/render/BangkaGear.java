package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.BoatDeck;
import java.util.function.Function;

/**
 * The borrowed engine and everything fixed around it: engine bed and drive line, propeller, jerrycan.
 * Part of the bangka every day. One throttle (0 = off) drives the engine's shake and the propeller's spin.
 */
final class BangkaGear {
    static final String ENGINE = "models/prop/bangka-engine/bangka-engine.g3db",
        JERRYCAN = "models/prop/jerrycan/jerrycan.g3db",
        DRIVE_LINE = "models/boat/drive-line.g3db", PROPELLER = "models/boat/propeller.g3db";
    /** Full-throttle propeller speed, turns per second: slow enough to read, not a strobe. */
    private static final float PROP_TURNS = 6f;
    private final ModelInstance engine, jerrycan, driveLine, propeller;
    // Drive-line parts are exported in the hull's frame, which the renderer turns 180 degrees about Y.
    private final Vector3 hub = new Vector3(-BoatDeck.PROPELLER_X, BoatDeck.PROPELLER_Y, -BoatDeck.PROPELLER_Z);
    private final Vector3 axis = new Vector3(0, -MathUtils.sinDeg(BoatDeck.SHAFT_TILT), -MathUtils.cosDeg(BoatDeck.SHAFT_TILT));
    private float spin;

    BangkaGear(Function<String, Model> load) {
        engine = new ModelInstance(load.apply(ENGINE));
        jerrycan = new ModelInstance(load.apply(JERRYCAN));
        driveLine = new ModelInstance(load.apply(DRIVE_LINE));
        propeller = new ModelInstance(load.apply(PROPELLER));
    }

    /** Advances the propeller; call once per frame before placing. */
    void update(float throttle, float dt) {
        spin = (spin + Math.max(0, throttle) * PROP_TURNS * 360f * dt) % 360f;
    }

    /** Boat-local transforms (multiply by the boat transform to draw). {@code time} drives the shake. */
    ModelInstance engine(float throttle, float time) {
        float shake = throttle > 0 ? .0025f + .006f * throttle : 0;
        // Single-cylinder thump: a quick side rock with a smaller vertical buzz.
        float rpm = 50f + 60f * throttle;
        engine.transform.setToTranslation(BoatDeck.ENGINE_X + shake * MathUtils.sin(time * rpm),
            BoatDeck.ENGINE_Y + .5f * shake * MathUtils.sin(time * rpm * 2f + 1f), BoatDeck.ENGINE_Z);
        return engine;
    }

    ModelInstance jerrycan() {
        jerrycan.transform.setToTranslation(BoatDeck.JERRYCAN_X, BoatDeck.JERRYCAN_Y, BoatDeck.JERRYCAN_Z);
        return jerrycan;
    }

    ModelInstance driveLine() {
        driveLine.transform.setToRotation(Vector3.Y, 180);
        return driveLine;
    }

    ModelInstance propeller() {
        propeller.transform.setToRotation(Vector3.Y, 180).translate(hub).rotate(axis, spin).translate(-hub.x, -hub.y, -hub.z);
        return propeller;
    }
}
