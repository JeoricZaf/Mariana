import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.utils.ScreenUtils;
import com.fifthtide.*;
import com.fifthtide.model.*;
import java.nio.file.*;
import java.lang.reflect.*;

public class FishingHudCheck extends ApplicationAdapter {
    GameSession fixture; int frames;
    final FifthTideGame game=new FifthTideGame(Path.of("build/random-bite-check/save.properties"),Path.of("build/random-bite-check"),false,true);
    void set(String name,Object value)throws Exception{Field f=FifthTideGame.class.getDeclaredField(name);f.setAccessible(true);f.set(game,value);}
    public void create(){
        game.create();game.resize(1280,720);
        try{
            fixture=new GameSession(2);fixture.startDay();
            SpotView spot=fixture.spots().get(0);
            float x=Math.max(-3.6f,Math.min(3.6f,spot.x())),z=Math.max(-7.1f,Math.min(7.1f,spot.z()));
            if(!fixture.startFishing(spot.id(),x,z,false))throw new AssertionError("Cast failed");
            set("session",fixture);set("title",false);set("playerX",x);set("playerZ",z);set("yaw",-69f);set("pitch",-17f);
        }catch(Exception e){throw new RuntimeException(e);}
    }
    void capture(String name){Pixmap p=ScreenUtils.getFrameBufferPixmap(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());PixmapIO.writePNG(Gdx.files.local("build/random-bite-check/"+name+".png"),p,-1,true);p.dispose();}
    public void render(){
        game.render();
        if(++frames==2){
            if(fixture.fishing().state()!=FishingState.WAITING)throw new AssertionError("Waiting fixture required");
            capture("waiting-no-bar");
            int ticks=0;
            while(fixture.fishing().state()==FishingState.WAITING&&ticks++<501)fixture.tick(.02f,true);
            if(fixture.fishing().state()!=FishingState.STRIKE)throw new AssertionError("No bite within ten seconds");
            System.out.println("PASS waiting rendered; bite after additional "+ticks*.02f+" simulated seconds");
        }
        if(frames==3){capture("bite-challenge");System.out.println("PASS species challenge rendered after bite: "+fixture.fishing().species());Gdx.app.exit();}
    }
    public void dispose(){game.dispose();}
    public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide fishing HUD verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(false);new Lwjgl3Application(new FishingHudCheck(),c);}
}
