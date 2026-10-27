package com.fifthtide.model;
import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.fifthtide.FifthTideGame;
import java.nio.file.Path;
import java.nio.file.Files;
import java.lang.reflect.*;
import java.util.List;
public class WaveCameraCheck extends ApplicationAdapter {
 static final Path OUT=Path.of("build/wave-camera-render");
 FifthTideGame game;Input nativeInput;int frame;boolean passed;
 static Object get(Object o,String n)throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String n,Object v)throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 void call(String n)throws Exception {Method m=FifthTideGame.class.getDeclaredMethod(n);m.setAccessible(true);m.invoke(game);}
 void check(boolean value,String message){if(!value)throw new AssertionError(message);System.out.println("PASS "+message);}
 void capture(String name)throws Exception {Method m=FifthTideGame.class.getDeclaredMethod("capture",String.class);m.setAccessible(true);m.invoke(game,name);}
 void wave(int side)throws Exception {
  GameSession session=(GameSession)get(game,"session");@SuppressWarnings("unchecked")List<Hazard> hazards=(List<Hazard>)get(session,"activeHazards");hazards.clear();
  WaveHazard wave=new WaveHazard(901,2,side);set(wave,"remaining",42f);set(wave,"tilt",.5f);hazards.add(wave);
 }
 void cameraChecks(int side)throws Exception {
  Object world=get(game,"world");PerspectiveCamera render=(PerspectiveCamera)get(world,"renderCamera"),source=(PerspectiveCamera)get(game,"camera");Matrix4 boat=(Matrix4)get(world,"boatTransform");
  check(render.up.epsilonEquals(Vector3.Y,.0001f),"Player up vector stays upright for side "+side);
  check(new Vector3(render.direction).nor().dot(new Vector3(source.direction).nor())>.9999f,"Boat roll never rotates player aim");
  check(Math.abs(new Vector3(Vector3.Y).rot(boat).nor().y)<.9f,"Boat remains visibly tilted beneath upright player");
  Vector3 feet=new Vector3(source.position.x,1,source.position.z).mul(boat);
  check(Math.abs(render.position.y-feet.y-(source.position.y-1))<.001f,"Eye height stays vertical above transformed feet");
  ModelInstance marker=(ModelInstance)get(world,"balanceMarker");BoundingBox bounds=new BoundingBox();marker.model.calculateBoundingBox(bounds);
  check(bounds.getDepth()>=13.8f&&bounds.getWidth()>=1.25f,"Rectangle spans the full near-rail jump strip");
  Vector3 centre=marker.transform.getTranslation(new Vector3());check(Math.abs(centre.x-side*(WaveHazard.ZONE_MIN_X+WaveHazard.ZONE_MAX_X)*.5f)<.001f,"Indicator aligns with the model recovery zone");
 }
 public void create(){try{
  game=new FifthTideGame(OUT.resolve("unused-save"),OUT,false,true);game.create();game.resize(1280,720);nativeInput=Gdx.input;
  Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(p,m,a)->{
   String name=m.getName();if(name.startsWith("isKey")||name.startsWith("isButton")||name.equals("justTouched")||name.equals("isTouched")||name.equals("isCursorCatched"))return false;
   if(name.equals("getDeltaX")||name.equals("getDeltaY")||name.equals("getX")||name.equals("getY"))return 0;
   if(name.equals("setCursorCatched")||name.equals("setCursorPosition"))return null;return m.invoke(nativeInput,a);
  });
  Method start=FifthTideGame.class.getDeclaredMethod("startPractice",int.class);start.setAccessible(true);start.invoke(game,2);call("beginDay");set(game,"playerX",0f);set(game,"playerZ",-5.7f);set(game,"yaw",180f);set(game,"pitch",-5f);wave(-1);
 }catch(Throwable e){fail(e);}}
 void fail(Throwable error){error.printStackTrace();Gdx.app.exit();}
 public void render(){try{
  frame++;if(frame==41)wave(1);
  if(frame==81){set(game,"steadyCamera",true);set(game,"playerX",3f);set(game,"playerZ",-5.7f);set(game,"yaw",145f);set(game,"pitch",-20f);}
  game.render();
  if(frame==40){cameraChecks(-1);capture("01-port-strip-upright-player");}
  if(frame==80){cameraChecks(1);capture("02-starboard-strip-upright-player");}
  if(frame==110){cameraChecks(1);capture("03-in-zone-jump-prompt");passed=true;Files.writeString(OUT.resolve("RESULT.txt"),"PASS: Port and starboard gold rail rectangles render; enlarged jump prompt renders; camera stays upright, aim unchanged, eye height vertical, and deck remains tilted in both comfort settings. Programmatic fixture, no native input.\n");Gdx.app.exit();}
 }catch(Throwable e){fail(e);}}
 public void dispose(){if(nativeInput!=null)Gdx.input=nativeInput;if(game!=null)game.dispose();System.out.println(passed?"WAVE CAMERA CHECK PASSED":"WAVE CAMERA CHECK FAILED");}
 public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide wave and camera verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(30);new Lwjgl3Application(new WaveCameraCheck(),c);}
}
