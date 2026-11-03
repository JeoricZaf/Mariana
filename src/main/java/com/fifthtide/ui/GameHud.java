package com.fifthtide.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;

/** Immediate-mode presentation; never changes money, catches or campaign state. */
public final class GameHud implements Disposable {
    public static final Color INK = Color.valueOf("10232E");
    public static final Color PANEL = Color.valueOf("203C4A");
    public static final Color PAPER = Color.valueOf("E8E4D6");
    public static final Color MUTED = Color.valueOf("B6C8C7");
    public static final Color GOLD = Color.valueOf("E6B56B");
    public static final Color TEAL = Color.valueOf("91C7BB");
    public static final Color RED = Color.valueOf("FF9A84");
    private final HudCanvas canvas;
    private int screenWidth=1280,screenHeight=720;
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector2 mouse = new Vector2();
    private final float[] gradientVertices = new float[20];
    private boolean clicked, interactive=true,keyboard,activate;
    private int focus,buttonIndex,lastButtonCount;private float textScale=1;
    public void textScale(float scale){textScale=MathUtils.clamp(scale,1,1.2f);}
    public void keyboard(boolean enabled){keyboard=enabled;}
    public void resetFocus(){focus=0;}


    public GameHud(HudCanvas canvas) { this.canvas=java.util.Objects.requireNonNull(canvas); }
    public void resize(int width,int height) { screenWidth=width;screenHeight=height;canvas.resize(width,height); }
    public void begin() {
        lastButtonCount=buttonIndex;buttonIndex=0;
        if(keyboard&&lastButtonCount>0){
            if(Gdx.input.isKeyJustPressed(Input.Keys.DOWN)||Gdx.input.isKeyJustPressed(Input.Keys.TAB)&&!Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT))focus=(focus+1)%lastButtonCount;
            if(Gdx.input.isKeyJustPressed(Input.Keys.UP)||Gdx.input.isKeyJustPressed(Input.Keys.TAB)&&Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT))focus=Math.floorMod(focus-1,lastButtonCount);
        }
        activate=keyboard&&(Gdx.input.isKeyJustPressed(Input.Keys.ENTER)||Gdx.input.isKeyJustPressed(Input.Keys.SPACE)||Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)||Gdx.input.isKeyJustPressed(Input.Keys.LEFT));
        float scale=Math.min(screenWidth/1280f,screenHeight/720f);
        int viewWidth=Math.round(1280*scale),viewHeight=Math.round(720*scale);
        mouse.set((Gdx.input.getX()-(screenWidth-viewWidth)/2)/(viewWidth/1280f),
            (screenHeight-Gdx.input.getY()-(screenHeight-viewHeight)/2)/(viewHeight/720f));
        clicked = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        canvas.begin();
    }
    public void end() { canvas.end(); }
    public void image(HudCanvas.Image region,float x,float y,float width,float height,float alpha) {
        if(region!=null){canvas.color(1,1,1,alpha);canvas.image(region,x,y,width,height);}
    }
    public void setInteractive(boolean interactive) { this.interactive=interactive; }
    public void rect(float x,float y,float w,float h,Color color,float alpha) {
        canvas.color(color.r,color.g,color.b,alpha); canvas.rect(x,y,w,h);
    }
    /** Smooth edge tint, with independently transparent left/right ends. */
    public void horizontalGradient(float x,float y,float w,float h,Color color,float leftAlpha,float rightAlpha) {
        float left=Color.toFloatBits(color.r,color.g,color.b,MathUtils.clamp(leftAlpha,0,1));
        float right=Color.toFloatBits(color.r,color.g,color.b,MathUtils.clamp(rightAlpha,0,1));
        float[] v=gradientVertices;
        v[0]=x;v[1]=y;v[2]=left;v[3]=0;v[4]=1;
        v[5]=x;v[6]=y+h;v[7]=left;v[8]=0;v[9]=0;
        v[10]=x+w;v[11]=y+h;v[12]=right;v[13]=1;v[14]=0;
        v[15]=x+w;v[16]=y;v[17]=right;v[18]=1;v[19]=1;
        canvas.gradient(v);
    }
    public void panel(float x,float y,float w,float h,float alpha) {
        rect(x,y,w,h,INK,alpha);
        rect(x,y+h-1,w,1,PAPER,alpha*.16f);
    }
    public void hudPanel(float x,float y,float w,float h,float alpha) {
        canvas.color(1,1,1,alpha);
        canvas.patch(false,x,y,w,h);
    }
    public void titlePlaque(float x,float y,float w,float h) {
        canvas.color(Color.WHITE); canvas.title(x,y,w,h);
    }
    /** Shared chart-table treatment for menus; the live sea remains visible at the edges. */
    public void sheet(float x,float y,float w,float h) {
        rect(0,0,1280,720,INK,.64f);
        hudPanel(x,y,w,h,1);
        rect(x+14,y+14,w-28,h-28,INK,.78f);
    }
    public void waves(float x,float y,float width,Color color) {
        for(int row=0;row<3;row++) for(int i=0;i<24;i++) {
            float a=i/24f*width,b=(i+1)/24f*width;
            line(x+a,y+row*7+MathUtils.sin(i*MathUtils.PI/6)*2,
                 x+b,y+row*7+MathUtils.sin((i+1)*MathUtils.PI/6)*2,1.5f,color,.8f);
        }
    }
    public void daylight(float x,float y,float radius,float progress) {
        for(int i=0;i<24;i++) {
            float a=MathUtils.PI*(1-i/24f),b=MathUtils.PI*(1-(i+1)/24f);
            line(x+MathUtils.cos(a)*radius,y+MathUtils.sin(a)*radius,
                 x+MathUtils.cos(b)*radius,y+MathUtils.sin(b)*radius,2,i/24f<progress?GOLD:MUTED,i/24f<progress?1:.3f);
        }
        float angle=MathUtils.PI*(1-MathUtils.clamp(progress,0,1));
        circle(x+MathUtils.cos(angle)*radius,y+MathUtils.sin(angle)*radius,4,GOLD,1);
    }
    public void line(float x1,float y1,float x2,float y2,float thickness,Color color,float alpha) {
        float dx=x2-x1, dy=y2-y1, len=(float)Math.sqrt(dx*dx+dy*dy);
        canvas.color(color.r,color.g,color.b,alpha);
        canvas.line(x1,y1,len,thickness,MathUtils.atan2(dy,dx)*MathUtils.radiansToDegrees);
    }
    public void circle(float x,float y,float radius,Color color,float alpha) {
        canvas.color(color.r,color.g,color.b,alpha); canvas.disk(x-radius,y-radius,2*radius,2*radius);
    }
    private BitmapFont font(String type,float size) {
        BitmapFont f = canvas.font(type);
        float nativeSize=type.equals("display")?112:type.equals("bold")?30:28;
        f.getData().setScale(size/nativeSize*(type.equals("display")?1:1.12f)); return f;
    }
    public void text(String text,float x,float top,float size,Color color) { text("body",text,x,top,size,color); }
    public void text(String type,String text,float x,float top,float size,Color color) {
        BitmapFont f=font(type,size); f.setColor(color);layout.setText(f,text);canvas.text(f,layout,x,top);
    }
    public void centered(String type,String text,float x,float top,float size,Color color) {
        BitmapFont f=font(type,size); f.setColor(color); layout.setText(f,text); canvas.text(f,layout,x-layout.width/2,top);
    }
    public float wrap(String text,float x,float top,float width,float size,Color color) {
        BitmapFont f=font("body",size); layout.setText(f,text,color,width,Align.left,true); canvas.text(f,layout,x,top); return layout.height;
    }
    public void label(String text,float x,float top,Color color) { text("bold",text,x,top,11,color); }
    public void bar(float x,float y,float width,float height,float fraction,Color color) {
        rect(x,y,width,height,PAPER,.12f);
        rect(x,y,width*MathUtils.clamp(fraction,0,1),height,color,1);
    }
    public boolean button(String label,String sub,float x,float y,float w,float h,boolean enabled,boolean primary) {
        int index=buttonIndex++;
        boolean focused=keyboard&&index==focus;
        boolean hover=interactive&&mouse.x>=x&&mouse.x<=x+w&&mouse.y>=y&&mouse.y<=y+h;
        canvas.color(1,1,1,enabled?1:.45f);
        canvas.patch(primary,x,y,w,h);
        if(enabled&&hover) rect(x+12,y+7,w-24,h-14,primary?PAPER:TEAL,.18f);
        Color fg=enabled?(primary?INK:PAPER):MUTED;
        BitmapFont f=font("bold",16);layout.setText(f,label);
        float size=16*Math.min(1,(w-44)/Math.max(1,layout.width));
        text("bold",label,x+18,y+h-(sub.isEmpty()?(h-16)/2:12),size,fg);
        if(!sub.isEmpty())text(sub,x+18,y+22,13,primary?INK:MUTED);
        if(focused){rect(x,y,w,2,GOLD,1);rect(x,y+h-2,w,2,GOLD,1);rect(x,y,2,h,GOLD,1);rect(x+w-2,y,2,h,GOLD,1);}
        if(enabled&&interactive&&((hover&&clicked)||(focused&&activate))) {clicked=false;activate=false;focus=index;return true;}
        return false;
    }
    public void key(String key,float x,float y,Color color) {
        rect(x,y,30,28,INK,.9f);rect(x,y,30,1,color,.8f);
        centered("bold",key,x+15,y+20,13,color);
    }
    public void fishIcon(float x,float y,float size,Color color) {
        circle(x,y,size*.45f,color,1);rect(x,y-size*.23f,size*.55f,size*.46f,color,1);
        line(x+size*.3f,y,x+size*.76f,y+size*.35f,size*.2f,color,1);
        line(x+size*.3f,y,x+size*.76f,y-size*.35f,size*.2f,color,1);
        circle(x-size*.22f,y+size*.10f,size*.07f,INK,1);
    }
    public void stormIcon(float x,float y,float size,Color color) {
        circle(x,y,size*.32f,color,1);circle(x+size*.3f,y+size*.14f,size*.38f,color,1);circle(x+size*.63f,y,size*.28f,color,1);
        for(int i=0;i<3;i++) line(x+i*size*.25f,y-size*.42f,x+i*size*.25f-size*.12f,y-size*.64f,2,color,.8f);
    }
    public void vignette(float strength) {
        for(int i=0;i<20;i++) {
            float alpha=strength*(1-i/20f)*.045f;
            rect(i*7,0,7,720,INK,alpha*8);rect(1273-i*7,0,7,720,INK,alpha*8);
            rect(0,i*5,1280,5,INK,alpha*6);rect(0,715-i*5,1280,5,INK,alpha*6);
        }
    }
    public void dispose() { canvas.dispose(); }
}
