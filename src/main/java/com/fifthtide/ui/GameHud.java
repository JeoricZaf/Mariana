package com.fifthtide.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.FitViewport;

/** Immediate-mode presentation; never changes money, catches or campaign state. */
public final class GameHud implements Disposable {
    public static final Color INK = Color.valueOf("111D23");
    public static final Color PANEL = Color.valueOf("101C24");
    public static final Color PAPER = Color.valueOf("F1EADB");
    public static final Color MUTED = Color.valueOf("A7B7B8");
    public static final Color GOLD = Color.valueOf("EAB76A");
    public static final Color TEAL = Color.valueOf("7EC9BA");
    public static final Color RED = Color.valueOf("F48E7D");
    private final SpriteBatch batch = new SpriteBatch();
    private final OrthographicCamera camera = new OrthographicCamera();
    private final FitViewport viewport = new FitViewport(1280, 720, camera);
    private final BitmapFont body, bold, display;
    private final Texture pixel, disk;
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector2 mouse = new Vector2();
    private final float[] gradientVertices = new float[20];
    private boolean clicked, interactive=true;

    public GameHud() {
        body = new BitmapFont(Gdx.files.internal("assets/body.fnt"));
        bold = new BitmapFont(Gdx.files.internal("assets/bold.fnt"));
        display = new BitmapFont(Gdx.files.internal("assets/display.fnt"));
        for (BitmapFont font : new BitmapFont[]{body,bold,display}) {
            font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            font.setUseIntegerPositions(false);
        }
        Pixmap p = new Pixmap(1,1, Pixmap.Format.RGBA8888); p.setColor(Color.WHITE); p.fill();
        pixel = new Texture(p); p.dispose();
        p = new Pixmap(64,64, Pixmap.Format.RGBA8888);
        for(int y=0;y<64;y++) for(int x=0;x<64;x++) {
            float d = (float)Math.sqrt((x-31.5f)*(x-31.5f)+(y-31.5f)*(y-31.5f));
            p.setColor(1,1,1,MathUtils.clamp(31.5f-d,0,1)); p.drawPixel(x,y);
        }
        disk = new Texture(p); p.dispose();
    }
    public void resize(int width,int height) { viewport.update(width,height,true); }
    public void begin() {
        viewport.apply();
        batch.setProjectionMatrix(camera.combined);
        mouse.set(Gdx.input.getX(),Gdx.input.getY()); viewport.unproject(mouse);
        clicked = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        batch.begin();
    }
    public void end() { batch.end(); }
    public void setInteractive(boolean interactive) { this.interactive=interactive; }
    public void rect(float x,float y,float w,float h,Color color,float alpha) {
        batch.setColor(color.r,color.g,color.b,alpha); batch.draw(pixel,x,y,w,h);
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
        batch.draw(pixel,v,0,v.length);
    }
    public void panel(float x,float y,float w,float h,float alpha) { rect(x,y,w,h,PANEL,alpha); }
    public void line(float x1,float y1,float x2,float y2,float thickness,Color color,float alpha) {
        float dx=x2-x1, dy=y2-y1, len=(float)Math.sqrt(dx*dx+dy*dy);
        batch.setColor(color.r,color.g,color.b,alpha);
        batch.draw(pixel,x1,y1,0,thickness/2,len,thickness,1,1,MathUtils.atan2(dy,dx)*MathUtils.radiansToDegrees,0,0,1,1,false,false);
    }
    public void circle(float x,float y,float radius,Color color,float alpha) {
        batch.setColor(color.r,color.g,color.b,alpha); batch.draw(disk,x-radius,y-radius,2*radius,2*radius);
    }
    private BitmapFont font(String type,float size) {
        BitmapFont f = type.equals("display") ? display : type.equals("bold") ? bold : body;
        float nativeSize=type.equals("display")?112:type.equals("bold")?30:28;
        f.getData().setScale(size/nativeSize); return f;
    }
    public void text(String text,float x,float top,float size,Color color) { text("body",text,x,top,size,color); }
    public void text(String type,String text,float x,float top,float size,Color color) {
        BitmapFont f=font(type,size); f.setColor(color); f.draw(batch,text,x,top);
    }
    public void centered(String type,String text,float x,float top,float size,Color color) {
        BitmapFont f=font(type,size); layout.setText(f,text); f.setColor(color); f.draw(batch,layout,x-layout.width/2,top);
    }
    public float wrap(String text,float x,float top,float width,float size,Color color) {
        BitmapFont f=font("body",size); layout.setText(f,text,color,width,Align.left,true); f.draw(batch,layout,x,top); return layout.height;
    }
    public void label(String text,float x,float top,Color color) { text("bold",text,x,top,11,color); }
    public void bar(float x,float y,float width,float height,float fraction,Color color) {
        rect(x,y,width,height,PAPER,.12f);
        rect(x,y,width*MathUtils.clamp(fraction,0,1),height,color,1);
    }
    public boolean button(String label,String sub,float x,float y,float w,float h,boolean enabled,boolean primary) {
        boolean hover=interactive&&mouse.x>=x&&mouse.x<=x+w&&mouse.y>=y&&mouse.y<=y+h;
        Color color=primary?GOLD:PANEL;
        rect(x,y,w,h,color,!enabled?.30f:primary?(hover?1:.92f):(hover?.96f:.83f));
        if(!primary) {
            rect(x,y,w,1,PAPER,hover?.55f:.2f); rect(x,y+h-1,w,1,PAPER,hover?.55f:.2f);
            rect(x,y,1,h,PAPER,.2f);rect(x+w-1,y,1,h,PAPER,.2f);
        }
        Color fg=enabled?(primary?INK:PAPER):MUTED;
        text("bold",label,x+20,y+h-(sub.isEmpty()?17:12),16,fg);
        if(!sub.isEmpty()) text(sub,x+20,y+20,11,primary?INK:MUTED);
        if(enabled) text("bold",">",x+w-30,y+h/2+8,18,fg);
        if(enabled&&hover&&clicked) { clicked=false; return true; }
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
    public void dispose() { batch.dispose();body.dispose();bold.dispose();display.dispose();pixel.dispose();disk.dispose(); }
}
