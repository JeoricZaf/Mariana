package com.mariana.debug;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.GameSession;
import com.mariana.model.Hazard;
import com.mariana.render.HomecomingDirector;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class DeveloperToolkitChecks {
    public static void verify() throws Exception {
        sharedCommandsAndConsole();
        detachedCamera();
        freeCameraMouseInput();
        clockAndRecipes();
        hazardFactory();
        cropValidation();
        sandboxCampaignMode();
        sandboxTitleDoesNotOverwriteSaves();
    }

    private static void sharedCommandsAndConsole() {
        check(DeveloperCommands.HELP.get("spawn").contains("|bird"), "developer help names the active bird emergency");
        check(!DeveloperCommands.HELP.get("spawn").contains("crate"), "developer help no longer offers the retired crate emergency");
        check(AgentSession.help().contains("bird")&&!AgentSession.help().contains("spawn leak|wave|shark|heatwave|typhoon ("),
            "agent CLI help shares the current emergency command list");
        List<String> calls=new ArrayList<>();
        DeveloperCommands commands=new DeveloperCommands((action,argument)->{
            calls.add(action+" "+argument);
            return action.equals("help")?DeveloperCommands.HELP:"Applied "+argument;
        });
        DeveloperConsole console=new DeveloperConsole(line->{
            String[] parts=line.split(" ",2);
            return commands.execute(parts[0],parts.length==2?parts[1]:"");
        });
        check(!console.typed('x')&&!console.key(Input.Keys.ENTER),"closed console releases focus");
        console.open(true);
        type(console,"spe");console.key(Input.Keys.TAB);
        check(console.text().equals("speed "),"completion uses shared command table");
        type(console,".5");console.key(Input.Keys.ENTER);
        check(calls.equals(List.of("speed .5"))&&console.text().isEmpty(),"console uses shared dispatch");
        console.key(Input.Keys.UP);check(console.text().equals("speed .5"),"history up");
        console.key(Input.Keys.DOWN);check(console.text().isEmpty(),"history down");
        for(String name:List.of("press","hold","release","look","click","scroll","events","inspect","ui","anchors","cel-shading"))
            check(DeveloperConsole.complete("").contains(name),"existing command discoverable: "+name);
        type(console,"cel-shading off");console.key(Input.Keys.ENTER);
        check(calls.get(calls.size()-1).equals("cel-shading off"),"cel-shading console command dispatches");
        type(console,"help");console.key(Input.Keys.ENTER);
        List<String> latest=console.lines();console.key(Input.Keys.PAGE_UP);
        check(!console.lines().equals(latest),"help can be paged");
        for(int i=0;i<120;i++)commands.execute("pause","on");
        check(commands.recent().size()==20,"recent commands bounded");
        reject(()->commands.execute("eval","session.coins=999"));
        reject(()->commands.execute("pause","x".repeat(513)));
        reject(()->DeveloperCommands.number("NaN",0,1));
        reject(()->DeveloperCommands.toggle("true"));
        console.open(false);check(!console.key(Input.Keys.ENTER),"closing restores focus");
    }

    private static void detachedCamera() {
        Vector3 eye=new Vector3(1,2,3),view=new Vector3(0,0,-1);
        FreeCamera camera=new FreeCamera();
        camera.enabled(true,eye,view);camera.fly(1,1,1,1,true);
        check(eye.equals(new Vector3(1,2,3))&&view.equals(new Vector3(0,0,-1)),"camera never mutates body source");
        check(camera.position.dst(eye)>10,"detached flight moves independently");
        camera.command("position 100 25 -80");camera.command("look 90 20");
        check(camera.direction.x>.9f&&camera.direction.y>0,"CLI camera orientation");
        reject(()->camera.command("position Infinity 1 2"));
        reject(()->camera.command("speed 0"));
        camera.enabled(false,eye,view);camera.enabled(true,eye,view);
        check(camera.position.equals(eye)&&camera.direction.equals(view),"reenter restores current body view");
    }

    private static void freeCameraMouseInput() throws Exception {
        var originalInput=com.badlogic.gdx.Gdx.input;
        var originalGraphics=com.badlogic.gdx.Gdx.graphics;
        try {
            com.badlogic.gdx.Gdx.input=(Input)java.lang.reflect.Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(proxy,method,args)->switch(method.getName()){
                case "getDeltaX","getDeltaY" -> 0;
                case "getX","getY" -> 0;
                default -> method.getReturnType()==boolean.class?false:null;
            });
            com.badlogic.gdx.Gdx.graphics=(com.badlogic.gdx.Graphics)java.lang.reflect.Proxy.newProxyInstance(com.badlogic.gdx.Graphics.class.getClassLoader(),new Class<?>[]{com.badlogic.gdx.Graphics.class},(proxy,method,args)->method.getName().equals("getDeltaTime")?.016f:null);
            var game=new com.mariana.MarianaGame(java.nio.file.Path.of("build/freecam-mouse/save.properties"),java.nio.file.Path.of("build/freecam-mouse"),false,true).cheats(true);
            var preferences=game.getClass().getDeclaredField("preferences");preferences.setAccessible(true);
            preferences.set(game,new com.mariana.model.GameSettings().with(com.mariana.model.GameSettings.Key.INVERT,1));
            var sensitivity=game.getClass().getDeclaredField("sensitivity");sensitivity.setAccessible(true);sensitivity.setFloat(game,.24f);
            ScriptedInput mouse=new ScriptedInput();
            var scripted=game.getClass().getDeclaredField("scriptedInput");scripted.setAccessible(true);scripted.set(game,mouse);
            var filterField=game.getClass().getDeclaredField("mouseLook");filterField.setAccessible(true);
            var filter=(com.mariana.input.MouseLookFilter)filterField.get(game);
            var cameraField=game.getClass().getDeclaredField("freeCamera");cameraField.setAccessible(true);
            FreeCamera camera=(FreeCamera)cameraField.get(game);
            var update=game.getClass().getDeclaredMethod("updateFreeCamera");update.setAccessible(true);
            var controller=game.getClass().getDeclaredField("debugController");controller.setAccessible(true);controller.set(game,new DebugController());
            var consoleField=game.getClass().getDeclaredField("console");consoleField.setAccessible(true);
            DeveloperConsole console=new DeveloperConsole(line->"");consoleField.set(game,console);
            var toggle=game.getClass().getDeclaredMethod("toggleConsole");toggle.setAccessible(true);
            toggle.invoke(game);
            camera.enabled(true,new Vector3(),new Vector3(0,0,-1));
            toggle.invoke(game);
            var consumed=game.getClass().getDeclaredField("consoleInputConsumed");consumed.setAccessible(true);consumed.setBoolean(game,false);
            update.invoke(game);
            filter.advance(1);
            mouse.queue("look","20 -10");mouse.beginFrame(true);update.invoke(game);mouse.endFrame();
            FreeCamera expected=new FreeCamera();expected.look(4.8f,-2.4f);
            check(camera.direction.epsilonEquals(expected.direction,.00001f),"freecam uses virtual cursor, configured sensitivity and inverted look without a button");
            var captured=game.getClass().getDeclaredField("cursorCaptured");captured.setAccessible(true);
            check(captured.getBoolean(game),"closing console captures mouse for newly enabled freecam");
            Vector3 direction=new Vector3(camera.direction);
            toggle.invoke(game);update.invoke(game);
            check(camera.direction.equals(direction)&&!captured.getBoolean(game),"console releases mouse and blocks freecam look");
        } finally {com.badlogic.gdx.Gdx.input=originalInput;com.badlogic.gdx.Gdx.graphics=originalGraphics;}
    }

    private static void clockAndRecipes() {
        DebugController controller=new DebugController();DebugClock clock=controller.clock();
        clock.speed(.5f);clock.setFrozen(false);
        for(int i=0;i<60;i++)clock.nextDelta(true);
        check(clock.steps()==30,"slow motion keeps exact fixed ticks");
        clock.setFrozen(true);clock.requestSteps(3);
        for(int i=0;i<3;i++)check(clock.nextDelta(true)==DebugClock.STEP,"explicit steps ignore slow motion");
        check(clock.steps()==33&&clock.pending()==0&&clock.nextDelta(true)==0,"exact paused count");
        GameSession original=controller.practice(3);
        check(controller.recipe().equals("practice:3")&&original.dayNumber()==3,"practice recipe identifies actual day");
        original.tick(1,0,0,false);controller.practice(3);
        check(controller.session()!=original&&controller.session().timeRemaining()>original.timeRemaining(),"recipe resets fresh model");
        controller.cycleScenario();check(controller.recipe().equals(controller.scenario().label()),"cycled recipe stays consistent");
        HomecomingDirector director=new HomecomingDirector();
        for(int shot=1;shot<=5;shot++){director.debugSeekShot(shot);check(director.shotNumber()==shot,"exact shot seek");}
        reject(()->director.debugSeekShot(0));
        reject(()->DebugOptions.parse(new String[]{"--debug","--settings-dir","outside"}));
    }

    private static void hazardFactory() throws Exception {
        var spawn=GameSession.class.getDeclaredMethod("spawnHazard",int.class);spawn.setAccessible(true);
        Hazard.Type[] first={Hazard.Type.LEAK,Hazard.Type.WAVE,Hazard.Type.HEATWAVE,Hazard.Type.LEAK,Hazard.Type.LEAK};
        for(int day=1;day<=5;day++){
            GameSession session=practice(day);spawn.invoke(session,1);
            check(session.hazards().get(0).type()==first[day-1],"natural seeded introduction order day "+day);
            if (day>1) {
                spawn.invoke(session,1);
                check(session.hazards().stream().anyMatch(h -> h.type()==Hazard.Type.LEAK), "Hull leak is scheduled on day " + day);
            }
        }
        GameSession a=practice(1),b=practice(1);
        reject(()->a.developerSpawn(Hazard.Type.TYPHOON));
        spawn.invoke(a,1);spawn.invoke(b,1);
        check(a.hazards().equals(b.hazards()),"rejected spawn preserves seeded scheduler");
        GameSession forced=practice(1);forced.developerSpawn(Hazard.Type.LEAK);
        check(forced.hazards().get(0).type()==Hazard.Type.LEAK,"forced spawn uses real hazard");
        reject(()->forced.developerSpawn(Hazard.Type.LEAK));
        GameSession capped=practice(5);capped.developerSpawn(Hazard.Type.LEAK);capped.developerSpawn(Hazard.Type.LEAK);
        capped.developerSpawn(Hazard.Type.LEAK);capped.developerSpawn(Hazard.Type.LEAK);
        check(capped.hazards().size()==4,"Four leaks can share a Day 5 emergency period");
        reject(()->capped.developerSpawn(Hazard.Type.LEAK));
        reject(()->new GameSession(72831).developerSpawn(Hazard.Type.LEAK));
        for (Hazard.Type type : Hazard.Type.values()) {
            GameSession preview = practice(1);
            preview.developerPreviewHazard(type);
            check(preview.hazards().stream().anyMatch(h -> h.type()==type), "Panel can preview " + type);
        }
        GameSession fishPreview = practice(1);
        for (var species : com.mariana.model.Fish.Species.active()) {
            int lastId = fishPreview.fish().stream().mapToInt(com.mariana.model.FishView::id).max().orElseThrow();
            fishPreview.developerSpawnFish(species);
            check(fishPreview.fish().stream().anyMatch(f -> f.id()>lastId && f.species()==species), "Panel spawns " + species);
        }

    }

    private static GameSession practice(int day){GameSession s=new GameSession(72831);s.startPracticeDay(day);s.startDay();return s;}
    private static void cropValidation(){
        Map<String,Object> state=Map.of("targets",List.of(Map.of("id","ui:Practice a day","visible",true,"screen",List.of(30,40))));
        check(DebugEvidence.cropOptions(state,"crop=ui:Practice a day zoom=3").get("zoom").equals(3),"UI crops support labels containing spaces");
        reject(()->DebugEvidence.cropOptions(state,"crop=ui:Practice a day zoom=9"));
        reject(()->DebugEvidence.cropOptions(state,"crop=missing"));
    }
    private static void sandboxCampaignMode() throws Exception {
        DebugOptions options=DebugOptions.parse(new String[]{"--cheats"});
        check(options.cheats()&&!options.debug()&&!options.agent(),"normal sandbox is separate from frozen practice");
        check(options.save().startsWith("build")&&options.settings().startsWith("build"),"cheats never defaults to personal paths");
        reject(()->DebugOptions.parse(new String[]{"--cheats","--save-dir","outside"}));
        reject(()->DebugOptions.parse(new String[]{"--cheats","--settings-dir","outside"}));
        reject(()->DebugOptions.parse(new String[]{"--cheats","--debug"}));
        GameSession campaign=new GameSession(91);
        DebugController controller=new DebugController(campaign);
        check(controller.session()==campaign&&campaign.phase()==GameSession.Phase.STORY&&!controller.clock().frozen(),"sandbox retains normal title/story model and running clock");
        controller.clock().liveDelta(.04f,true);
        check(Math.abs(controller.clock().time()-.04)<.000001,"running sandbox follows wall time");
        controller.clock().setFrozen(true);controller.clock().requestSteps(1);
        check(controller.clock().liveDelta(.04f,true)==DebugClock.STEP,"paused sandbox steps exactly once");
        GameSession continued=new GameSession(92);controller.observe(continued);
        check(controller.session()==continued&&controller.recipe().equals("checkpoint"),"controller tracks replacement campaign");
        campaign.startDay();campaign.developerSpawn(Hazard.Type.LEAK);
        check(campaign.hazards().size()==1,"sandbox campaign uses actual capped hazard factory");
        check(campaign.finishDay()&&!campaign.family().history().isEmpty(),"sandbox skip records real family settlement");
        java.nio.file.Path directory=java.nio.file.Files.createTempDirectory(java.nio.file.Path.of("build"),"cheat-checkpoint-");
        java.nio.file.Path save=directory.resolve("save.properties");
        try {
            campaign.save(save);
            GameSession loaded=GameSession.load(save);
            check(loaded.phase()==campaign.phase()&&loaded.seed()==campaign.seed()&&loaded.family().history().equals(campaign.family().history()),"sandbox campaign remains persistable with existing save schema");
        } finally {java.nio.file.Files.deleteIfExists(save);java.nio.file.Files.delete(directory);}
    }
    private static void sandboxTitleDoesNotOverwriteSaves() throws Exception {
        java.nio.file.Path directory=java.nio.file.Files.createTempDirectory(java.nio.file.Path.of("build"),"cheat-title-");
        java.nio.file.Path save=directory.resolve("save.properties");
        var current=com.mariana.MarianaGame.class.getDeclaredField("session");current.setAccessible(true);
        var hasSave=com.mariana.MarianaGame.class.getDeclaredField("hasSave");hasSave.setAccessible(true);
        var checkpoint=com.mariana.MarianaGame.class.getDeclaredMethod("saveCheckpoint");checkpoint.setAccessible(true);
        var command=com.mariana.MarianaGame.class.getDeclaredMethod("developerCommand",String.class,String.class);command.setAccessible(true);
        try {
            var title=new com.mariana.MarianaGame(save,directory,false,true).cheats(true);
            current.set(title,new GameSession(93));
            check((boolean)checkpoint.invoke(title)&&!java.nio.file.Files.exists(save),"opening fresh sandbox title does not create a campaign");
            java.nio.file.Files.writeString(save,"unreadable save sentinel");
            title.dispose();
            check(java.nio.file.Files.readString(save).equals("unreadable save sentinel"),"closing failed-load title preserves corrupt save for recovery");
            java.nio.file.Files.delete(save);java.nio.file.Files.createDirectory(save);
            java.nio.file.Files.writeString(save.resolve("locked"),"keep");
            var game=new com.mariana.MarianaGame(save,directory,false,true).cheats(true);
            GameSession campaign=new GameSession(94);campaign.startDay();
            current.set(game,campaign);hasSave.setBoolean(game,true);
            try {
                command.invoke(game,"scenario","practice:2");
                throw new AssertionError("Setup discarded campaign after failed checkpoint");
            } catch(java.lang.reflect.InvocationTargetException rejected) {
                check(rejected.getCause() instanceof IllegalArgumentException,"save failure is a recoverable command refusal");
                check(current.get(game)==campaign&&!campaign.practiceMode(),"failed checkpoint preserves active campaign");
            }
            check(!java.nio.file.Files.exists(directory.resolve("save.properties.tmp")),"failed checkpoint removes its temporary file");
            check(java.nio.file.Files.readString(save.resolve("locked")).equals("keep"),"failed checkpoint preserves the destination");
            hasSave.setBoolean(game,false);game.dispose();
            java.nio.file.Files.delete(save.resolve("locked"));java.nio.file.Files.delete(save);
        } finally {
            if(java.nio.file.Files.isDirectory(save))java.nio.file.Files.deleteIfExists(save.resolve("locked"));
            java.nio.file.Files.deleteIfExists(save);
            java.nio.file.Files.deleteIfExists(directory.resolve("save.properties.tmp"));
            java.nio.file.Files.delete(directory);
        }
    }
    private static void type(DeveloperConsole console,String text){for(char c:text.toCharArray())console.typed(c);}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static void reject(Runnable call){try{call.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){}}
}
