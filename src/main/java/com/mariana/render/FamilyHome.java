package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.HousePlan;

import static com.mariana.model.HousePlan.*;

/** The same exported house and hinges in the village and in house-local shots. */
final class FamilyHome implements Disposable {
    static final float BULB_X = 1.9f, BULB_Z = -2.45f;
    enum Channel { OFF, NEWS, WEATHER }

    private final Model model;
    private final ModelInstance instance;
    private final Node bedroom, cr, news, weather;
    private final ColorAttribute emission = ColorAttribute.createEmissive(1, 1, 1, 1);

    FamilyHome(RealisticAssets assets) {
        model = assets.loadPath("models/houses/barangay-house/barangay-house.g3db");
        instance = new ModelInstance(model);
        bedroom = instance.getNode(Door.BEDROOM.node);
        cr = instance.getNode(Door.CR.node);
        news = instance.getNode("TV_News");
        weather = instance.getNode("TV_Weather");
        // The feeds share their atlas with pictures elsewhere in the house.
        for (Node feed : new Node[]{news,weather}) {
            for (var part : feed.parts) {
                if (!part.material.id.endsWith("Mat_Home_Decals")) continue;
                part.material = part.material.copy();
                part.material.set(emission);
            }
        }
    }

    void draw(ModelBatch batch, Environment light, Matrix4 transform, HousePlan.Doors doors,
              Channel channel, float brightness) {
        prepare(transform, doors, channel, brightness);
        batch.render(instance, light);
    }

    ModelInstance exterior(Matrix4 transform, HousePlan.Doors doors) {
        prepare(transform, doors, Channel.OFF, 0);
        return instance;
    }

    private void prepare(Matrix4 transform, HousePlan.Doors doors, Channel channel, float brightness) {
        instance.transform.set(transform);
        bedroom.rotation.setFromAxis(Vector3.Y, doors == null ? 0 : doors.angle(Door.BEDROOM));
        cr.rotation.setFromAxis(Vector3.Y, doors == null ? 0 : doors.angle(Door.CR));
        for (var part : news.parts) part.enabled = channel == Channel.NEWS && brightness > .001f;
        for (var part : weather.parts) part.enabled = channel == Channel.WEATHER && brightness > .001f;
        emission.color.set(brightness, brightness, brightness, 1);
        instance.calculateTransforms();
    }

    @Override public void dispose() { model.dispose(); }
}
