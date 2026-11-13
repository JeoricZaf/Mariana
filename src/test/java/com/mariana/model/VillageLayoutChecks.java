package com.mariana.model;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/** Small synthetic grids keep terrain arithmetic independent of a particular map export. */
final class VillageLayoutChecks {
    private static ByteArrayInputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    private static void close(float actual, float expected) {
        if (Math.abs(actual - expected) > .00001f) throw new AssertionError(actual + " != " + expected);
    }

    static void run() {
        Properties plan = new Properties();
        plan.setProperty("ground", ".28,.055,1.12,.32");
        var old = new VillageLayout.Ground(plan, null);
        for (float shore : new float[]{-4, 0, 3}) for (float x = -60; x <= 10; x += .125f) {
            float expected = .28f + Math.min(1.12f, Math.max(0, shore - x) * .055f);
            if (old.height(x, 0, shore) != expected) throw new AssertionError("Absent grid changed formula");
        }
        close(old.height(-2, 0, 0), .39f);
        String csv = "-4,-2,2,3,2\n1,3,5\n5,7,9\n";
        var grid = new VillageLayout.HeightGrid(stream(csv));
        close(grid.sample(-4,-2),1); close(grid.sample(-2,0),7); close(grid.sample(0,0),9);
        close(grid.sample(-3,-1),4);
        close(grid.sample(-10,-10),1); close(grid.sample(10,10),9);
        close(grid.sample(-10,-1),3); close(grid.sample(10,-1),7);
        var ground = new VillageLayout.Ground(plan,stream(csv));
        close(ground.height(-3,-1,0),4);
        close(ground.height(0,-1,0),.28f);
        close(ground.height(.01f,-1,0),.28f);
        close(ground.height(-.5f,-1,0),(.3075f+6.5f)/2);
        if (Math.abs(ground.height(-.0001f,-1,0)-.28f) > .00002f
                || Math.abs(ground.height(-.9999f,-1,0)-grid.sample(-1,-1)) > .0002f)
            throw new AssertionError("Discontinuous shore blend");
        for (String bad : new String[]{"", "0,0,0,2,2\n1,2\n3,4\n", "0,0,-1,2,2\n1,2\n3,4\n",
                "0,0,1,2.5,2\n1,2\n3,4\n", "0,0,1,1,2\n1\n2\n", "0,0,1,2,2\n1,NaN\n3,4\n",
                "0,0,1,2,2\n1,2\n3,Infinity\n", "0,0,1,2,2\n1,2\n", "0,0,1,2,2\n1,2,3\n4,5\n",
                "0,0,1,2,2\n1,2\n3,4\n5,6\n"}) {
            try { new VillageLayout.HeightGrid(stream(bad)); }
            catch (IllegalArgumentException expected) { continue; }
            throw new AssertionError("Accepted malformed grid: " + bad);
        }
        close(VillageLayout.ground(-23.5f,-25),2.294983f);
        for (var p : VillageLayout.SHORE) {
            close(VillageLayout.ground(p.x(),p.z()),.28f);
            if (Math.abs(VillageLayout.foreshoreHeight(-.0001f,p.z())-VillageLayout.foreshoreHeight(.0001f,p.z())) > .00003f)
                throw new AssertionError("Foreshore lip has a step");
        }
    }
}
