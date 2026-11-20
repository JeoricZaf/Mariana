package com.mariana.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

/** Immediate-mode presentation; never changes money, catches or campaign state. */
public final class GameHud implements Disposable {
    public static final Color INK = Color.valueOf("10232E");
    public static final Color PANEL = Color.valueOf("203C4A");
    public static final Color PAPER = Color.valueOf("E8E4D6");
    public static final Color MUTED = Color.valueOf("B6C8C7");
    public static final Color GOLD = Color.valueOf("E6B56B");
    public static final Color TEAL = Color.valueOf("91C7BB");
    public static final Color RED = Color.valueOf("FF9A84");
    private final SpriteBatch batch = new SpriteBatch();
    /** Default sprite shading, with alpha thinned near the screen centre so the fishing line stays readable. */
    private static final String SPLASH_FRAGMENT="#ifdef GL_ES\nprecision mediump float;\n#endif\n"
        +"varying vec4 v_color;varying vec2 v_texCoords;uniform sampler2D u_texture;uniform vec2 u_screen;"
        +"void main(){vec2 d=(gl_FragCoord.xy/u_screen-.5)*vec2(u_screen.x/u_screen.y,1.);"
        +"vec4 c=v_color*texture2D(u_texture,v_texCoords);gl_FragColor=vec4(c.rgb,c.a*mix(.3,1.,smoothstep(.1,.45,length(d))));}";
    private final ShaderProgram splashShader;
    private final OrthographicCamera camera = new OrthographicCamera();
    private final ScreenViewport viewport = new ScreenViewport(camera);
    private final BitmapFont body, bold, display;
    private final Texture pixel, disk, hudPanelTexture, primaryTexture, titleTexture, cursor, rainSplashTexture;
    private final NinePatch hudPanel, primaryButton;
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector2 mouse = new Vector2();
    private final float[] gradientVertices = new float[20];
    private com.mariana.debug.HudInventory inventory;
    public void inventory(com.mariana.debug.HudInventory value) {inventory=value;}
    private boolean clicked, interactive=true,keyboard,activate;
    private int focus,buttonIndex,lastButtonCount;private float textScale=1;
    public void textScale(float scale){textScale=MathUtils.clamp(scale,1,1.2f);}
    public void keyboard(boolean enabled){keyboard=enabled;}
    public void resetFocus(){focus=0;}


    public GameHud() {
        hudPanelTexture = new Texture(Gdx.files.internal("assets/hud-panel.png"));
        hudPanelTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        hudPanel = new NinePatch(hudPanelTexture, 48, 48, 48, 48);
        hudPanel.scale(.3f, .3f);
        primaryTexture = new Texture(Gdx.files.internal("assets/ui-primary.png"));
        primaryTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        primaryButton = new NinePatch(primaryTexture, 65, 65, 52, 52);
        primaryButton.scale(.22f, .22f);
        titleTexture = new Texture(Gdx.files.internal("assets/ui-title.png"));
        titleTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        rainSplashTexture = new Texture(Gdx.files.internal("assets/rain-splash-overlay.png"));
        rainSplashTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        ShaderProgram defaults=SpriteBatch.createDefaultShader();
        splashShader=new ShaderProgram(defaults.getVertexShaderSource(),SPLASH_FRAGMENT);defaults.dispose();
        if(!splashShader.isCompiled())throw new IllegalStateException("Rain splash shader: "+splashShader.getLog());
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
        p = new Pixmap(20,28,Pixmap.Format.RGBA8888);
        p.setColor(Color.BLACK);p.fillTriangle(1,1,1,24,18,17);p.fillTriangle(7,16,13,27,18,25);
        p.setColor(Color.WHITE);p.fillTriangle(3,5,3,21,14,16);p.fillTriangle(10,18,14,25,15,24);
        cursor=new Texture(p);p.dispose();
    }
    public void resize(int width,int height) {
        if(width<=0||height<=0)return;
        // Keep the menu layout centered while overlays cover the entire display.
        viewport.setUnitsPerPixel(Math.max(1280f/width,720f/height));
        viewport.update(width,height,true);
        camera.position.set(640,360,0);camera.update();
    }
    private float left(){return (1280-viewport.getWorldWidth())/2;}
    private float bottom(){return (720-viewport.getWorldHeight())/2;}
    public void begin() {
        if(inventory!=null)inventory.begin();
        lastButtonCount=buttonIndex;buttonIndex=0;
        if(keyboard&&lastButtonCount>0){
            if(Gdx.input.isKeyJustPressed(Input.Keys.DOWN)||Gdx.input.isKeyJustPressed(Input.Keys.TAB)&&!Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT))focus=(focus+1)%lastButtonCount;
            if(Gdx.input.isKeyJustPressed(Input.Keys.UP)||Gdx.input.isKeyJustPressed(Input.Keys.TAB)&&Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT))focus=Math.floorMod(focus-1,lastButtonCount);
        }
        activate=keyboard&&(Gdx.input.isKeyJustPressed(Input.Keys.ENTER)||Gdx.input.isKeyJustPressed(Input.Keys.SPACE)||Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)||Gdx.input.isKeyJustPressed(Input.Keys.LEFT));
        viewport.apply();
        batch.setProjectionMatrix(camera.combined);
        mouse.set(Gdx.input.getX(),Gdx.input.getY()); viewport.unproject(mouse);
        clicked = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        batch.begin();
    }
    public void end() {
        // Exclusive fullscreen can omit the native cursor even in GLFW's normal mode.
        if(Gdx.graphics.isFullscreen()&&!Gdx.input.isCursorCatched()) {
            batch.setColor(Color.WHITE);batch.draw(cursor,mouse.x,mouse.y-28,20,28);
        }
        batch.end();
    }
    public void image(TextureRegion region,float x,float y,float width,float height,float alpha) {
        batch.setColor(1,1,1,alpha);batch.draw(region,x,y,width,height);
    }
    public void setInteractive(boolean interactive) { this.interactive=interactive; }
    public void rect(float x,float y,float w,float h,Color color,float alpha) {
        batch.setColor(color.r,color.g,color.b,alpha); batch.draw(pixel,x,y,w,h);
    }
    /** Covers the whole window, including space beyond 16:9. */
    public void fill(Color color,float alpha) { rect(left(),bottom(),viewport.getWorldWidth(),viewport.getWorldHeight(),color,alpha); }
    /** Film bars at the real top and bottom window edges. */
    public void letterbox(float height) {
        float x=left(),w=viewport.getWorldWidth(),b=bottom();
        rect(x,b,w,height,Color.BLACK,1);rect(x,b+viewport.getWorldHeight()-height,w,height,Color.BLACK,1);
    }
    public void horizontalGradient(float x,float y,float w,float h,Color color,float leftAlpha,float rightAlpha) {
        if(y==0&&h==720){y=bottom();h=viewport.getWorldHeight();}
        if(x+w==1280)w-=left();
        if(x==0){x=left();w-=left();}
        float left=Color.toFloatBits(color.r,color.g,color.b,MathUtils.clamp(leftAlpha,0,1));
        float right=Color.toFloatBits(color.r,color.g,color.b,MathUtils.clamp(rightAlpha,0,1));
        float[] v=gradientVertices;
        v[0]=x;v[1]=y;v[2]=left;v[3]=0;v[4]=1;
        v[5]=x;v[6]=y+h;v[7]=left;v[8]=0;v[9]=0;
        v[10]=x+w;v[11]=y+h;v[12]=right;v[13]=1;v[14]=0;
        v[15]=x+w;v[16]=y;v[17]=right;v[18]=1;v[19]=1;
        batch.draw(pixel,v,0,v.length);
    }
    public void panel(float x,float y,float w,float h,float alpha) {
        rect(x,y,w,h,INK,alpha);
        rect(x,y+h-1,w,1,PAPER,alpha*.16f);
    }
    public void hudPanel(float x,float y,float w,float h,float alpha) {
        batch.setColor(1,1,1,alpha);
        hudPanel.draw(batch,x,y,w,h);
    }
    public void titlePlaque(float x,float y,float w,float h) {
        batch.setColor(Color.WHITE); batch.draw(titleTexture,x,y,w,h);
    }
    /** Shared chart-table treatment for menus; the live sea remains visible at the edges. */
    public void sheet(float x,float y,float w,float h) {
        rect(left(),bottom(),viewport.getWorldWidth(),viewport.getWorldHeight(),INK,.64f);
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
        batch.setColor(color.r,color.g,color.b,alpha);
        batch.draw(pixel,x1,y1,0,thickness/2,len,thickness,1,1,MathUtils.atan2(dy,dx)*MathUtils.radiansToDegrees,0,0,1,1,false,false);
    }
    public void circle(float x,float y,float radius,Color color,float alpha) {
        batch.setColor(color.r,color.g,color.b,alpha); batch.draw(disk,x-radius,y-radius,2*radius,2*radius);
    }
    private BitmapFont font(String type,float size) {
        BitmapFont f = type.equals("display") ? display : type.equals("bold") ? bold : body;
        float nativeSize=type.equals("display")?112:type.equals("bold")?30:28;
        f.getData().setScale(size/nativeSize*(type.equals("display")?1:1.12f)); return f;
    }
    public void text(String text,float x,float top,float size,Color color) { text("body",text,x,top,size,color); }
    public void text(String type,String text,float x,float top,float size,Color color) {
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font(type,size); f.setColor(color); f.draw(batch,text,x,top);
    }
    public void centered(String type,String text,float x,float top,float size,Color color) {
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font(type,size); f.setColor(color); layout.setText(f,text); f.draw(batch,layout,x-layout.width/2,top);
    }
    public float wrap(String text,float x,float top,float width,float size,Color color) {
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font("body",size); layout.setText(f,text,color,width,Align.left,true); f.draw(batch,layout,x,top); return layout.height;
    }
    /** Wraps within {@code width}, each line centered on {@code x}. Returns the block height. */
    public float centeredWrap(String type,String text,float x,float top,float width,float size,Color color) {
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font(type,size); layout.setText(f,text,color,width,Align.center,true); f.draw(batch,layout,x-width/2,top); return layout.height;
    }
    public void label(String text,float x,float top,Color color) { text("bold",text,x,top,11,color); }
    public void bar(float x,float y,float width,float height,float fraction,Color color) {
        rect(x,y,width,height,PAPER,.12f);
        rect(x,y,width*MathUtils.clamp(fraction,0,1),height,color,1);
    }
    public boolean button(String label,String sub,float x,float y,float w,float h,boolean enabled,boolean primary) {
        if(inventory!=null) {Vector2 a=viewport.project(new Vector2(x,y+h)),b=viewport.project(new Vector2(x+w,y));inventory.button(label,a.x,Gdx.graphics.getHeight()-a.y,b.x-a.x,a.y-b.y,enabled&&interactive);}
        int index=buttonIndex++;
        boolean focused=keyboard&&index==focus;
        boolean hover=interactive&&mouse.x>=x&&mouse.x<=x+w&&mouse.y>=y&&mouse.y<=y+h;
        batch.setColor(1,1,1,enabled?1:.45f);
        if(primary) primaryButton.draw(batch,x,y,w,h);
        else hudPanel.draw(batch,x,y,w,h);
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
    /** Two tinted splash layers falling half a loop apart and crossfaded, so coverage never dips; alpha 0 skips the draw. */
    public void rainSplash(float alpha,float phase,Color tint) {
        if(alpha<=0f)return;
        batch.setShader(splashShader);
        splashShader.setUniformf("u_screen",Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        splashLayer(alpha,phase,tint,false);splashLayer(alpha,(phase+.5f)%1f,tint,true);
        batch.setShader(null);
    }
    /** One 20%-zoomed layer sliding down through its overscan; triangle weights of the two layers always sum to 1. */
    private void splashLayer(float alpha,float phase,Color tint,boolean mirrored) {
        float w=viewport.getWorldWidth(),h=viewport.getWorldHeight(),zw=w*1.2f,zh=h*1.2f;
        batch.setColor(tint.r,tint.g,tint.b,Math.min(alpha,1f)*.75f*(1f-Math.abs(2f*phase-1f)));
        batch.draw(rainSplashTexture,left()-(zw-w)/2,bottom()-(zh-h)*phase,zw,zh,
            0,0,rainSplashTexture.getWidth(),rainSplashTexture.getHeight(),mirrored,false);
    }
    public void vignette(float strength) {
        float x=left(),y=bottom(),w=viewport.getWorldWidth(),h=viewport.getWorldHeight();
        for(int i=0;i<20;i++) {
            float alpha=strength*(1-i/20f)*.045f;
            rect(x+i*7,y,7,h,INK,alpha*8);rect(x+w-7-i*7,y,7,h,INK,alpha*8);
            rect(x,y+i*5,w,5,INK,alpha*6);rect(x,y+h-5-i*5,w,5,INK,alpha*6);
        }
    }
    public void dispose() { batch.dispose();body.dispose();bold.dispose();display.dispose();pixel.dispose();disk.dispose();hudPanelTexture.dispose();primaryTexture.dispose();titleTexture.dispose();cursor.dispose();rainSplashTexture.dispose();splashShader.dispose(); }
}
