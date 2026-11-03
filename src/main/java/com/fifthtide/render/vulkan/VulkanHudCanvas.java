package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Array;
import com.fifthtide.ui.HudCanvas;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.*;
import static org.lwjgl.system.MemoryUtil.*;

/** Dynamic native UI: one reusable mapped mesh, ordered texture ranges, original BMFont layout. */
public final class VulkanHudCanvas implements HudCanvas {
    /** Borrowed sampled-image region; the world owns its thumbnail atlas. */
    public record Region(long set,float u,float v,float u2,float v2){}
    private record Texture(VulkanResources.Image image,long set) { }
    private record Range(long set,int first,int count) { }
    private final VulkanRenderer renderer;
    private final Map<String,Texture> textures=new LinkedHashMap<>();
    private final Map<String,BitmapFont> fonts=new LinkedHashMap<>();
    private final Map<BitmapFont,Texture> fontTextures=new IdentityHashMap<>();
    private final List<Range> ranges=new ArrayList<>();
    private final VulkanResources.Mesh mesh;
    private static final int MAX_QUADS=32768;
    private final ByteBuffer vertices=memAlloc(MAX_QUADS*4*48);
    private final Matrix4 projection=new Matrix4(),identity=new Matrix4();
    private final Color color=new Color(Color.WHITE);
    private int quads,width=1280,height=720;
    public int frames,peakQuads;
    public VulkanHudCanvas(VulkanRenderer renderer){
        this.renderer=renderer;mesh=new VulkanResources.Mesh(renderer.context,MAX_QUADS);
        for(String name:new String[]{"body","bold","display"}){
            var data=new BitmapFont.BitmapFontData(VulkanModel.resource("assets/"+name+".fnt"),false);
            BitmapFont font=new BitmapFont(data,Array.with(new TextureRegion()),false){
                @Override protected void load(BitmapFontData d){
                    BufferedImage image=VulkanModel.image(d.imagePaths[0]);
                    for(Glyph[] page:d.glyphs)if(page!=null)for(Glyph g:page)if(g!=null){
                        g.u=g.srcX/(float)image.getWidth();g.u2=(g.srcX+g.width)/(float)image.getWidth();
                        g.v=(g.srcY+g.height)/(float)image.getHeight();g.v2=g.srcY/(float)image.getHeight();
                    }
                }
            };
            font.setOwnsTexture(false);font.setUseIntegerPositions(false);fonts.put(name,font);
            fontTextures.put(font,texture(name,VulkanModel.image(data.imagePaths[0])));
        }
        texture("panel",VulkanModel.image("assets/hud-panel.png"));texture("primary",VulkanModel.image("assets/ui-primary.png"));texture("title",VulkanModel.image("assets/ui-title.png"));
        BufferedImage pixel=new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB);pixel.setRGB(0,0,-1);texture("pixel",pixel);
        com.badlogic.gdx.graphics.Pixmap pixmap=new com.badlogic.gdx.graphics.Pixmap(64,64,com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
        BufferedImage disk=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
        try{for(int y=0;y<64;y++)for(int x=0;x<64;x++){float d=(float)Math.sqrt((x-31.5f)*(x-31.5f)+(y-31.5f)*(y-31.5f));pixmap.setColor(1,1,1,com.badlogic.gdx.math.MathUtils.clamp(31.5f-d,0,1));pixmap.drawPixel(x,y);int p=pixmap.getPixel(x,y);disk.setRGB(x,y,(p>>>8)|(p<<24));}}finally{pixmap.dispose();}texture("disk",disk);
    }
    private Texture texture(String key,BufferedImage pixels){var image=VulkanResources.texture(renderer.context,pixels,!key.equals("disk"));var t=new Texture(image,renderer.texture(image));textures.put(key,t);return t;}
    public void resize(int w,int h){width=w;height=h;}
    public void begin(){renderer.awaitFrame();vertices.clear();ranges.clear();quads=0;
        float scale=Math.min(width/1280f,height/720f);int vw=Math.round(1280*scale),vh=Math.round(720*scale);
        // Full framebuffer projection with the same integer FitViewport letterbox rectangle.
        float sx=width/(float)vw,sy=height/(float)vh;
        projection.setToOrtho2D(-(width-vw)/2*1280f/vw,-(height-vh)/2*720f/vh,1280*sx,720*sy);
    }
    public void end(){vertices.flip();mesh.update(vertices,quads);frames++;peakQuads=Math.max(peakQuads,quads);}
    public void appendDraws(List<VulkanRenderer.Draw> draws){for(var r:ranges)draws.add(new VulkanRenderer.Draw(mesh,r.set,projection,identity,1,1,1,1,true,r.first,r.count));}
    public void color(float r,float g,float b,float a){color.set((int)(r*255)/255f,(int)(g*255)/255f,(int)(b*255)/255f,((int)(a*255)&254)/254f);}
    private void vertex(float x,float y,float u,float v,Color c){vertices.putFloat(x).putFloat(y).putFloat(0).putFloat(0).putFloat(0).putFloat(1).putFloat(u).putFloat(v).putFloat(c.r).putFloat(c.g).putFloat(c.b).putFloat(c.a);}
    private void range(Texture t){if(quads>=MAX_QUADS)throw new IllegalStateException("UI capacity exceeded");int first=quads*6;
        if(!ranges.isEmpty()&&ranges.get(ranges.size()-1).set==t.set){var prev=ranges.remove(ranges.size()-1);ranges.add(new Range(t.set,prev.first,prev.count+6));}else ranges.add(new Range(t.set,first,6));quads++;
    }
    private void quad(Texture t,float x,float y,float w,float h,float u,float v,float u2,float v2){range(t);vertex(x,y,u,v2,color);vertex(x,y+h,u,v,color);vertex(x+w,y+h,u2,v,color);vertex(x+w,y,u2,v2,color);}
    public void image(Image image,float x,float y,float w,float h){
        if(image.handle() instanceof Region r){quad(new Texture(null,r.set),x,y,w,h,r.u,r.v,r.u2,r.v2);return;}
        if(!(image.handle() instanceof String name))throw new IllegalArgumentException("Unknown Vulkan UI image");quad(textures.get(name),x,y,w,h,0,0,1,1);
    }
    public void title(float x,float y,float w,float h){quad(textures.get("title"),x,y,w,h,0,0,1,1);}
    public void rect(float x,float y,float w,float h){quad(textures.get("pixel"),x,y,w,h,0,0,1,1);}
    public void disk(float x,float y,float w,float h){quad(textures.get("disk"),x,y,w,h,0,0,1,1);}
    public void patch(boolean primary,float x,float y,float w,float h){
        Texture t=textures.get(primary?"primary":"panel");float bx=primary?65:48,by=primary?52:48,scale=primary?.22f:.3f;
        float[] xs={x,x+bx*scale,x+w-bx*scale,x+w},ys={y,y+by*scale,y+h-by*scale,y+h};
        float[] us={0,bx/t.image.width,1-bx/t.image.width,1},vs={1,1-by/t.image.height,by/t.image.height,0};
        // Match NinePatch: inset ONLY the stretched dimension of the middle row/column.
        for(int row=0;row<3;row++)for(int col=0;col<3;col++){
            float u=us[col],u2=us[col+1],v=vs[row+1],v2=vs[row];
            if(col==1){u+=.5f/t.image.width;u2-=.5f/t.image.width;}if(row==1){v+=.5f/t.image.height;v2-=.5f/t.image.height;}
            quad(t,xs[col],ys[row],xs[col+1]-xs[col],ys[row+1]-ys[row],u,v,u2,v2);
        }
    }
    public void gradient(float[] v){range(textures.get("pixel"));for(int i=0;i<20;i+=5){Color c=new Color();Color.abgr8888ToColor(c,v[i+2]);c.a*=255f/254f;vertex(v[i],v[i+1],v[i+3],v[i+4],c);}}
    public void line(float x,float y,float length,float thickness,float degrees){
        range(textures.get("pixel"));double a=Math.toRadians(degrees);float c=(float)Math.cos(a),s=(float)Math.sin(a),ox=-s*thickness/2,oy=c*thickness/2;
        vertex(x-ox,y+thickness/2-oy,0,1,color);vertex(x+ox,y+thickness/2+oy,0,0,color);vertex(x+c*length+ox,y+thickness/2+s*length+oy,1,0,color);vertex(x+c*length-ox,y+thickness/2+s*length-oy,1,1,color);
    }
    public BitmapFont font(String name){return fonts.get(name);}
    public void text(BitmapFont font,GlyphLayout layout,float x,float y){var cache=font.getCache();cache.clear();cache.addText(layout,x,y);float[] v=cache.getVertices();int n=cache.getVertexCount(0);Texture t=fontTextures.get(font);
        for(int q=0;q<n;q+=20){range(t);for(int k=q;k<q+20;k+=5){Color c=new Color();Color.abgr8888ToColor(c,v[k+2]);c.a*=255f/254f;vertex(v[k],v[k+1],v[k+3],v[k+4],c);}}
    }
    public void dispose(){renderer.awaitDisposal();mesh.close();for(var t:textures.values()){renderer.releaseTexture(t.set);t.image.close();}textures.clear();for(var f:fonts.values())f.dispose();memFree(vertices);}
}
