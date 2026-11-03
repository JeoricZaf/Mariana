package com.fifthtide.render.vulkan;

import com.badlogic.gdx.math.Matrix4;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.regex.*;

/** GL-free atlas HUD geometry. Logical coordinates use bottom-left origin like GameHud. */
public final class VulkanHud implements AutoCloseable {
    private record Glyph(int x,int y,int w,int h,int dx,int dy,int advance) { }
    private final VulkanRenderer renderer;
    private final Map<Integer,Glyph> glyphs=new HashMap<>();
    private final Map<Long,Integer> kernings=new HashMap<>();
    private final List<VulkanResources.Mesh> meshes=new ArrayList<>();
    private VulkanResources.Image font,panel;
    private long fontSet,panelSet;
    private int atlasWidth,atlasHeight,lineHeight;
    public int glyphCount;
    private boolean closed;
    public VulkanHud(VulkanRenderer renderer,String fontPath,String panelPath) {
        this.renderer=renderer;
        try {
            String source=VulkanModel.resource(fontPath).readString("UTF-8"),page=null;int pages=0;
            for(String line:source.split("\\R")) {
                Map<String,String> fields=fields(line);
                if(line.startsWith("common ")) {atlasWidth=number(fields,"scaleW");atlasHeight=number(fields,"scaleH");lineHeight=number(fields,"lineHeight");pages=number(fields,"pages");}
                if(line.startsWith("page ")){if(number(fields,"id")!=0)throw new IllegalArgumentException("Only one BMFont page is supported");page=fields.get("file");}
                if(line.startsWith("char ")){if(number(fields,"page")!=0)throw new IllegalArgumentException("Multiple BMFont pages");glyphs.put(number(fields,"id"),new Glyph(number(fields,"x"),number(fields,"y"),number(fields,"width"),number(fields,"height"),number(fields,"xoffset"),number(fields,"yoffset"),number(fields,"xadvance")));}
                if(line.startsWith("kerning "))kernings.put(pair(number(fields,"first"),number(fields,"second")),number(fields,"amount"));
            }
            if(pages!=1||page==null||glyphs.isEmpty())throw new IllegalArgumentException("Invalid single-page BMFont: "+fontPath);
            String imagePath=VulkanModel.resource(fontPath).parent().child(page).path();BufferedImage pixels=VulkanModel.image(imagePath);
            if(pixels.getWidth()!=atlasWidth||pixels.getHeight()!=atlasHeight)throw new IllegalArgumentException("BMFont atlas dimensions disagree");
            font=VulkanResources.texture(renderer.context,pixels);fontSet=renderer.texture(font);
            panel=VulkanResources.texture(renderer.context,VulkanModel.image(panelPath));panelSet=renderer.texture(panel);glyphCount=glyphs.size();
        }catch(RuntimeException|Error e){close();throw e;}
    }
    private static final Pattern FIELD=Pattern.compile("(\\w+)=([\"]([^\"]*)[\"]|[^\\s]+)");
    private static Map<String,String> fields(String line){Map<String,String> result=new HashMap<>();Matcher m=FIELD.matcher(line);while(m.find())result.put(m.group(1),m.group(3)==null?m.group(2):m.group(3));return result;}
    private static int number(Map<String,String> values,String key){return Integer.parseInt(values.get(key));}
    private static long pair(int a,int b){return ((long)a<<32)|(b&0xffffffffL);}
    private static void quad(List<Float> out,float x,float y,float w,float h,float u0,float v0,float u1,float v1) {
        // Uploaded PNG rows are top-down. UV v=0 is the source's first/top row.
        for(float[] p:new float[][]{{x,y,u0,v1},{x+w,y,u1,v1},{x+w,y+h,u1,v0},{x,y+h,u0,v0}})
            for(float f:new float[]{p[0],p[1],0,0,0,1,p[2],p[3]})out.add(f);
    }
    private VulkanResources.Mesh mesh(List<Float> values) {
        if(values.isEmpty())throw new IllegalArgumentException("Empty HUD geometry");
        float[] vertices=new float[values.size()];for(int i=0;i<vertices.length;i++)vertices[i]=values.get(i);
        int[] indices=new int[vertices.length/32*6];for(int q=0;q<indices.length/6;q++){int o=q*6,v=q*4;indices[o]=v;indices[o+1]=v+1;indices[o+2]=v+2;indices[o+3]=v;indices[o+4]=v+2;indices[o+5]=v+3;}
        var mesh=new VulkanResources.Mesh(renderer.context,vertices,indices);meshes.add(mesh);return mesh;
    }
    /** Text top is the top of a BMFont line, not its baseline. Size is a scale of the original 28px body font. */
    public VulkanResources.Mesh text(String text,float x,float top,float scale) {
        List<Float> out=new ArrayList<>();float cursor=x,y=top;int previous=-1;
        for(int code:text.codePoints().toArray()) {
            if(code=='\n'){cursor=x;y-=lineHeight*scale;previous=-1;continue;}
            Glyph g=glyphs.get(code);if(g==null)throw new IllegalArgumentException("BMFont has no glyph U+"+Integer.toHexString(code));
            if(previous>=0)cursor+=kernings.getOrDefault(pair(previous,code),0)*scale;
            if(code!=' ')quad(out,cursor+g.dx*scale,y-(g.dy+g.h)*scale,g.w*scale,g.h*scale,g.x/(float)atlasWidth,g.y/(float)atlasHeight,(g.x+g.w)/(float)atlasWidth,(g.y+g.h)/(float)atlasHeight);
            cursor+=g.advance*scale;previous=code;
        }
        return mesh(out);
    }
    /** Existing HUD panel's 48px nine-patch, with the production .3 destination scale. */
    public VulkanResources.Mesh panel(float x,float y,float width,float height) {
        if(width<28.8f||height<28.8f)throw new IllegalArgumentException("Nine-patch destination too small");
        List<Float> out=new ArrayList<>();float border=14.4f;
        float[] xs={x,x+border,x+width-border,x+width},ys={y,y+border,y+height-border,y+height};
        float[] us={0,48f/panel.width,1-48f/panel.width,1},vs={1,1-48f/panel.height,48f/panel.height,0};
        for(int row=0;row<3;row++)for(int col=0;col<3;col++)quad(out,xs[col],ys[row],xs[col+1]-xs[col],ys[row+1]-ys[row],us[col],vs[row+1],us[col+1],vs[row]);
        return mesh(out);
    }
    public VulkanRenderer.Draw drawText(VulkanResources.Mesh mesh,int logicalWidth,int logicalHeight){return draw(mesh,fontSet,logicalWidth,logicalHeight,.91f,.894f,.839f,1);}
    public VulkanRenderer.Draw drawPanel(VulkanResources.Mesh mesh,int logicalWidth,int logicalHeight){return draw(mesh,panelSet,logicalWidth,logicalHeight,1,1,1,1);}
    public VulkanRenderer.Draw draw(VulkanResources.Mesh mesh,long texture,int width,int height,float r,float g,float b,float a) {
        return new VulkanRenderer.Draw(mesh,texture,new Matrix4().setToOrtho2D(0,0,width,height),new Matrix4(),r,g,b,a,true);
    }
    @Override public void close(){if(closed)return;closed=true;renderer.awaitDisposal();if(fontSet!=0){renderer.releaseTexture(fontSet);fontSet=0;}if(panelSet!=0){renderer.releaseTexture(panelSet);panelSet=0;}
        for(var mesh:meshes)mesh.close();if(font!=null)font.close();if(panel!=null)panel.close();}
}
