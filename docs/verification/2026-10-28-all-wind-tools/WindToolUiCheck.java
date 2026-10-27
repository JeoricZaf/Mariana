import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.fifthtide.FifthTideGame;
import com.fifthtide.model.GameSession;
import com.fifthtide.render.SceneState;
import java.lang.reflect.*;
import java.nio.file.*;
import java.nio.file.Files;
import java.util.Arrays;
public class WindToolUiCheck extends ApplicationAdapter {
 static final Path OUT=Path.of("build/wind-tools-ui-check");
 static final Path SAVE=OUT.resolve("campaign/save.properties"), PRACTICE_SAVE=OUT.resolve("must-not-exist/save.properties");
 FifthTideGame game; int frame; GameSession campaign; byte[] saved; Input nativeInput; boolean passed;
 static Field field(String name)throws Exception {Field f=FifthTideGame.class.getDeclaredField(name);f.setAccessible(true);return f;}
 static void set(Object o,String n,Object v)throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 static Object get(Object o,String n)throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 Object call(String name,Class<?>[] types,Object...values)throws Exception {Method m=FifthTideGame.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(game,values);}
 void call(String name)throws Exception {call(name,new Class<?>[0]);}
 void capture(String name)throws Exception {call("capture",new Class<?>[]{String.class},name);}
 void check(boolean condition,String message){if(!condition)throw new AssertionError(message);System.out.println("PASS "+message);}
 public void create() {
  try {
   Files.createDirectories(SAVE.getParent());new GameSession(20261028).save(SAVE);saved=Files.readAllBytes(SAVE);
   game=new FifthTideGame(SAVE,OUT,false,true);game.create();game.resize(1280,720);campaign=(GameSession)get(game,"session");
   nativeInput=Gdx.input;Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(proxy,m,a)->{
    String n=m.getName();if(n.startsWith("isKey")||n.startsWith("isButton")||n.equals("justTouched")||n.equals("isTouched")||n.equals("isCursorCatched"))return false;
    if(n.equals("getDeltaX")||n.equals("getDeltaY")||n.equals("getX")||n.equals("getY"))return 0;
    if(n.equals("setCursorCatched")||n.equals("setCursorPosition"))return null;
    return m.invoke(nativeInput,a);
   });
  } catch(Throwable e){fail(e);}
 }
 void fail(Throwable e){e.printStackTrace();try{Files.writeString(OUT.resolve("RESULT.txt"),"FAIL: "+e);}catch(Exception ignored){}Gdx.app.exit();}
 public void render() {
  try {
   frame++;
   if(frame==1) {
    call("startPractice",new Class<?>[]{int.class},2);call("beginDay");
    Field tool=field("equippedTool");@SuppressWarnings({"unchecked","rawtypes"})Object bucket=Enum.valueOf((Class)tool.getType(),"BUCKET");tool.set(game,bucket);
    set(game,"playerX",3.3f);set(game,"playerZ",-1f);set(game,"yaw",90f);set(game,"pitch",-14f);set(game,"steadyCamera",true);
   }
   GameSession session=(GameSession)get(game,"session");
   if(frame==12) {
    Class<?> windType=Class.forName("com.fifthtide.model.WindHazard"),toolType=Class.forName("com.fifthtide.model.Tool");
    @SuppressWarnings({"unchecked","rawtypes"})Object bucket=Enum.valueOf((Class)toolType,"BUCKET");
    Constructor<?> constructor=windType.getDeclaredConstructor(int.class,float.class,float.class,toolType);constructor.setAccessible(true);
    @SuppressWarnings("unchecked")java.util.List<Object> hazards=(java.util.List<Object>)get(session,"activeHazards");hazards.add(constructor.newInstance(901,-2.6f,-2f,bucket));
    session.tick(4.6f,3.3f,-1f,false);
   }
   if(frame==22)session.recoverGear(2f);
   game.render();
   if(frame==10)capture("01-bucket-present");
   if(frame==20) {
    capture("02-bucket-blown-away");SceneState scene=(SceneState)get(game,"scene");
    check(!scene.selectedToolAvailable&&scene.gearLoose,"Blown bucket is unavailable and marked for recovery");
   }
   if(frame==30) {
    capture("03-bucket-recovered");SceneState scene=(SceneState)get(game,"scene");
    check(scene.selectedToolAvailable&&!scene.gearLoose,"Recovered bucket is restored in the held view and hotbar");
    passed=true;Files.writeString(OUT.resolve("RESULT.txt"),"PASS: Actual game rendered bucket before displacement, blank selected bucket slot with hidden held model, and restored bucket after recovery. Programmatic fixture, no native input.\n");Gdx.app.exit();
   }
  }catch(Throwable e){fail(e);}
 }
 public void resize(int w,int h){if(game!=null)game.resize(w,h);}
 public void dispose(){if(nativeInput!=null)Gdx.input=nativeInput;if(game!=null)game.dispose();System.out.println(passed?"MAIN UI CHECK PASSED":"MAIN UI CHECK FAILED");}
 public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide main UI verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(30);new Lwjgl3Application(new WindToolUiCheck(),c);}
}
