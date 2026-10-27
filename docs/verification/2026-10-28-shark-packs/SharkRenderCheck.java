package com.fifthtide.model;
import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Vector3;
import com.fifthtide.FifthTideGame;
import com.fifthtide.render.*;
import java.nio.file.*;
import java.nio.file.Files;
import java.lang.reflect.*;
import java.util.List;
public class SharkRenderCheck extends ApplicationAdapter {
 static final Path OUT=Path.of("build/shark-packs-render");
 WorldRenderer world; PerspectiveCamera camera; SceneState scene; GameSession pack; int frame; boolean passed;
 static Object get(Object o,String n)throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String n,Object v)throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 void check(boolean value,String message){if(!value)throw new AssertionError(message);System.out.println("PASS "+message);}
 void capture(String name)throws Exception {Files.createDirectories(OUT);Pixmap image=Pixmap.createFromFrameBuffer(0,0,1280,720);PixmapIO.writePNG(Gdx.files.absolute(OUT.resolve(name+".png").toAbsolutePath().toString()),image,-1,true);image.dispose();}
 public void create(){try{
  world=new WorldRenderer();world.resize(1280,720);camera=new PerspectiveCamera(65,1280,720);camera.near=.08f;camera.far=650;
  camera.position.set(13,20,-17);camera.lookAt(0,0,0);camera.update();scene=new SceneState();scene.cinematic=true;scene.rodVisible=false;scene.day=2;scene.dayProgress=.35f;scene.storm=.15f;
  pack=new GameSession(551);pack.startPracticeDay(5);pack.startDay();pack.spawnSharkPack();pack.spawnSharkPack();check(pack.hazards().size()==3,"Three concurrent sharks are available for rendering");
  GameSession aiming=new GameSession(9);aiming.startDay();
  @SuppressWarnings("unchecked")List<Hazard> hazards=(List<Hazard>)get(aiming,"activeHazards");hazards.add(new SharkHazard(901,4.7f,0));hazards.add(new SharkHazard(902,4.7f,1));
  FifthTideGame game=new FifthTideGame(OUT.resolve("unused-save"),OUT,false,true);set(game,"session",aiming);set(game,"equippedTool",Tool.SPEAR);set(game,"playerX",3.3f);set(game,"playerZ",0f);
  PerspectiveCamera aimCamera=new PerspectiveCamera(75,1280,720);aimCamera.position.set(3.3f,2.65f,0);aimCamera.direction.set(1.4f,-1.3f,1).nor();set(game,"camera",aimCamera);
  Method method=FifthTideGame.class.getDeclaredMethod("findInteraction");method.setAccessible(true);method.invoke(game);
  check((Integer)get(game,"targetShark")==902,"Spear targets the best-aimed shark instead of the first in the list");
 }catch(Throwable e){fail(e);}}
 void fail(Throwable e){e.printStackTrace();Gdx.app.exit();}
 public void render(){try{
  frame++;scene.time=frame/30f;scene.sharks.clear();
  if(frame<=6){float x=frame<=3?-4.7f:4.7f,z=((frame-1)%3-1)*4.8f;scene.sharks.add(new SceneState.SharkVisual(x,z,0,5));}
  else for(HazardView h:pack.hazards())scene.sharks.add(new SceneState.SharkVisual(h.x(),h.z(),h.progress(),h.timeRemaining()));
  world.render(camera,scene,1f/30f);
  if(frame<=6){ModelInstance shark=(ModelInstance)get(world,"shark");Vector3 forward=new Vector3(0,0,-1).rot(shark.transform).nor();float side=scene.sharks.get(0).x<0?-1:1;check(forward.dot(new Vector3(-side,0,0))>.99f,"Nose points toward hull at rail position "+frame);}
  if(frame==20)capture("01-three-sharks-facing-hull");
  if(frame==21){camera.position.set(-10,8,-12);camera.lookAt(0,.4f,-1);camera.update();}
  if(frame==30){capture("02-port-shark-facing-hull");passed=true;Files.writeString(OUT.resolve("RESULT.txt"),"PASS: Three sharks rendered together; all six rail poses point nose-first toward hull; best-aimed spear target selected. Programmatic fixture, no native input.\n");Gdx.app.exit();}
 }catch(Throwable e){fail(e);}}
 public void dispose(){if(world!=null)world.dispose();System.out.println(passed?"SHARK RENDER CHECK PASSED":"SHARK RENDER CHECK FAILED");}
 public static void main(String[] args){Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();c.setTitle("Fifth Tide shark orientation verification");c.setWindowedMode(1280,720);c.disableAudio(true);c.useVsync(false);c.setForegroundFPS(30);new Lwjgl3Application(new SharkRenderCheck(),c);}
}
