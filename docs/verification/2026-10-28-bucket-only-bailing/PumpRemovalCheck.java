package com.fifthtide.model;
import com.fifthtide.FifthTideGame;
import com.fifthtide.model.*;
import java.lang.reflect.*;
import java.nio.file.Path;
public class PumpRemovalCheck {
 static void set(Object o,String n,Object v)throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 static Object get(Object o,String n)throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static Object call(Object o,String n,Class<?>[] types,Object...args)throws Exception {Method m=o.getClass().getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(o,args);}
 static void check(boolean b,String text){if(!b)throw new AssertionError(text);System.out.println("PASS "+text);}
 public static void main(String[] args)throws Exception {
  FifthTideGame game=new FifthTideGame(Path.of("build/pump-check-save"),Path.of("build/pump-check-captures"),false,true);
  GameSession session=new GameSession(9);session.startDay();set(game,"session",session);set(game,"equippedTool",Tool.BUCKET);
  check((Boolean)call(game,"walkable",new Class<?>[]{float.class,float.class},-2.7f,3.6f),"Former pump footprint is walkable");
  set(game,"playerX",-1.8f);set(game,"playerZ",2.7f);call(game,"findInteraction",new Class<?>[]{});
  check(get(game,"targetAction").toString().equals("NONE"),"Removed station has no special bailing interaction");
  set(game,"playerX",-3f);set(game,"playerZ",2.7f);call(game,"findInteraction",new Class<?>[]{});
  check(get(game,"targetAction").toString().equals("PUMP"),"Equipped bucket still bails at a rail");
  session.boat().addWater(20f);session.bailWater(.2f);check(session.flood()<20f,"Bucket action removes hull water");
 }
}
