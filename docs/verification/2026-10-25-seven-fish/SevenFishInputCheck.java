import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.fifthtide.*;
import com.fifthtide.model.*;
import java.nio.file.*;
import java.lang.reflect.*;

/** Native-input fixture: F2 selects the next paused challenge; gameplay still reads real keys. */
public class SevenFishInputCheck extends ApplicationAdapter {
    private final Fish.Species[] kinds={Fish.Species.MACKEREL,Fish.Species.SARDINE,Fish.Species.ANCHOVY};
    private final FifthTideGame game=new FifthTideGame(Path.of("build/seven-fish-native/save.properties"),Path.of("build/seven-fish-native"),false,true);
    private int index;
    private void set(String name,Object value)throws Exception {Field f=FifthTideGame.class.getDeclaredField(name);f.setAccessible(true);f.set(game,value);}
    private void fixture() {
        try {
            GameSession session=null;float x=0,z=0;
            for(int i=0;i<2000;i++) {
                session=new GameSession(i*0x9E3779B97F4A7C15L);session.startDay();SpotView spot=session.spots().get(0);
                x=Math.max(-3.6f,Math.min(3.6f,spot.x()));z=Math.max(-7.1f,Math.min(7.1f,spot.z()));
                session.startFishing(spot.id(),x,z,false);
                if(session.fishing().species()==kinds[index])break;
            }
            if(session.fishing().species()!=kinds[index])throw new AssertionError("Fixture species missing");
            while(session.fishing().state()==FishingState.WAITING)session.tick(.001f,x,z,false);
            set("session",session);set("title",false);set("paused",true);set("help",false);
            set("playerX",x);set("playerZ",z);set("yaw",-69f);set("pitch",-17f);set("seenCatch",0);set("catchFlash",0f);
            set("cursorCaptured",false);Gdx.input.setCursorCatched(false);
            System.out.println("FIXTURE "+kinds[index]+" key="+session.fishing().requiredKey()+" X="+x+" Z="+z);
        }catch(Exception e){throw new RuntimeException(e);}
    }
    public void create(){game.create();game.resize(1280,720);fixture();}
    public void render(){if(Gdx.input.isKeyJustPressed(Input.Keys.F2)){index=(index+1)%kinds.length;fixture();}game.render();}
    public void resize(int w,int h){game.resize(w,h);}
    public void dispose(){game.dispose();}
    public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide — Seven Fish Input Check");c.setWindowedMode(1280,720);c.disableAudio(true);new Lwjgl3Application(new SevenFishInputCheck(),c);}
}
