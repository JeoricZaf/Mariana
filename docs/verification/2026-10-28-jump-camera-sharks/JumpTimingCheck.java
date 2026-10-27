package com.fifthtide.model;
import com.badlogic.gdx.*;
import java.lang.reflect.*;
public class JumpTimingCheck {
 static boolean spaceDown,spaceJust,leftCtrl,rightCtrl;
 static float run(float dt,int mode)throws Exception {
  GameSession session=new GameSession(42);session.startDay();var game=ToolInputCheck.game(session);
  float elapsed=0,peak=0;
  for(int frame=0;frame<400;frame++) {
   spaceDown=true;spaceJust=frame==0;leftCtrl=mode==1||mode==3&&elapsed>=.25f;rightCtrl=mode==2;
   ToolInputCheck.call(game,"sampleFishingButtons");ToolInputCheck.call(game,"movePlayer",dt);elapsed+=dt;
   float height=(Float)ToolInputCheck.get(game,"jumpHeight");peak=Math.max(peak,height);
   if(height==0f&&(Float)ToolInputCheck.get(game,"jumpSpeed")==0f)break;
  }
  if(mode==0&&(elapsed<.66f||elapsed>.84f||peak<.65f))throw new AssertionError("Normal jump no longer has original feel: "+elapsed+" / "+peak);
  spaceJust=false;for(int i=0;i<8;i++)ToolInputCheck.call(game,"movePlayer",dt);
  if((Float)ToolInputCheck.get(game,"jumpHeight")!=0f)throw new AssertionError("Holding Space repeated a grounded jump");
  System.out.printf("PASS %d FPS mode %d: airtime %.3fs, peak %.3fm%n",Math.round(1/dt),mode,elapsed,peak);return elapsed;
 }
 public static void main(String[] args)throws Exception {
  Input old=Gdx.input;
  Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(p,m,a)->{
   if(m.getName().equals("isKeyPressed")||m.getName().equals("isKeyJustPressed")) {
    int key=(Integer)a[0];boolean just=m.getName().equals("isKeyJustPressed");
    return key==Input.Keys.SPACE?(just?spaceJust:spaceDown):key==Input.Keys.CONTROL_LEFT?leftCtrl:key==Input.Keys.CONTROL_RIGHT&&rightCtrl;
   }
   if(m.getReturnType()==boolean.class)return false;if(m.getReturnType()==int.class)return 0;if(m.getReturnType()==float.class)return 0f;return null;
  });
  try {for(float dt:new float[]{1f/30f,1f/60f,1f/120f}) {
   float normal=run(dt,0),left=run(dt,1),right=run(dt,2),midair=run(dt,3);
   if(left>=normal*.55f||Math.abs(left-right)>.001f||midair>=normal*.9f)throw new AssertionError("Ctrl must accelerate falling from either key or during a jump");
  }}finally{Gdx.input=old;}
 }
}
