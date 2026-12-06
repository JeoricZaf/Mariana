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
import com.mariana.model.Fish;
import com.mariana.model.FrameStats;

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
    private final BitmapFont body, bold, display, hand;
    private final BitmapFont fishingBody, fishingBold;

    private final Texture pixel, disk, cursor, emergencyVeil, fishingVeil, rainSplashTexture;
    private final CoastalArt art=new CoastalArt();
    private final NinePatch menuSurface=new NinePatch(art.panel,64,64,64,64);
    private boolean paperMode, menuMode;
    private static final Color PEN=Color.valueOf("3A3833"), PENCIL=Color.valueOf("706B5D");
    private static final Color MENU_IVORY=Color.valueOf("FFF1D6"), JOURNAL_INK=Color.valueOf("315F62");

    private static final Color FLOOD_BLUE=Color.valueOf("4F9DCE");
    private final GlyphLayout layout = new GlyphLayout();
    private final StringBuilder fpsText = new StringBuilder(20);
    private long heapSampleTime, heapUsedMb, heapMaxMb;
    private final Vector2 mouse = new Vector2();
    private final float[] gradientVertices = new float[20];
    private com.mariana.debug.HudInventory inventory;
    public void inventory(com.mariana.debug.HudInventory value) {inventory=value;}
    private boolean clicked, interactive=true,keyboard,activate;
    private int focus,buttonIndex,lastButtonCount;private float textScale=1;
    public void textScale(float scale){textScale=MathUtils.clamp(scale,1,1.2f);}
    public void keyboard(boolean enabled){keyboard=enabled;}
    public void resetFocus(){focus=0;}
    public void focus(int index){focus=Math.max(0,index);}


    public GameHud() {
        rainSplashTexture = new Texture(Gdx.files.internal("assets/rain-splash-overlay.png"));
        rainSplashTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        ShaderProgram defaults=SpriteBatch.createDefaultShader();
        splashShader=new ShaderProgram(defaults.getVertexShaderSource(),SPLASH_FRAGMENT);defaults.dispose();
        if(!splashShader.isCompiled())throw new IllegalStateException("Rain splash shader: "+splashShader.getLog());
        body = new BitmapFont(Gdx.files.internal("assets/coastal/serif.fnt"));
        bold = new BitmapFont(Gdx.files.internal("assets/coastal/serif-bold.fnt"));
        display = new BitmapFont(Gdx.files.internal("assets/coastal/heading.fnt"));
        hand = new BitmapFont(Gdx.files.internal("assets/coastal/notes.fnt"));
        fishingBody = new BitmapFont(Gdx.files.internal("assets/body.fnt"));
        fishingBold = new BitmapFont(Gdx.files.internal("assets/bold.fnt"));
        for (BitmapFont font : new BitmapFont[]{body,bold,display,hand,fishingBody,fishingBold}) {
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

        emergencyVeil=createEmergencyVeil();
        fishingVeil=createFishingVeil();
    }
    private static Texture createEmergencyVeil() {
        Pixmap mask=new Pixmap(48,24,Pixmap.Format.RGBA8888);
        mask.setBlending(Pixmap.Blending.None);
        for(int y=0;y<mask.getHeight();y++) {
            float vertical=MathUtils.clamp(Math.min(y,mask.getHeight()-1-y)/7f,0,1);
            for(int x=0;x<mask.getWidth();x++) {
                float horizontal=MathUtils.clamp(Math.min(x,mask.getWidth()-1-x)/9f,0,1);
                mask.setColor(.025f,.042f,.055f,.77f*vertical*horizontal);
                mask.drawPixel(x,y);
            }
        }
        Texture texture=new Texture(mask);
        mask.dispose();
        texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        return texture;
    }
    private static Texture createFishingVeil() {
        Pixmap mask=new Pixmap(128,48,Pixmap.Format.RGBA8888);
        mask.setBlending(Pixmap.Blending.None);
        for(int y=0;y<mask.getHeight();y++) {
            float vertical=veilOpacity(y,mask.getHeight(),.60f);
            for(int x=0;x<mask.getWidth();x++) {
                float horizontal=veilOpacity(x,mask.getWidth(),.56f);
                mask.setColor(.025f,.045f,.064f,.84f*vertical*horizontal);
                mask.drawPixel(x,y);
            }
        }
        Texture result=new Texture(mask);mask.dispose();
        result.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        return result;
    }
    private static float veilOpacity(int pixel,int length,float flatCenter) {
        float distance=Math.abs(2f*pixel/(length-1)-1);
        float edge=MathUtils.clamp((1-distance)/(1-flatCenter),0,1);
        return edge*edge*(3-2*edge);
    }
    public void resize(int width,int height) {
        if(width<=0||height<=0)return;
        // Keep the menu layout centered while overlays cover the entire display.
        viewport.setUnitsPerPixel(Math.max(1280f/width,720f/height));
        viewport.update(width,height,true);
        camera.position.set(640,360,0);camera.update();
    }
    private float left(){return (1280-viewport.getWorldWidth())/2;}
    public float bottom(){return (720-viewport.getWorldHeight())/2;}
    public void begin() {
        paperMode=false;menuMode=false;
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
    /** Water follows the actual viewport bounds, including wide and tall displays. */
    public void floodWater(float level,float time) {
        level=MathUtils.clamp(level,0,1);
        if(level<=0f)return;
        float x=left(),y=bottom(),width=viewport.getWorldWidth(),halfHeight=viewport.getWorldHeight()*.5f;
        float height=halfHeight*level,amplitude=16f*level*(1f-level),step=width/96f;
        for(int i=0;i<96;i++) {
            float from=x+i*step,to=from+step;
            float surface=height+amplitude*(.65f*MathUtils.sin(from*.018f-time*1.3f)
                +.35f*MathUtils.sin(from*.037f+time*.8f));
            surface=MathUtils.clamp(surface,0,halfHeight);
            rect(from,y,step+.1f,surface,FLOOD_BLUE,.24f+level*.12f);
            rect(from,y+surface-1.5f,step+.1f,1.5f,PAPER,.35f*level);
        }
    }
    public void panel(float x,float y,float w,float h,float alpha) {
        rect(x,y,w,h,INK,alpha);
        rect(x,y+h-1,w,1,PAPER,alpha*.16f);
    }
    public void statusMetric(String label,String value,float x,float y,float width) {
        panel(x,y,width,74,.85f);
        rect(x,y,2,74,TEAL,.65f);
        text("bold",label,x+18,y+61,15,TEAL);
        text("bold",value,x+18,y+34,25,PAPER);
    }
    public void frameStats(FrameStats stats, float y) {
        if(stats.size()==0)return;
        float x=28;
        panel(x,y,388,156,.84f);
        BitmapFont title=font("bold",15);
        title.setColor(PAPER);
        frameStat(title,"FPS",x+10,y+147,Math.round(stats.currentFps()),false);
        frameStat(title,"Avg",x+103,y+147,Math.round(stats.averageFps()),false);
        frameStat(title,"High",x+196,y+147,Math.round(stats.maxFps()),false);
        frameStat(title,"Low",x+289,y+147,Math.round(stats.minFps()),false);

        BitmapFont detail=font("body",13);
        detail.setColor(GOLD);
        frameStat(detail,"ms",x+10,y+125,Math.round(stats.frameMs()*10),true);
        frameStat(detail,"Avg",x+103,y+125,Math.round(stats.averageMs()*10),true);
        frameStat(detail,"Best",x+196,y+125,Math.round(stats.minMs()*10),true);
        frameStat(detail,"Worst",x+289,y+125,Math.round(stats.maxMs()*10),true);

        long now=System.nanoTime();
        if(heapMaxMb==0||now-heapSampleTime>=250_000_000L) {
            Runtime runtime=Runtime.getRuntime();
            heapUsedMb=(runtime.totalMemory()-runtime.freeMemory())/(1024*1024);
            heapMaxMb=runtime.maxMemory()/(1024*1024);
            heapSampleTime=now;
        }
        detail.setColor(MUTED);
        detail.draw(batch,"JVM heap",x+10,y+107);
        frameStatValue(detail,x+10,y+107,114,heapUsedMb,false);
        detail.draw(batch,"/",x+130,y+107);
        frameStatValue(detail,x+140,y+107,44,heapMaxMb,false);
        detail.draw(batch,"MB",x+190,y+107);

        float graphX=x+10, graphY=y+12, graphWidth=257;
        // Keep the 60 and 30 FPS guides spaced apart when a hitch expands the upper range.
        float graphMax=Math.max(50,stats.maxMs());
        int bars=Math.min(stats.size(),96);
        float step=graphWidth/96;
        for(int i=0;i<bars;i++) {
            float peak=0;
            int limit=(i+1)*stats.size()/bars;
            for(int j=i*stats.size()/bars;j<limit;j++)peak=Math.max(peak,stats.frameMsAt(j));
            rect(graphX+(96-bars+i)*step,graphY,step-.6f,frameGraphHeight(peak,graphMax),TEAL,.8f);
        }

        float sixtyY=graphY+frameGraphHeight(16.7f,graphMax), thirtyY=graphY+48;
        rect(graphX,sixtyY,graphWidth,1,PAPER,.45f);
        rect(graphX,thirtyY,graphWidth,1,PAPER,.45f);
        rect(graphX,graphY+frameGraphHeight(stats.averageMs(),graphMax),graphWidth,1.5f,GOLD,1);
        BitmapFont axis=font("body",11);
        axis.setColor(PAPER);
        float labelX=graphX+graphWidth+5;
        axis.draw(batch,"33.3",labelX,thirtyY+5);
        axis.draw(batch,"16.7",labelX,sixtyY+5);
    }
    private static float frameGraphHeight(float ms, float maxMs) {
        return ms<=33.3f?48*ms/33.3f:48+26*(ms-33.3f)/(maxMs-33.3f);
    }
    private void frameStat(BitmapFont font, String label, float x, float y, long value, boolean tenths) {
        font.draw(batch,label,x,y);
        frameStatValue(font,x,y,89,value,tenths);
    }
    private void frameStatValue(BitmapFont font, float x, float y, float width, long value, boolean tenths) {
        fpsText.setLength(0);
        if(tenths)fpsText.append(value/10).append('.').append(value%10);
        else fpsText.append(value);
        font.draw(batch,fpsText,x,y,width,Align.right,false);
    }
    public void hudPanel(float x,float y,float w,float h,float alpha) {
        horizontalGradient(x,y,w,h,INK,alpha*.78f,alpha*.38f);
    }
    public void titlePlaque(float x,float y,float w,float h) {
        inkRule(x,y+h*.15f,w*.6f,TEAL,.7f);
    }
    /** Shared chart-table treatment for menus; the live sea remains visible at the edges. */
    public void sheet(float x,float y,float w,float h) {
        paperMode=false;menuMode=false;
        dim(.38f);
        batch.setColor(1,1,1,.94f);menuSurface.draw(batch,x,y,w,h);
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
        BitmapFont f = type.equals("hand") ? hand : type.equals("display") ? display : type.equals("bold") ? bold : body;
        float nativeSize=type.equals("hand")||type.equals("display")?80:40;
        f.getData().setScale(size/nativeSize*textScale); return f;
    }
    public void text(String text,float x,float top,float size,Color color) { text("body",text,x,top,size,color); }
    public void text(String type,String text,float x,float top,float size,Color color) {
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font(type,size);
        if(!paperMode){f.setColor(INK.r,INK.g,INK.b,color.a*.8f);f.draw(batch,text,x+1,top-1);}
        f.setColor(color); f.draw(batch,text,x,top);
    }
    public void centered(String type,String text,float x,float top,float size,Color color) {
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font(type,size); f.setColor(color); layout.setText(f,text); f.draw(batch,layout,x-layout.width/2,top);
    }

    /** A compact, right-aligned alert with soft shading against bright sky and water. */
    public void emergencyNotice(String icon,String label,String detail,float right,float top) {
        float textRight=right-27;
        layout.setText(font("bold",18),label);
        float mainWidth=layout.width;
        if(!detail.isEmpty())layout.setText(font("body",15),detail);
        float shadeLeft=textRight-Math.max(mainWidth+33,layout.width)-36;
        float shadeBottom=top-(detail.isEmpty()?31:54);
        batch.setColor(Color.WHITE);
        batch.draw(emergencyVeil,shadeLeft,shadeBottom,right+32-shadeLeft,top+14-shadeBottom);
        float left=emergencyLabel(label,"bold",textRight,top,18);
        inkIcon(icon,left-33,top-20,24,Color.WHITE,1);
        line(right-16,top-10,right,top-10,1.6f,RED,1);
        if(!detail.isEmpty())emergencyLabel(detail,"body",textRight,top-24,15);
    }
    private float emergencyLabel(String label,String type,float right,float top,float size) {
        if(inventory!=null)inventory.text(label);
        BitmapFont font=font(type,size);
        font.setColor(MENU_IVORY);
        layout.setText(font,label);
        float left=right-layout.width;
        font.draw(batch,layout,left,top);
        return left;
    }
    void fishingShade(float x,float y,float width,float height) {
        batch.setColor(Color.WHITE);batch.draw(fishingVeil,x,y,width,height);
    }
    void fishingBand(float x,float y,float width,float height) {
        image(art.fishingBand,x,y,width,height,.7f);
    }

    void fishingKeyPrompt(String key,float center,float centerY,Color text,Color border) {
        if(inventory!=null) {inventory.text("Press");inventory.text(key);}
        fishingBody.getData().setScale(24f*textScale/28f);
        fishingBold.getData().setScale(28f*textScale/30f);
        layout.setText(fishingBody,"Press");
        float promptWidth=layout.width,promptHeight=layout.height;
        layout.setText(fishingBold,key);
        float keyWidth=layout.width,keyHeight=layout.height;
        float boxWidth=Math.max(44f*textScale,keyWidth+24f*textScale);
        float boxHeight=Math.max(40f*textScale,keyHeight+16f*textScale);
        float gap=12f*textScale;
        float left=center-(promptWidth+gap+boxWidth)/2;
        float boxX=left+promptWidth+gap,boxY=centerY-boxHeight/2;
        float stroke=2f*textScale;
        rect(boxX,boxY,boxWidth,stroke,border,1);
        rect(boxX,boxY+boxHeight-stroke,boxWidth,stroke,border,1);
        rect(boxX,boxY,stroke,boxHeight,border,1);
        rect(boxX+boxWidth-stroke,boxY,stroke,boxHeight,border,1);
        fishingBody.setColor(text);fishingBold.setColor(text);
        fishingBody.draw(batch,"Press",left,centerY+promptHeight/2);
        fishingBold.draw(batch,key,boxX+(boxWidth-keyWidth)/2,centerY+keyHeight/2);
    }
    void fishingLabel(String label,float center,float top,float size,Color color,boolean strong) {
        fishingLabel(label,center,top,size,color,strong,false);
    }
    void fishingLabel(String label,float center,float top,float size,Color color,boolean strong,boolean mouse) {
        if(inventory!=null)inventory.text(label);
        BitmapFont font = strong ? fishingBold : fishingBody;
        float scale = size * textScale / (strong ? 30 : 28);
        font.getData().setScale(scale);
        font.setColor(color);
        layout.setText(font,label);
        float iconSpace = mouse ? 22 * textScale : 0;
        if(layout.width > 416 - iconSpace) {
            font.getData().setScale(scale * (416 - iconSpace) / layout.width);
            layout.setText(font,label);
        }
        float left = center - (layout.width + iconSpace) / 2;
        if(mouse) {
            float height = 19 * textScale;
            float width = height * art.fishingMouse.getRegionWidth() / art.fishingMouse.getRegionHeight();
            image(art.fishingMouse,left,top - height + 1,width,height,1);
        }
        font.draw(batch,layout,left + iconSpace,top);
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
    /** As {@link #centeredWrap}, laid out for the whole line but showing only its first {@code shown} characters. */
    public float centeredWrap(String type,String text,int shown,float x,float top,float width,float size,Color color) {
        if(shown>=text.length())return centeredWrap(type,text,x,top,width,size,color);
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font(type,size);
        boolean markup=f.getData().markupEnabled;
        f.getData().markupEnabled=true;
        String hidden="[#"+new Color(color.r,color.g,color.b,0)+"]";
        String shownText=text.substring(0,Math.max(0,shown)).replace("[","[["),rest=text.substring(Math.max(0,shown)).replace("[","[[");
        try { layout.setText(f,shownText+hidden+rest,color,width,Align.center,true); }
        finally { f.getData().markupEnabled=markup; }
        f.draw(batch,layout,x-width/2,top); return layout.height;
    }
    public void label(String text,float x,float top,Color color) { text("bold",text,x,top,11,color); }
    public void bar(float x,float y,float width,float height,float fraction,Color color) {
        rect(x,y,width,height,PAPER,.12f);
        rect(x,y,width*MathUtils.clamp(fraction,0,1),height,color,1);
    }
    public boolean button(String label,String sub,float x,float y,float w,float h,boolean enabled,boolean primary) {
        return button(label,sub,x,y,w,h,enabled,primary,false,18);
    }
    boolean tab(String label,float x,float y,float w,float h,boolean selected) {
        return button(label,"",x,y,w,h,true,false,selected,18);
    }
    private boolean button(String label,String sub,float x,float y,float w,float h,boolean enabled,boolean primary,boolean selected,float labelInset) {
        if(inventory!=null) {Vector2 a=viewport.project(new Vector2(x,y+h)),b=viewport.project(new Vector2(x+w,y));inventory.button(label,a.x,Gdx.graphics.getHeight()-a.y,b.x-a.x,a.y-b.y,enabled&&interactive);}
        int index=buttonIndex++;
        boolean focused=keyboard&&index==focus;
        boolean hover=interactive&&mouse.x>=x&&mouse.x<=x+w&&mouse.y>=y&&mouse.y<=y+h;
        boolean emphasize = enabled && (hover || focused || primary || selected);
        Color fg = paperMode ? (enabled ? (emphasize ? JOURNAL_INK : PEN) : PENCIL)
            : (enabled ? (emphasize ? MENU_IVORY : PAPER) : MUTED);
        String type = paperMode ? "hand" : enabled && (primary || selected) ? "bold" : "body";
        float baseSize=paperMode?22:menuMode?22:16;
        int split=label.indexOf(": ");
        boolean hasValue = split>0&&sub.isEmpty()&&!paperMode&&!menuMode;
        String name = hasValue ? label.substring(0,split).stripTrailing() : label;
        BitmapFont f=font(type,hasValue?14:baseSize);
        layout.setText(f,name);
        float labelWidth = Math.min(w-labelInset-18,layout.width);
        float size = baseSize * Math.min(1,(w-labelInset-18)/Math.max(1,layout.width));
        float top=y+h-(sub.isEmpty()?(h-size*.76f)/2:10);
        if(paperMode || hasValue) rect(x+12,y,w-24,1,paperMode?PEN:MUTED,paperMode?.12f:.1f);
        if(hasValue) {
            String value=label.substring(split+2);
            float available=w*.44f-24;
            layout.setText(font("body",14),value);
            float valueSize=14*Math.min(1,available/Math.max(1,layout.width));
            text(type,name,x+18,top,14,fg);
            text("body",value,x+w*.56f,top,valueSize,enabled?TEAL:MUTED);
        } else text(type,label,x+labelInset,top,size,fg);
        if(!sub.isEmpty())text(sub,x+18,y+20,12,paperMode?PENCIL:MUTED);
        if(enabled && (selected || focused)) {
            Color ink = paperMode ? (selected ? JOURNAL_INK : PEN) : (selected ? TEAL : MENU_IVORY);

            rect(x+labelInset,y+5,Math.min(labelWidth,selected?112:56),2,ink,1);
        }
        if(enabled&&interactive&&((hover&&clicked)||(focused&&activate))) {clicked=false;activate=false;focus=index;return true;}
        return false;
    }
    public void key(String key,float x,float y,Color color) {
        rect(x,y,30,28,INK,.9f);rect(x,y,30,1,color,.8f);
        centered("bold",key,x+15,y+20,13,color);
    }
    public void fishIcon(float x,float y,float size,Color color) {
        fishSketch(Fish.Species.SARDINE,x-size*1.1f,y,size*2.2f,Color.WHITE);
    }
    public void stormIcon(float x,float y,float size,Color color) {
        circle(x,y,size*.32f,color,1);circle(x+size*.3f,y+size*.14f,size*.38f,color,1);circle(x+size*.63f,y,size*.28f,color,1);
        for(int i=0;i<3;i++) line(x+i*size*.25f,y-size*.42f,x+i*size*.25f-size*.12f,y-size*.64f,2,color,.8f);
    }

    public void rainSplash(float alpha,float phase,Color tint) {
        if(alpha<=0f)return;
        batch.setShader(splashShader);
        splashShader.setUniformf("u_screen",Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        splashLayer(alpha,phase,tint,false);splashLayer(alpha,(phase+.5f)%1f,tint,true);
        batch.setShader(null);
    }
    private void splashLayer(float alpha,float phase,Color tint,boolean mirrored) {
        float w=viewport.getWorldWidth(),h=viewport.getWorldHeight(),zw=w*1.2f,zh=h*1.2f;
        batch.setColor(tint.r,tint.g,tint.b,Math.min(alpha,1f)*.75f*(1f-Math.abs(2f*phase-1f)));
        batch.draw(rainSplashTexture,left()-(zw-w)/2,bottom()-(zh-h)*phase,zw,zh,
            0,0,rainSplashTexture.getWidth(),rainSplashTexture.getHeight(),mirrored,false);
    }
    public void inkRule(float x,float y,float width,Color color,float alpha) {
        for(int i=0;i<12;i++)line(x+width*i/12,y+MathUtils.sin(i*1.7f)*.45f,
            x+width*(i+1)/12,y+MathUtils.sin((i+1)*1.7f)*.45f,1,color,alpha);
    }
    public void menuStyle(boolean value){menuMode=value;if(value)paperMode=false;}
    public void dim(float alpha){rect(left(),bottom(),viewport.getWorldWidth(),viewport.getWorldHeight(),INK,alpha);}
    public void logo(float x,float y,float width) {
        image(art.logo,x,y,width,width*art.logo.getRegionHeight()/art.logo.getRegionWidth(),1);
    }
    public void journal(float x,float y,float w,float h) {
        dim(.35f);image(art.book,x,y,w,h,1);paperMode=true;menuMode=false;
    }
    public void paper(float x,float y,float w,float h) {
        dim(.35f);image(art.paper,x,y,w,h,1);paperMode=true;menuMode=false;
    }
    public boolean journalChoice(String label,float x,float y,float w,float h,boolean selected) {
        return button(label,"",x,y,w,h,true,false,selected,94);
    }
    public float handWrap(String text,float x,float top,float width,float size,Color color) {
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font("hand",size);layout.setText(f,text,color,width,Align.left,true);
        f.draw(batch,layout,x,top);return layout.height;
    }
    /** Bitmap icon atlas, with transparent edges and consistent visual size. */
    public void inkIcon(String kind,float x,float y,float size,Color c,float alpha) {
        if(kind.equals("alert-bird")) {
            float middle=x+size*.5f, low=y+size*.32f, high=y+size*.62f, stroke=size*.09f;
            line(x+size*.08f,y+size*.54f,x+size*.32f,high,stroke,c,alpha);
            line(x+size*.32f,high,middle,low,stroke,c,alpha);
            line(middle,low,x+size*.68f,high,stroke,c,alpha);
            line(x+size*.68f,high,x+size*.92f,y+size*.54f,stroke,c,alpha);
            return;
        }
        TextureRegion region=art.icon(kind);
        float scale=size/Math.max(region.getRegionWidth(),region.getRegionHeight());
        float w=region.getRegionWidth()*scale,h=region.getRegionHeight()*scale;
        batch.setColor(c.r,c.g,c.b,alpha*c.a);batch.draw(region,x+(size-w)/2,y+(size-h)/2,w,h);
    }
    /** Representative pencil illustration, never an exact species identification. */
    public void fishSketch(Fish.Species species,float x,float y,float w,Color color) {
        TextureRegion region=art.fish(species);
        float scale=Math.min(w/region.getRegionWidth(),w*.46f/region.getRegionHeight());
        float width=region.getRegionWidth()*scale,height=region.getRegionHeight()*scale;
        batch.setColor(1,1,1,color.a);batch.draw(region,x+(w-width)/2,y-height/2,width,height);
    }
    public void vignette(float strength) {
        float x=left(),y=bottom(),w=viewport.getWorldWidth(),h=viewport.getWorldHeight();
        for(int i=0;i<20;i++) {
            float alpha=strength*(1-i/20f)*.045f;
            rect(x+i*7,y,7,h,INK,alpha*8);rect(x+w-7-i*7,y,7,h,INK,alpha*8);
            rect(x,y+i*5,w,5,INK,alpha*6);rect(x,y+h-5-i*5,w,5,INK,alpha*6);
        }
    }

    public void dispose() { batch.dispose();body.dispose();bold.dispose();display.dispose();pixel.dispose();disk.dispose();art.dispose();hand.dispose();cursor.dispose();fishingBody.dispose();fishingBold.dispose();emergencyVeil.dispose();fishingVeil.dispose();rainSplashTexture.dispose();splashShader.dispose(); }
}
