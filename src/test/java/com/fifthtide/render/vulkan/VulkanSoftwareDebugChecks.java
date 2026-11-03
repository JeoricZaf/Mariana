package com.fifthtide.render.vulkan;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonReader;
import com.fifthtide.debug.DebugScript;
import com.fifthtide.model.*;
import com.fifthtide.platform.VulkanGameHost;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Actual coordinator, script, overlays and paired captures on an explicitly guarded CPU device. */
public final class VulkanSoftwareDebugChecks {
    public static void main(String[] args)throws Exception {
        VulkanSoftwareChecks.requireCpuDriver();Path root=Path.of(args[0]).toAbsolutePath();Files.createDirectories(root);
        Path home=root.resolve("home"),save=home.resolve(".fifth-tide/save.properties"),run=root.resolve("run");
        Files.createDirectories(save.getParent());Files.createDirectories(run);Files.writeString(save,"campaign sentinel: never read or modify");
        System.setProperty("user.home",home.toString());
        Path file=root.resolve("script.json");Files.writeString(file,"""
            {"version":1,"commands":[
              {"action":"scenario","name":"fishing"},
              {"action":"overlay","name":"spatial","enabled":true},
              {"action":"overlay","name":"water","enabled":true},
              {"action":"overlay","name":"fishing","enabled":true},
              {"action":"step","count":2},{"action":"capture"},
              {"action":"step","count":1},{"action":"capture"},{"action":"quit"}]}
            """);
        var settings=new GameSettings().with(GameSettings.Key.WATER,0).with(GameSettings.Key.REFLECTIONS,0).with(GameSettings.Key.CAUSTICS,0)
            .with(GameSettings.Key.EFFECTS,0).with(GameSettings.Key.WEATHER,0).with(GameSettings.Key.MSAA,4).with(GameSettings.Key.SCALE,50).with(GameSettings.Key.TEXTURES,0).with(GameSettings.Key.VSYNC,0).with(GameSettings.Key.FPS,0);
        try(var host=new VulkanGameHost(save,run,new SettingsStore(root.resolve("settings.properties")),settings,960,540,false,true,true,DebugScript.parse(file))) {
            int initialErrors=host.context.validationErrors;
            if(host.platform.actualSamples()!=4||host.renderer.textureQuality!=0||host.renderer.worldWidth()!=host.renderer.width/2||!host.platform.supports(GameSettings.Key.SCALE)||!host.platform.supportsSamples(4))throw new AssertionError("Native startup graphics settings/capabilities");
            for(int frame=0;frame<24&&!Files.exists(run.resolve("result.json"));frame++)host.frame();
            if(!Files.isRegularFile(run.resolve("result.json")))throw new AssertionError("Native debug script did not finish");
            if(Gdx.gl!=null||Gdx.gl20!=null||Gdx.gl30!=null)throw new AssertionError("OpenGL initialized by native debug");
            var result=new JsonReader().parse(Files.readString(run.resolve("result.json")));
            if(!result.getBoolean("ok")||result.get("commands").size!=9||result.get("captures").size!=2)throw new AssertionError("Native debug commands/captures");
            int index=0;float previous=-1;
            for(var capture:result.get("captures")) {
                Path folder=Path.of(capture.asString());var state=new JsonReader().parse(Files.readString(folder.resolve("state.json")));
                var renderer=state.get("renderer");int steps=index++==0?2:3;
                if(state.getInt("fixedStepCount")!=steps||!state.getString("scenario").equals("fishing")||state.getInt("seed")!=72831||renderer==null||renderer.get("matrix").size!=16||renderer.get("samples").size!=5)throw new AssertionError("Native diagnostic state");
                if(state.getLong("captureFrame")!=renderer.getLong("frame")||state.getLong("renderFrame")!=renderer.getLong("frame"))throw new AssertionError("Capture/state frame mismatch");
                if(Math.abs(state.getFloat("visualTime")-renderer.getFloat("time"))>.00001f||renderer.getFloat("time")<=previous)throw new AssertionError("Fixed-step/render barrier");
                previous=renderer.getFloat("time");
                for(var value:renderer.get("matrix"))if(!Float.isFinite(value.asFloat()))throw new AssertionError("Nonfinite boat matrix");
                for(var sample:renderer.get("samples"))if(!Float.isFinite(sample.getFloat("height")))throw new AssertionError("Nonfinite sea sample");
                var image=ImageIO.read(folder.resolve("frame.png").toFile());var size=state.get("backbufferSize");
                if(image==null||image.getWidth()!=size.getInt(0)||image.getHeight()!=size.getInt(1))throw new AssertionError("Native evidence image extent");
            }
            host.renderer.awaitFrame();if(host.context.validationErrors!=initialErrors)throw new AssertionError("Native debug API errors: "+host.context.validationMessages);
            System.out.println("PASS software actual native debug coordinator: 9 commands, 2 captures, fixed steps 2/3, immutable renderer data, OpenGL absent; validation="+host.context.validationEnabled+" pre-existing loader errors="+initialErrors);
        }
        if(!Files.readString(save).equals("campaign sentinel: never read or modify"))throw new AssertionError("Personal campaign accessed");
        try(var files=Files.walk(home)){if(files.filter(Files::isRegularFile).count()!=1)throw new AssertionError("Debug wrote into user home");}
        System.out.println("PASS software native debug save/home isolation and ordered shutdown");
    }
}
