package com.mariana;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.mariana.model.*;
import com.mariana.ui.*;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

/** Renders the keep-or-sell page at the shore and the tally it leads to. Run by hand. */
public final class ShoreChoiceGpuChecks extends ApplicationAdapter {
    private MarianaGame game;
    private Path root;
    private int frame,before,income,bills;
    /** One frame with a fresh Enter press, as a player settling at the shore. */
    private void renderEnter() {
        Input original=Gdx.input;
        Gdx.input=(Input)java.lang.reflect.Proxy.newProxyInstance(Input.class.getClassLoader(),new Class[]{Input.class},(p,m,a)->switch(m.getName()){
            case "isKeyJustPressed","isKeyPressed" -> (int)a[0]==Input.Keys.ENTER;
            case "isButtonJustPressed","isButtonPressed" -> false;
            default -> m.invoke(original,a);
        });
        try{game.render();}finally{Gdx.input=original;}
    }
    private boolean busy;
    private Object get(String name) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);return f.get(game);}
    private void set(String name,Object value) throws Exception {var f=MarianaGame.class.getDeclaredField(name);f.setAccessible(true);f.set(game,value);}
    private void call(String name) throws Exception {var m=MarianaGame.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(game);}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static void land(GameSession session,Fish.Species species,int count,int grams) throws Exception {
        Method landCatch=GameSession.class.getDeclaredMethod("landCatch",Fish.class);landCatch.setAccessible(true);
        for(int i=0;i<count;i++)landCatch.invoke(session,new Fish(9000+session.catchCount(),species,grams));
    }
    private void capture(String name) {
        var pixels=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toString()),pixels,-1,true);}finally{pixels.dispose();}
    }
    /** Puts a story Day at sea with this catch, then ends it so the next render opens the choice. */
    private void endDay(int day,long seed,Object[][] catchList) throws Exception {
        var session=GameSession.startStory(seed,day);
        session.skipMorning();
        for(Object[] c:catchList)land(session,(Fish.Species)c[0],(Integer)c[1],(Integer)c[2]);
        set("session",session);call("resetPlayer");set("previousPhase",GameSession.Phase.PLAYING);
        set("homecoming",MarianaGame.HomecomingView.NONE);set("shoreChoice",null);
        check(session.finishDay()&&session.awaitingShoreChoice(),"Day "+day+" waits at the shore");
    }
    private ShoreChoice choice() throws Exception {return (ShoreChoice)get("shoreChoice");}
    @Override public void create(){
        try{
            root=Files.createTempDirectory(Files.createDirectories(Path.of("build/verification/shore-choice")),"run-");
            System.out.println("CHOICE_CAPTURES "+root.toAbsolutePath());
            game=new MarianaGame(root.resolve("save.properties"),root,false,true,false,null,
                new SettingsStore(root.resolve("settings.properties")),new GameSettings().with(GameSettings.Key.MSAA,0));
            game.create();call("newGame");call("beginDay");
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @Override public void resize(int w,int h){if(game!=null)game.resize(w,h);}
    @Override public void render(){
        if(busy)return;busy=true;
        try{
            // Two frames per state: the first settles the page, the second is captured.
            switch(frame){
                case 1 -> endDay(2,51,new Object[][]{{Fish.Species.SARDINE,5,90},{Fish.Species.ROUND_SCAD,3,170},{Fish.Species.MACKEREL,2,450}});
                case 5 -> {
                    var c=choice();
                    check(c.sell(Fish.Species.SARDINE)&&c.sell(Fish.Species.SARDINE),"Sell takes kept sardines to market");
                    check(c.keep(Fish.Species.MACKEREL),"Keep takes a mackerel home");
                }
                case 9 -> {var c=choice();var session=(GameSession)get("session");before=session.coins();income=c.saleIncome();bills=c.bills();}
                case 13 -> endDay(3,52,new Object[][]{{Fish.Species.TUNA,1,2600},{Fish.Species.SARDINE,4,100},{Fish.Species.FLYING_FISH,2,300}});
                case 17 -> {Gdx.graphics.setWindowedMode(960,540);((GameHud)get("hud")).textScale(1.2f);}
            }
            if(frame==9)renderEnter();else game.render();
            switch(frame){
                case 2 -> {check(get("homecoming")==MarianaGame.HomecomingView.SUMMARY&&choice()!=null,"Day 2 opens the keep-or-sell page");}
                case 3 -> capture("choice-day2-suggested");
                case 7 -> capture("choice-day2-edited");
                case 9 -> {
                    var session=(GameSession)get("session");
                    check(choice()==null&&session.phase()==GameSession.Phase.SHOP&&session.settlement().saleIncome()==income
                        &&session.coins()==Math.max(0,before+income-bills),"Enter settles exactly what the page showed: choice="+choice()+" phase="+session.phase()+" coins="+session.coins()+" before="+before+" income="+income+" bills="+bills);
                    ((DaySummary)get("daySummary")).revealAll();
                }
                case 11 -> {check(choice()==null,"The tally follows the choice");capture("tally-day2-after-choice");}
                case 15 -> {
                    var tuna=choice().rows().stream().filter(r->r.species()==Fish.Species.TUNA).findFirst().orElseThrow();
                    check(tuna.kept()==1&&!tuna.canSell(),"The only tuna on Day 3 is locked to Keep");
                    check(!choice().sell(Fish.Species.TUNA),"Selling the only tuna is refused");
                    capture("choice-day3-tuna-locked");
                }
                case 19 -> capture("choice-day3-small-large-text");
            }
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"No GPU error");
            if(frame++==20){System.out.println("PASS shore choice captures");Gdx.app.exit();}
        }catch(Exception e){throw new IllegalStateException(e);}finally{busy=false;}
    }
    @Override public void dispose(){if(game!=null)game.dispose();}
    public static void main(String[] args){
        var c=new Lwjgl3ApplicationConfiguration();c.setWindowedMode(1280,720);c.setInitialVisible(false);
        c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(0);c.setBackBufferConfig(8,8,8,8,24,8,0);
        new Lwjgl3Application(new ShoreChoiceGpuChecks(),c);
    }
}
