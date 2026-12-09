package com.mariana.render;

import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.Artifact;
import com.mariana.model.Reach;

import java.util.ArrayList;
import java.util.List;

/**
 * The Artifact models. Each one is drawn where artifacts.properties says: centred on its bounds, resting on their
 * floor, its front (+Z) turned the way the Artifact faces. Moving an Artifact means editing only that file.
 */
final class ArtifactProps implements Disposable {
    /** One model of an Artifact, shown on Days {@code from} to {@code to} while the Artifact is present. */
    private record Look(String id, int from, int to, boolean indoors, ModelInstance item) { }

    private static final float FIT = .01f;
    private final List<Model> models = new ArrayList<>();
    private final List<Look> looks = new ArrayList<>();

    ArtifactProps(RealisticAssets assets) {
        add(assets, "medicine-tin", "medicine-tin", 1, 5);
        add(assets, "acceptance-letter", "acceptance-letter", 1, 5);
        add(assets, "tuition-receipts", "tuition-receipts", 1, 5);
        add(assets, "height-marks", "height-marks-day1", 1, 1);
        add(assets, "height-marks", "height-marks-grown", 2, 5);
        add(assets, "papa-hat", "papa-hat", 1, 5);
        add(assets, "old-calendar", "old-calendar", 1, 5);
        add(assets, "brownout-notice", "brownout-notice", 1, 5);
        add(assets, "flood-line", "flood-line-decal", 1, 5);
    }

    private void add(RealisticAssets assets, String id, String file, int from, int to) {
        Reach.Facing facing = Artifact.facing(id);
        if (facing == null) throw new IllegalStateException("Artifact " + id + " needs a .faces to be drawn");
        float yaw = facing.yaw();
        Model model = assets.loadPath("models/prop/" + id + "/" + file + ".g3db");
        models.add(model);
        var item = new ModelInstance(model);
        var turned = item.calculateBoundingBox(new BoundingBox()).mul(new Matrix4().setToRotation(Vector3.Y, yaw));
        Reach.Box bounds = Artifact.bounds(id);
        Vector3 centre = turned.getCenter(new Vector3());
        item.transform.setToTranslation(bounds.x() - centre.x, bounds.minY() - turned.min.y, bounds.z() - centre.z)
            .rotate(Vector3.Y, yaw);
        var placed = item.calculateBoundingBox(new BoundingBox()).mul(item.transform);
        // Carlo looks at the bounds, so they must still fit the model after a re-export.
        float width = bounds.maxX() - bounds.minX(), height = bounds.maxY() - bounds.minY(), depth = bounds.maxZ() - bounds.minZ();
        if (Math.abs(placed.getWidth() - width) > FIT || Math.abs(placed.getHeight() - height) > FIT
            || Math.abs(placed.getDepth() - depth) > FIT)
            throw new IllegalStateException(String.format("Artifact %s bounds %.3f x %.3f x %.3f no longer fit %s (%.3f x %.3f x %.3f)",
                id, width, height, depth, file, placed.getWidth(), placed.getHeight(), placed.getDepth()));
        looks.add(new Look(id, from, to, Artifact.place(id).indoors(), item));
    }

    /** House Artifacts, in house coordinates. */
    void house(ModelBatch batch, Environment light, int day) { draw(batch, light, day, true); }

    /** Village Artifacts, in world coordinates. */
    void village(ModelBatch batch, Environment light, int day) { draw(batch, light, day, false); }

    private void draw(ModelBatch batch, Environment light, int day, boolean indoors) {
        for (Look look : looks)
            if (look.indoors() == indoors && day >= look.from() && day <= look.to() && Artifact.present(look.id(), day))
                batch.render(look.item(), light);
    }

    @Override public void dispose() {
        for (Model model : models) model.dispose();
    }
}
