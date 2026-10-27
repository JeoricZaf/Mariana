package com.fifthtide.model;
import com.badlogic.gdx.*;
import java.lang.reflect.*;
public class QuickHopCheck {
 public static void main(String[] args)throws Exception {
  Input previous=Gdx.input;
  Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(p,m,a)->m.getReturnType()==boolean.class?false:m.getReturnType()==int.class?0:m.getReturnType()==float.class?0f:null);
  try {
   for(float dt:new float[]{1f/30f,1f/60f,1f/120f}) {
    GameSession s=new GameSession(9);s.startDay();var game=ToolInputCheck.game(s);ToolInputCheck.set(game,"jumpSpeed",3.7f);ToolInputCheck.call(game,"sampleFishingButtons");
    float time=0,peak=0;
    do {ToolInputCheck.call(game,"movePlayer",dt);time+=dt;peak=Math.max(peak,(Float)ToolInputCheck.get(game,"jumpHeight"));}while(((Float)ToolInputCheck.get(game,"jumpHeight")>0||(Float)ToolInputCheck.get(game,"jumpSpeed")!=0)&&time<2);
    if(time<.3f||time>.5f||peak<.3f)throw new AssertionError("Unexpected hop: "+time+" / "+peak);
    System.out.printf("PASS %d FPS: airtime %.3fs, peak %.3fm%n",Math.round(1/dt),time,peak);
   }
  } finally {Gdx.input=previous;}
 }
}
