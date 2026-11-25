package com.mariana.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;

import static com.mariana.model.HousePlan.*;
import static com.mariana.model.HousePlan.Fixture.*;

/** Flat-colour placeholders grouped by room. One layout serves the films and the village. */
final class FamilyHome implements Disposable {
    static final float TABLE_TOP = .75f, SEAT = .43f, BULB_X = -.08f, BULB_Z = .45f;
    private static final float TV_X = TV_CABINET.x, TV_FACE = -.115f;
    private static final Color TV_OFF = Color.valueOf("181d25"), TV_ON = Color.valueOf("235670"),
        TV_BAND = Color.valueOf("162d4b"), TV_MAP = Color.valueOf("73a99a");
    static final float TV_Y = 1.055f;
    static final float TV_TURN = MathUtils.atan2(BENCH.z-TV_CABINET.z, TV_X-BENCH.x)*MathUtils.radiansToDegrees;
    static final float TV_TEXT_X = TV_X+(TV_FACE-.027f)*MathUtils.cosDeg(TV_TURN);
    static final float TV_TEXT_Z = TV_CABINET.z-(TV_FACE-.027f)*MathUtils.sinDeg(TV_TURN);
    private final Matrix4 television = new Matrix4();
    private static final float MID_X = (LEFT + RIGHT)/2, MID_Z = (BACK + FRONT)/2;
    private final Model cube = new ModelBuilder().createBox(1, 1, 1, new Material(), Usage.Position | Usage.Normal);
    private final Model round = new ModelBuilder().createSphere(1, 1, 1, 16, 10, new Material(), Usage.Position | Usage.Normal);
    private final Model cylinder = new ModelBuilder().createCylinder(1, 1, 1, 16, new Material(), Usage.Position | Usage.Normal);
    private final ModelInstance concrete = color(cube, "ad9b7d"), mortar = color(cube, "96866f"),
        slab = color(cube, "837767"), floor = color(cube, "967859"), trim = color(cube, "634737"),
        wood = color(cube, "9c7049"), curtain = color(cube, "77745e"), curtainFold = color(cube, "929073"),
        enamel = color(cube, "d5ccba"), metal = color(cube, "555651"), roof = color(cube, "566566"),
        seam = color(cube, "687676"), plastic = color(cube, "68805b"), benchPad = color(cube, "8c7754"),
        foam = color(cube, "928d65"), sheet = color(cube, "648278"), pillow = color(round, "dac5a3"),
        toilet = color(round, "d6d0bd"), drum = color(cylinder, "537981"), basin = color(cylinder, "343e3d"),
        white = color(cylinder, "d6d0bd"), steel = color(cylinder, "7e837d"), paper = color(cube, "e2d0a9"),
        ink = color(cube, "775854"), blue = color(cube, "5e7c83"), orange = color(cube, "bf8e5f"),
        glass = AshoreScene.glowing(cube, "33506a"), dayGlass = AshoreScene.glowing(cube, "719193"),
        rain = AshoreScene.glowing(cube, "687e90"), wire = color(cube, "3b3732"),
        bulb = AshoreScene.glowing(round, "ffcf89"), deadBulb = color(round, "b5a892"),
        screen = AshoreScene.glowing(cube, "235670"),
        screenBand = AshoreScene.glowing(cube, "162d4b"), map = AshoreScene.glowing(round, "73a99a");
    private Matrix4 placement;
    private ModelBatch batch;
    private Environment light;

    void draw(ModelBatch batch, Environment light, Matrix4 placement,
              boolean cutaway, boolean night, boolean dark, float brightness, float time) {
        this.batch = batch;
        this.light = light;
        this.placement = placement;
        structure(cutaway, night, time);
        living(brightness);
        kitchen();
        dining();
        bedroom();
        bathroom();
        entry();
        if (!cutaway) {
            box(wire, BULB_X, 2.22f, BULB_Z, .024f, .40f, .024f);
            box(metal, BULB_X, 2.018f, BULB_Z, .072f, .10f, .072f);
            box(dark ? deadBulb : bulb, BULB_X, 1.948f, BULB_Z, .125f, .15f, .125f);
        }
    }

    private static void tvColor(ModelInstance item, Color on, float brightness) {
        var material = item.materials.first();
        material.get(ColorAttribute.class, ColorAttribute.Diffuse).color.set(TV_OFF).lerp(on, brightness);
        material.get(ColorAttribute.class, ColorAttribute.Emissive).color.set(on).mul(brightness, brightness, brightness, 1);
    }

    private void structure(boolean cutaway, boolean night, float time) {
        float width = RIGHT - LEFT, depth = FRONT - BACK;
        box(slab, MID_X, -.29f, MID_Z, width + WALL, .55f, depth + WALL);
        box(floor, MID_X, -.05f, MID_Z, width, .10f, depth);
        for (int i = 1; i < 9; i++) box(trim, LEFT + width*i/9, .001f, MID_Z, .007f, .002f, depth);
        for (Wall wall : WALLS) {
            var a = wall.area();
            float top = cutaway ? Math.min(.23f, wall.top()) : wall.top();
            if (top <= wall.base()) continue;
            box(concrete, a.x(), (wall.base() + top)/2, a.z(), a.width(), top - wall.base(), a.depth());
            if (!cutaway && wall.base() == 0) {
                for (float y = .20f; y < Math.min(top, 1.01f); y += .20f) {
                    box(mortar, a.x(), y, a.z(), a.width() + .004f, .009f, a.depth() + .004f);
                    boolean crosswise = a.width() > a.depth();
                    float span = crosswise ? a.width() : a.depth();
                    for (float offset = (y % .4f < .05f ? .20f : .40f); offset < span - .08f; offset += .40f) {
                        box(mortar, crosswise ? a.left()+offset : a.x(), y-.10f,
                            crosswise ? a.z() : a.back()+offset, crosswise ? .009f : a.width()+.004f,
                            .19f, crosswise ? a.depth()+.004f : .009f);
                    }
                }
            }
        }
        if (cutaway) return;
        window(LEFT, DINING_WINDOW_BACK, DINING_WINDOW_FRONT, night, time);
        window(RIGHT, LIVING_WINDOW_BACK, LIVING_WINDOW_FRONT, night, time);
        box(wood, MID_X, HEIGHT+.025f, MID_Z, width + WALL, .065f, depth + WALL);
        for (float z = BACK+.20f; z < FRONT; z += .80f) box(trim, MID_X, HEIGHT-.035f, z, width, .07f, .085f);
        for (int side : new int[]{-1, 1}) {
            float run = width / 2 + .22f;
            float slope = side * -19;
            box(roof, MID_X+side*run/2, HEIGHT+.33f, MID_Z, run*1.06f, .10f, depth+.35f, Vector3.Z, slope);
            for (float offset = .04f; offset < run; offset += .12f) {
                box(seam, MID_X+side*offset, HEIGHT+.33f + (run/2-offset)*.344f+.064f, MID_Z,
                    .029f, .024f, depth+.35f, Vector3.Z, slope);
            }
            for (float offset = .06f; offset < width/2; offset += .12f) {
                float top = .31f + (run/2-offset)*.344f;
                for (float z : new float[]{FRONT, BACK}) {
                    box(wood, MID_X+side*offset, HEIGHT+top/2, z, .122f, top, WALL);
                }
            }
        }
    }

    private void window(float x, float back, float front, boolean night, float time) {
        float y = (SILL + LINTEL)/2, z = (back + front)/2;
        box(night ? glass : dayGlass, x, y, z, .038f, LINTEL-SILL, front-back);
        for (float jamb : new float[]{back, z, front}) box(trim, x, y, jamb, .14f, LINTEL-SILL, .047f);
        for (float rail : new float[]{SILL, y, LINTEL}) box(trim, x, rail, z, .14f, .043f, front-back);
        if (night) {
            for (int i = 0; i < 12; i++) {
                float drop = (i*.137f+time*(.49f+(i%3)*.08f))%.63f;
                box(rain, x + (x == LEFT ? .024f : -.024f), LINTEL-.07f-drop,
                    back+.06f+(i*.397f)%(front-back-.12f), .007f, .12f, .009f, Vector3.X, -12);
            }
        }
    }

    private void living(float brightness) {
        var bench = BENCH;
        legs(wood, bench.x, bench.z, bench.width-.11f, bench.depth-.13f, SEAT-.08f);
        box(wood, bench.x, SEAT-.065f, bench.z, bench.width, .07f, bench.depth);
        box(benchPad, bench.x+.02f, SEAT-.025f, bench.z, bench.width-.055f, .05f, bench.depth-.04f);
        box(wood, bench.x-.218f, .66f, bench.z, .055f, .48f, bench.depth);
        for (float z : new float[]{bench.z-.74f, bench.z+.74f}) {
            box(wood, bench.x, .59f, z, bench.width, .065f, .055f);
            box(wood, bench.x+.19f, .49f, z, .055f, .22f, .055f);
        }
        // Family pictures on the wall beside the TV (the Day 2 lore prop stands in front of them).
        float wallFace = RIGHT - WALL/2;
        box(trim, wallFace-.018f, 1.60f, .42f, .037f, .31f, .46f);
        box(paper, wallFace-.04f, 1.60f, .42f, .013f, .26f, .41f);
        for (int i = 0; i < 4; i++) {
            float z = .27f+i*.10f, tall = i < 2 ? 1 : .8f;
            box(i == 0 ? blue : i == 1 ? ink : i == 2 ? orange : blue, wallFace-.051f, 1.555f+.02f*tall, z, .008f, .12f*tall, .074f);
            box(pillow, wallFace-.056f, 1.555f+.11f*tall+.005f, z, .014f, .062f, .056f);
        }
        box(trim, wallFace-.012f, 1.50f, .06f, .024f, .22f, .17f);
        box(orange, wallFace-.026f, 1.50f, .06f, .006f, .16f, .11f);
        var cabinet = TV_CABINET;
        box(trim, cabinet.x, .032f, cabinet.z, cabinet.width-.04f, .065f, cabinet.depth-.05f);
        box(wood, cabinet.x, .315f, cabinet.z, cabinet.width, .50f, cabinet.depth);
        for (float y : new float[]{.19f, .40f}) {
            box(trim, cabinet.x-.204f, y, cabinet.z, .014f, .020f, cabinet.depth-.10f);
            box(metal, cabinet.x-.217f, y+.055f, cabinet.z, .025f, .027f, .12f);
        }
        box(metal, cabinet.x, .60f, cabinet.z, .28f, .075f, .38f);
        box(metal, TV_X, .71f, cabinet.z, .075f, .16f, .15f);
        Matrix4 room = placement;
        placement = television.set(room).translate(TV_X, 0, cabinet.z).rotate(Vector3.Y, TV_TURN);
        box(metal, 0, TV_Y, 0, .21f, .56f, .93f);
        tvColor(screen, TV_ON, brightness);
        box(screen, TV_FACE, TV_Y, 0, .026f, .494f, .86f);
        if (brightness > 0) {
            tvColor(screenBand, TV_BAND, brightness);
            tvColor(map, TV_MAP, brightness);
            box(screenBand, TV_FACE-.015f, TV_Y-.018f, 0, .01f, .091f, .85f);
            box(map, TV_FACE-.022f, TV_Y+.127f, -.23f, .015f, .076f, .22f);
            box(map, TV_FACE-.022f, TV_Y-.146f, .17f, .015f, .065f, .28f);
        }
        placement = room;
        // Photo frame on the living wall and a small pedestal fan.
        box(trim, LEFT+.075f, 1.66f, .80f, .037f, .29f, .38f);
        box(paper, LEFT+.097f, 1.66f, .80f, .013f, .24f, .33f);
        for (int i = 0; i < 3; i++) {
            box(i == 1 ? blue : ink, LEFT+.108f, 1.641f, .70f+i*.097f, .008f, .107f, .074f);
            box(pillow, LEFT+.113f, 1.714f, .70f+i*.097f, .014f, .068f, .060f);
        }
        box(steel, -1.30f, .025f, .29f, .34f, .05f, .34f);
        box(wire, -1.30f, .47f, .29f, .035f, .86f, .035f);
        box(steel, -1.30f, .98f, .29f, .36f, .097f, .36f, Vector3.Z, 90);
        for (float z : new float[]{.19f, .24f, .29f, .34f, .39f}) {
            box(wire, -1.244f, .98f, z, .011f, .257f, .009f);
        }
    }

    private void kitchen() {
        var c = COUNTER;
        box(trim, c.x, .38f, c.z, c.width-.045f, .76f, c.depth-.03f);
        box(enamel, c.x, .796f, c.z, c.width, .075f, c.depth);
        box(wood, c.x-.205f, .43f, c.z+.35f, .026f, .60f, .61f);
        box(wood, c.x-.205f, .43f, c.z-.35f, .026f, .60f, .61f);
        box(metal, c.x-.227f, .49f, c.z+.26f, .016f, .033f, .092f);
        box(metal, c.x-.227f, .49f, c.z-.24f, .016f, .033f, .092f);
        var stove = GAS_STOVE;
        box(metal, stove.x, .869f, stove.z, stove.width, .074f, stove.depth);
        for (float z : new float[]{stove.z-.12f, stove.z+.13f}) box(basin, stove.x, .915f, z, .19f, .037f, .19f);
        box(steel, stove.x, .992f, stove.z-.12f, .23f, .14f, .23f);
        box(steel, stove.x, 1.072f, stove.z-.12f, .245f, .024f, .245f);
        box(basin, stove.x, 1.096f, stove.z-.12f, .050f, .028f, .050f);
        var sink = SINK;
        box(metal, sink.x, .84f, sink.z, .25f, .015f, .33f);
        for (int side : new int[]{-1, 1}) {
            box(steel, sink.x+side*.136f, .858f, sink.z, .038f, .050f, sink.depth);
            box(steel, sink.x, .858f, sink.z+side*.181f, .24f, .050f, .038f);
        }
        box(steel, sink.x+.12f, .934f, sink.z, .028f, .175f, .028f);
        box(steel, sink.x+.072f, 1.014f, sink.z, .115f, .028f, .028f);
        var shelf = SHELVES;
        for (float y : new float[]{1.36f, 1.74f}) {
            box(wood, shelf.x, y, shelf.z, shelf.width, .045f, shelf.depth);
            for (float z : new float[]{shelf.z-.53f, shelf.z+.53f}) {
                box(trim, 1.27f, y-.072f, z, .17f, .105f, .049f);
            }
            for (int i = 0; i < 4; i++) {
                box(i % 2 == 0 ? white : drum, shelf.x, y+.105f, shelf.z-.52f+i*.31f, .132f, .168f, .132f);
            }
        }
        box(paper, RIGHT-.075f, 1.64f, -.09f, .028f, .36f, .26f);
        box(ink, RIGHT-.094f, 1.769f, -.09f, .011f, .061f, .25f);
        for (int row=0; row<4; row++) for (int col=0; col<4; col++) {
            box(ink, RIGHT-.094f, 1.68f-row*.046f, -.17f+col*.053f, .011f, .015f, .023f);
        }
    }

    private void dining() {
        var table = TABLE;
        box(wood, table.x, TABLE_TOP-.0375f, table.z, table.width, .075f, table.depth);
        box(sheet, table.x, TABLE_TOP+.003f, table.z, .29f, .006f, table.depth);
        legs(wood, table.x, table.z, table.width-.16f, table.depth-.13f, TABLE_TOP-.075f);
        chair(CHAIR_LEFT, -1, 0);
        chair(CHAIR_RIGHT, 1, 0);
        chair(CHAIR_BACK, 0, -1);
        chair(CHAIR_FRONT, 0, 1);
    }

    private void chair(Fixture f, int side, int end) {
        legs(plastic, f.x, f.z, .33f, .33f, SEAT-.04f);
        box(plastic, f.x, SEAT-.02f, f.z, f.width, .04f, f.depth);
        box(plastic, f.x + side*.184f, .614f, f.z + end*.184f,
            side != 0 ? .043f : .38f, .368f, end != 0 ? .043f : .38f);
    }

    private void bedroom() {
        var bed = PARENTS_BED;
        legs(wood, bed.x, bed.z, bed.width-.14f, bed.depth-.16f, .30f);
        box(wood, bed.x, .315f, bed.z, bed.width, .10f, bed.depth);
        box(foam, bed.x, .431f, bed.z, bed.width-.026f, .132f, bed.depth-.026f);
        box(sheet, bed.x, .499f, bed.z+.18f, bed.width-.029f, .029f, bed.depth-.40f);
        box(wood, bed.x, .475f, bed.z-bed.depth/2+.035f, bed.width, .94f, .065f);
        box(pillow, bed.x-.27f, .528f, bed.z-.64f, .42f, .11f, .34f);
        box(pillow, bed.x+.27f, .528f, bed.z-.64f, .42f, .11f, .34f);
        var mat = FLOOR_MATTRESS;
        box(foam, mat.x, .033f, mat.z, mat.width, .066f, mat.depth);
        for (int i=0; i<6; i++) box(benchPad, mat.x, .068f, mat.z-.68f+i*.26f, mat.width, .004f, .028f);
        box(pillow, mat.x, .10f, mat.z-.63f, .56f, .086f, .29f);
        float z = Room.BEDROOM.area.front();
        box(trim, .035f, 2.00f, z, .96f, .036f, .036f);
        for (int i = 0; i < 7; i++) {
            box(i % 2 == 0 ? curtain : curtainFold, -.395f+i*.060f, 1.066f, z + (i%2)*.036f,
                .073f, 1.86f, .042f);
        }
    }

    private void bathroom() {
        var area = Room.BATHROOM.area;
        box(slab, area.x(), .004f, area.z(), area.width()-WALL, .012f, area.depth()-WALL);
        var wc = TOILET;
        box(enamel, wc.x, .415f, wc.z-.215f, .35f, .81f, .155f);
        box(white, wc.x, .108f, wc.z+.035f, .25f, .196f, .28f);
        box(toilet, wc.x, .203f, wc.z+.035f, .25f, .24f, .31f);
        box(toilet, wc.x, .325f, wc.z+.04f, .42f, .242f, .50f);
        box(enamel, wc.x, .419f, wc.z+.04f, .37f, .045f, .45f);
        box(steel, wc.x+.10f, .827f, wc.z-.215f, .060f, .015f, .042f);
        var water = WATER_DRUM;
        box(drum, water.x, .325f, water.z, water.width, .63f, water.depth);
        box(basin, water.x, .651f, water.z, .49f, .032f, .49f);
        box(orange, water.x+.22f, .684f, water.z+.09f, .21f, .022f, .055f);
        box(white, water.x+.12f, .719f, water.z+.09f, .14f, .14f, .14f);
        box(wood, 0, .83f, area.back()+.20f, .60f, .046f, .30f);
        box(paper, -.14f, .878f, area.back()+.22f, .13f, .05f, .085f);
        box(wood, 1.30f, 1.01f, area.front()-.35f, .058f, 2.02f, .68f);
        box(metal, 1.262f, 1.03f, area.front()-.64f, .035f, .035f, .055f);
    }

    private void entry() {
        box(slab, 0, -.095f, FRONT+.14f, DOOR+.21f, .13f, .40f);
        for (float x : new float[]{-DOOR/2, DOOR/2}) box(trim, x, DOOR_HEIGHT/2, FRONT, .070f, DOOR_HEIGHT, .16f);
        box(trim, 0, DOOR_HEIGHT, FRONT, DOOR+.09f, .082f, .16f);
        box(wood, -DOOR/2, .98f, FRONT-.45f, .065f, 1.96f, .89f);
        box(metal, -DOOR/2+.044f, .96f, FRONT-.83f, .045f, .043f, .081f);
        box(trim, -1.14f, .133f, 2.68f, .70f, .266f, .42f);
        box(wood, -1.14f, .263f, 2.68f, .71f, .042f, .44f);
        box(curtain, -1.18f, .37f, 2.69f, .55f, .185f, .31f);
        for (int i=0; i<5; i++) box(benchPad, -1.41f+i*.10f, .449f, 2.69f, .032f, .029f, .28f);
        box(trim, -1.40f, .87f, 2.80f, .026f, 1.68f, .029f, Vector3.Z, -9);
        box(trim, -1.49f, .825f, 2.77f, .026f, 1.59f, .029f, Vector3.Z, -4);
    }

    private void legs(ModelInstance material, float x, float z, float width, float depth, float height) {
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            box(material, x+sx*width/2, height/2, z+sz*depth/2, .055f, height, .055f);
        }
    }

    private void box(ModelInstance item, float x, float y, float z, float w, float h, float d) {
        item.transform.set(placement).translate(x, y, z).scale(w, h, d);
        batch.render(item, light);
    }

    private void box(ModelInstance item, float x, float y, float z, float w, float h, float d, Vector3 axis, float angle) {
        item.transform.set(placement).translate(x, y, z).rotate(axis, angle).scale(w, h, d);
        batch.render(item, light);
    }

    private static ModelInstance color(Model model, String hex) {
        ModelInstance item = new ModelInstance(model);
        item.materials.first().set(ColorAttribute.createDiffuse(Color.valueOf(hex)));
        return item;
    }

    @Override public void dispose() {
        cube.dispose();
        round.dispose();
        cylinder.dispose();
    }
}
