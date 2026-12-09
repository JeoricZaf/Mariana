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
    public static final Color INK = CoastalStyle.SLATE;
    public static final Color PANEL = CoastalStyle.SLATE_LIGHT;
    public static final Color PAPER = CoastalStyle.IVORY;
    public static final Color MUTED = CoastalStyle.MIST;
    public static final Color GOLD = CoastalStyle.AMBER;
    public static final Color TEAL = CoastalStyle.SEAFOAM;
    public static final Color RED = CoastalStyle.CORAL;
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
    private final Texture roundTexture, smallRoundTexture, ringTexture, smallRingTexture, circleRing, diamondTexture, logoShadowTexture;
    /** Rounded card fill and its hairline border, tinted per use; no textured panels anywhere. */
    private final NinePatch roundFill, roundEdge, smallFill, smallEdge;
    private final CoastalArt art=new CoastalArt();
    private boolean paperMode, menuMode;
    private static final Color PEN=CoastalStyle.NOTEBOOK_INK, PENCIL=CoastalStyle.NOTEBOOK_PENCIL;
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
        int r=(int)CoastalStyle.RADIUS,sr=(int)CoastalStyle.SMALL_RADIUS;
        roundTexture=roundedTexture(r*2+4,r,0);ringTexture=roundedTexture(r*2+4,r,1.4f);
        smallRoundTexture=roundedTexture(sr*2+4,sr,0);smallRingTexture=roundedTexture(sr*2+4,sr,1.25f);
        roundFill=new NinePatch(roundTexture,r+1,r+1,r+1,r+1);roundEdge=new NinePatch(ringTexture,r+1,r+1,r+1,r+1);
        smallFill=new NinePatch(smallRoundTexture,sr+1,sr+1,sr+1,sr+1);smallEdge=new NinePatch(smallRingTexture,sr+1,sr+1,sr+1,sr+1);
        circleRing=shapeTexture(64,(x,y)->{float d=(float)Math.hypot(x,y);return d<=31&&d>=25;});
        diamondTexture=shapeTexture(64,(x,y)->Math.abs(x)+Math.abs(y)<=31);
        logoShadowTexture=createLogoShadow();
    }
    private interface Shape { boolean inside(float x,float y); }
    /** An antialiased white mask, 4x4 supersampled, centred on the texture. */
    private static Texture shapeTexture(int size,Shape shape) {
        Pixmap mask=new Pixmap(size,size,Pixmap.Format.RGBA8888);
        mask.setBlending(Pixmap.Blending.None);
        float c=size/2f;
        for(int y=0;y<size;y++)for(int x=0;x<size;x++) {
            int hits=0;
            for(int sy=0;sy<4;sy++)for(int sx=0;sx<4;sx++)if(shape.inside(x+(sx+.5f)/4-c,y+(sy+.5f)/4-c))hits++;
            mask.setColor(1,1,1,hits/16f);mask.drawPixel(x,y);
        }
        Texture texture=new Texture(mask);mask.dispose();
        texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        return texture;
    }
    /** A rounded square of {@code radius}; with {@code stroke} > 0 only its border ring. */
    private static Texture roundedTexture(int size,float radius,float stroke) {
        float half=size/2f-.5f;
        return shapeTexture(size,(x,y)->{
            float qx=Math.abs(x)-(half-radius),qy=Math.abs(y)-(half-radius);
            float outside=(float)Math.hypot(Math.max(qx,0),Math.max(qy,0))+Math.min(Math.max(qx,qy),0)-radius;
            return outside<=0&&(stroke<=0||outside>=-stroke);
        });
    }
    /** A soft elliptical shade that keeps the ivory logo legible over bright sky without a box. */
    private static Texture createLogoShadow() {
        Pixmap mask=new Pixmap(128,48,Pixmap.Format.RGBA8888);
        mask.setBlending(Pixmap.Blending.None);
        for(int y=0;y<48;y++)for(int x=0;x<128;x++) {
            float dx=(x-63.5f)/64f,dy=(y-23.5f)/24f,d=dx*dx+dy*dy;
            float a=MathUtils.clamp(1-d,0,1);
            mask.setColor(CoastalStyle.SLATE.r,CoastalStyle.SLATE.g,CoastalStyle.SLATE.b,a*a);mask.drawPixel(x,y);
        }
        Texture texture=new Texture(mask);mask.dispose();
        texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        return texture;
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
    /** A small rounded slate card with a hairline border: rows, stats and compact surfaces. */
    public void panel(float x,float y,float w,float h,float alpha) {
        surface(smallFill,smallEdge,x,y,w,h,INK,alpha*.82f,PAPER,alpha*CoastalStyle.HAIRLINE);
    }
    /** A rounded translucent card: the shared surface of every HUD readout and sheet. */
    public void card(float x,float y,float w,float h,float alpha) {
        surface(roundFill,roundEdge,x,y,w,h,INK,alpha*CoastalStyle.CARD,PAPER,alpha*CoastalStyle.HAIRLINE);
    }
    private void surface(NinePatch fill,NinePatch edge,float x,float y,float w,float h,Color tint,float fillAlpha,Color line,float lineAlpha) {
        float min=fill==smallFill?CoastalStyle.SMALL_RADIUS*2+2:CoastalStyle.RADIUS*2+2;
        if(w<min||h<min){fill=smallFill;edge=smallEdge;}
        if(fillAlpha>0){batch.setColor(tint.r,tint.g,tint.b,MathUtils.clamp(fillAlpha,0,1));fill.draw(batch,x,y,w,h);}
        if(lineAlpha>0){batch.setColor(line.r,line.g,line.b,MathUtils.clamp(lineAlpha,0,1));edge.draw(batch,x,y,w,h);}
    }
    public void statusMetric(String label,String value,float x,float y,float width) {
        panel(x,y,width,74,.85f);
        rect(x+10,y+16,2,42,TEAL,.75f);
        text("bold",label,x+22,y+61,14,TEAL);
        text("bold",value,x+22,y+34,25,PAPER);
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
        card(x,y,w,h,alpha*.85f);
    }
    public void titlePlaque(float x,float y,float w,float h) {
        inkRule(x,y+h*.15f,w*.6f,TEAL,.7f);
    }
    /** Shared chart-table treatment for menus; the live sea remains visible at the edges. */
    public void sheet(float x,float y,float w,float h) {
        paperMode=false;menuMode=false;
        dim(CoastalStyle.SHEET_DIM);
        surface(roundFill,roundEdge,x,y,w,h,INK,.9f,PAPER,.24f);
        rect(x+CoastalStyle.RADIUS*2,y+h-1.5f,Math.min(160,w-CoastalStyle.RADIUS*4),1.5f,TEAL,.55f);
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
        if(menuMode) {
            // Menus sit straight on the scene: a soft halo keeps ivory text legible over foam and cloud.
            f.setColor(INK.r,INK.g,INK.b,color.a*.22f);
            for(int i=0;i<8;i++)f.draw(batch,text,x+MathUtils.cosDeg(i*45)*1.8f,top+MathUtils.sinDeg(i*45)*1.8f);
            f.setColor(INK.r,INK.g,INK.b,color.a*.6f);f.draw(batch,text,x+1.2f,top-1.6f);
        } else if(!paperMode){f.setColor(INK.r,INK.g,INK.b,color.a*.8f);f.draw(batch,text,x+1,top-1);}
        f.setColor(color); f.draw(batch,text,x,top);
    }
    public void centered(String type,String text,float x,float top,float size,Color color) {
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font(type,size);
        if(menuMode){layout.setText(f,text);float w=layout.width;text(type,text,x-w/2,top,size,color);return;}
        f.setColor(color); layout.setText(f,text); f.draw(batch,layout,x-layout.width/2,top);
    }

    /**
     * A brief gameplay hint, centred above the crosshair line (for example why Finish Day or bailing
     * did nothing). {@code alpha} fades it out. Styling hook for the coastal UI pass.
     */
    private final Color noticeColor=new Color();
    public void gameplayNotice(String text,float alpha) {
        if(text==null||text.isEmpty()||alpha<=0)return;
        if(inventory!=null)inventory.text(text);
        BitmapFont f=font("body",15);
        layout.setText(f,text);
        float w=layout.width+52;
        // Above the crosshair: clear of the cast charge, the interaction prompt and the line band below it.
        card(640-w/2,404,w,38,alpha);
        rect(640-w/2+14,404+12,2,14,GOLD,alpha*.9f);
        centered("body",text,640,431,15,noticeColor.set(PAPER.r,PAPER.g,PAPER.b,alpha));
    }

    public void diamond(float cx,float cy,float size,Color color,float alpha) {
        batch.setColor(color.r,color.g,color.b,alpha*color.a);batch.draw(diamondTexture,cx-size/2,cy-size/2,size,size);
    }
    private void ringMark(float cx,float cy,float size,Color color,float alpha) {
        batch.setColor(color.r,color.g,color.b,alpha);batch.draw(circleRing,cx-size/2,cy-size/2,size,size);
    }

    /**
     * The objective tracker: a light card in the top-left listing what the day asks of Carlo now. Required
     * lines carry a ring that fills with a sea-foam tick when done; optional lines an amber diamond, the
     * same mark as the world waypoint. Returns the card's bottom edge.
     */
    public float objectiveTracker(com.mariana.model.ObjectiveTracker.Snapshot tracker,String heading,float x,float top,float alpha) {
        if(tracker==null||tracker.empty()||alpha<=0)return top;
        float lineSize=15,lineHeight=25,padX=16,width=0;
        BitmapFont f=font("body",lineSize);
        for(var line:tracker.objectives()){layout.setText(f,line.text());width=Math.max(width,layout.width);}
        layout.setText(font("bold",12),heading.toUpperCase(java.util.Locale.ROOT));
        width=Math.max(width+(26),layout.width)+padX*2;
        width=Math.min(width,420);
        float height=34+tracker.objectives().size()*lineHeight+6;
        float y=top-height;
        card(x,y,width,height,alpha*.8f);
        text("bold",heading.toUpperCase(java.util.Locale.ROOT),x+padX,top-11,12,fade(TEAL,alpha));
        rect(x+padX,top-30,28,1.2f,TEAL,.5f*alpha);
        float lineTop=top-38;
        for(var line:tracker.objectives()) {
            float cy=lineTop-lineHeight*.5f+2;
            if(line.status()) {
                circle(x+padX+6,cy,2.5f,MUTED,alpha);
            } else if(line.optional()) {
                diamond(x+padX+6,cy,11,GOLD,line.done()?alpha*.5f:alpha);
                if(line.done())check(x+padX+6,cy,alpha);
            } else if(line.done()) {
                circle(x+padX+6,cy,7,TEAL,alpha);
                check(x+padX+6,cy,alpha);
            } else ringMark(x+padX+6,cy,14,PAPER,.8f*alpha);
            Color ink=line.done()?fade(MUTED,.85f*alpha):fade(line.optional()?SAND:PAPER,alpha);
            text("body",line.text(),x+padX+22,lineTop-4,lineSize,ink);
            lineTop-=lineHeight;
        }
        return y;
    }
    private void check(float cx,float cy,float alpha) {
        line(cx-3.6f,cy+.2f,cx-1,cy-2.6f,1.8f,INK,alpha);
        line(cx-1,cy-2.6f,cx+3.8f,cy+2.8f,1.8f,INK,alpha);
    }
    public static final Color SAND=CoastalStyle.SAND;
    private final Color fadeColor=new Color();
    private Color fade(Color color,float alpha){return fadeColor.set(color.r,color.g,color.b,color.a*alpha);}

    /**
     * A world waypoint already projected to window pixels (origin bottom-left). On screen it is an amber
     * diamond pin with its label; off screen, or behind Carlo, it rests on the nearest safe edge with a
     * chevron pointing the way.
     */
    public void waypoint(float screenX,float screenY,boolean behind,String label,String detail,float alpha) {
        if(alpha<=0)return;
        Vector2 at=viewport.unproject(new Vector2(screenX,Gdx.graphics.getHeight()-screenY));
        float minX=left()+46,maxX=left()+viewport.getWorldWidth()-46,minY=bottom()+130,maxY=bottom()+viewport.getWorldHeight()-120;
        float dx=at.x-640,dy=at.y-360;
        if(behind){dx=-dx;dy=-dy;if(Math.abs(dx)<1&&Math.abs(dy)<1)dy=-1;dy=Math.min(dy,-Math.abs(dx)*.2f);}
        boolean onScreen=!behind&&at.x>=minX&&at.x<=maxX&&at.y>=minY&&at.y<=maxY;
        float px=at.x,py=at.y;
        if(!onScreen) {
            float scale=Float.MAX_VALUE;
            if(dx>0)scale=Math.min(scale,(maxX-640)/dx);if(dx<0)scale=Math.min(scale,(minX-640)/dx);
            if(dy>0)scale=Math.min(scale,(maxY-360)/dy);if(dy<0)scale=Math.min(scale,(minY-360)/dy);
            if(scale==Float.MAX_VALUE)scale=0;
            px=640+dx*scale;py=360+dy*scale;
        }
        float bob=onScreen?MathUtils.sin(System.nanoTime()*1e-9f*2.2f)*2.5f:0;
        circle(px,py+bob,15,INK,.45f*alpha);
        diamond(px,py+bob,22,GOLD,alpha);
        diamond(px,py+bob,10,MENU_IVORY,alpha);
        if(!onScreen) {
            float angle=MathUtils.atan2(dy,dx);
            float cx=px+MathUtils.cos(angle)*22,cy=py+MathUtils.sin(angle)*22;
            float back=angle+MathUtils.PI,spread=.65f;
            line(cx,cy,cx+MathUtils.cos(back-spread)*9,cy+MathUtils.sin(back-spread)*9,2.2f,GOLD,alpha);
            line(cx,cy,cx+MathUtils.cos(back+spread)*9,cy+MathUtils.sin(back+spread)*9,2.2f,GOLD,alpha);
        }
        layout.setText(font("bold",13),label);
        float w=layout.width+24, h=detail.isEmpty()?26:44;
        float lx=MathUtils.clamp(px-w/2,minX-30,maxX+30-w), top=py+bob-22;
        card(lx,top-h,w,h,alpha*.95f);
        centered("bold",label,lx+w/2,top-7,13,fade(GOLD,alpha));
        if(!detail.isEmpty())centered("body",detail,lx+w/2,top-25,12,fade(PAPER,.85f*alpha));
    }

    /** What the interact key does here: a centred pill sized to its words, its bottom edge at {@code y}. */
    public void prompt(String text,float center,float y) {
        BitmapFont f=font("bold",17);layout.setText(f,text);
        float w=Math.max(220,layout.width+56),h=42;
        card(center-w/2,y,w,h,.88f);
        centered("bold",text,center,y+h/2+layout.height/2,17,PAPER);
    }

    /** The Finish Day hint: muted with a lock note while the day's goal is unmet, bright once M will end it. */
    public void finishDayHint(String key,boolean ready) {
        float x=1104,y=24,w=150,h=44;
        surface(roundFill,roundEdge,x,y,w,h,INK,ready?.66f:.38f,ready?TEAL:PAPER,ready?.6f:.14f);
        Color ink=ready?PAPER:fade(MUTED,.72f);
        key(key,x+12,y+8,ink);
        text("bold","Finish Day",x+52,y+(ready?29:33),16,ink);
        if(!ready)text("body","Goal not met",x+52,y+15,11,fade(MUTED,.7f));
    }

    /**
     * A spoken line as a warm subtitle: a soft rounded card sized to the line, the speaker as a small amber
     * caption above it. {@code top} is the caption's baseline top; {@code shown} letters are visible.
     */
    public void dialogue(String speaker,String line,int shown,float top,float alpha) {
        if(alpha<=0)return;
        float width=860,size=21;
        BitmapFont f=font("body",size);
        layout.setText(f,line,PAPER,width,Align.center,true);
        float textWidth=0;for(var run:layout.runs)textWidth=Math.max(textWidth,run.width);
        float textHeight=layout.height;
        float cardW=Math.min(width+48,Math.max(textWidth+64,220)),cardH=textHeight+50;
        float cardTop=top+12;
        card(640-cardW/2,cardTop-cardH,cardW,cardH,alpha*.78f);
        String name=speaker.toUpperCase(java.util.Locale.ROOT);
        if(!name.isEmpty()) {
            centered("bold",name,640,top,12,fade(GOLD,alpha));
            layout.setText(font("bold",12),name);
            float half=layout.width/2+12;
            rect(640-half-22,top-6,16,1.2f,GOLD,.6f*alpha);rect(640+half+6,top-6,16,1.2f,GOLD,.6f*alpha);
        }
        centeredWrap("body",line,shown,640,top-20,width,size,fade(PAPER,alpha));
    }

    /**
     * The Morning's Skip control in the bottom-right corner. Clickable when {@code clickable}; on foot,
     * with the cursor captured, it shows the Esc hint instead. Returns true on a click.
     */
    public boolean skipCorner(boolean clickable) {
        // Mouse only: it never takes keyboard focus, so Enter or Space on the Morning card still wakes Carlo.
        float x=1150,y=24,w=106,h=40;
        if(inventory!=null) {Vector2 a=viewport.project(new Vector2(x,y+h)),b=viewport.project(new Vector2(x+w,y));inventory.button("Skip",a.x,Gdx.graphics.getHeight()-a.y,b.x-a.x,a.y-b.y,clickable&&interactive);}
        boolean hover=clickable&&interactive&&mouse.x>=x&&mouse.x<=x+w&&mouse.y>=y&&mouse.y<=y+h;
        surface(roundFill,roundEdge,x,y,w,h,hover?PANEL:INK,hover?.88f:.55f,hover?TEAL:PAPER,hover?.6f:CoastalStyle.HAIRLINE);
        if(clickable)centered(hover?"bold":"body","Skip",x+w/2,y+27,15,hover?MENU_IVORY:PAPER);
        else {key("Esc",x+10,y+6,PAPER);text("body","Skip",x+52,y+27,15,PAPER);}
        if(hover&&clicked){clicked=false;return true;}
        return false;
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
        card(x,y,width,height,.92f);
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
        if(!paperMode) {
            boolean lit=enabled&&(hover||focused);
            if(menuMode) {
                // Title and pause menus stay text over the scene: a small amber marker shows the choice.
                if(lit)diamond(x+labelInset-11,top-size*.36f,9,GOLD,1);
            } else if(!hasValue||lit) {
                surface(smallFill,smallEdge,x,y,w,h,lit?PANEL:INK,lit?.82f:hasValue?.0f:.46f,
                    lit||primary&&enabled||selected?TEAL:PAPER,lit?.7f:primary&&enabled||selected?.45f:CoastalStyle.HAIRLINE*.8f);
            }
        }
        if(hasValue) {
            String value=label.substring(split+2);
            float available=w*.44f-24;
            layout.setText(font("body",14),value);
            float valueSize=14*Math.min(1,available/Math.max(1,layout.width));
            text(type,name,x+18,top,14,fg);
            text("body",value,x+w*.56f,top,valueSize,enabled?TEAL:MUTED);
        } else text(type,label,x+labelInset,top,size,fg);
        if(!sub.isEmpty())text(sub,x+18,menuMode?top-size-3:y+20,12,paperMode?PENCIL:menuMode?SAND:MUTED);
        if(enabled && (paperMode ? selected || focused : selected && !menuMode)) {
            Color ink = paperMode ? (selected ? JOURNAL_INK : PEN) : (selected ? TEAL : MENU_IVORY);

            rect(x+labelInset,y+5,Math.min(labelWidth,selected?112:56),2,ink,1);
        }
        if(enabled&&interactive&&((hover&&clicked)||(focused&&activate))) {clicked=false;activate=false;focus=index;return true;}
        return false;
    }
    public void key(String key,float x,float y,Color color) {
        surface(smallFill,smallEdge,x,y,30,28,INK,.82f,color,.55f*color.a);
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
        logo(x,y,width,0);
    }
    /** The bangka logo; {@code shade} adds a soft, borderless shadow so ivory strokes read over bright sky. */
    public void logo(float x,float y,float width,float shade) {
        float height=width*art.logo.getRegionHeight()/art.logo.getRegionWidth();
        if(shade>0){batch.setColor(1,1,1,shade);batch.draw(logoShadowTexture,x-width*.08f,y-height*.35f,width*1.16f,height*1.7f);}
        if(shade>0){batch.setColor(INK.r,INK.g,INK.b,.55f*shade);batch.draw(art.logo,x+1.5f,y-2,width,height);}
        image(art.logo,x,y,width,height,1);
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

    public void dispose() { roundTexture.dispose();smallRoundTexture.dispose();ringTexture.dispose();smallRingTexture.dispose();circleRing.dispose();diamondTexture.dispose();logoShadowTexture.dispose();batch.dispose();body.dispose();bold.dispose();display.dispose();pixel.dispose();disk.dispose();art.dispose();hand.dispose();cursor.dispose();fishingBody.dispose();fishingBold.dispose();emergencyVeil.dispose();fishingVeil.dispose();rainSplashTexture.dispose();splashShader.dispose(); }
}
