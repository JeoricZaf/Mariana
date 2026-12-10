package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import static org.lwjgl.opengl.GL43.*;

/** One sun shadow map shared by every tier. Tier 0 owns no GPU resources and samples nothing. */
final class SunShadow implements Disposable {
    /** Receivers sample unit 0: ModelBatch's texture binder starts at unit 1. Water uses a free high unit. */
    static final int ASSET_UNIT=0, WATER_UNIT=12;
    // Match the per-part palette in RealisticAssets.
    private static final int MAX_BONES=36;
    private static final String VERTEX="""
        attribute vec3 a_position;
        attribute vec2 a_texCoord0;
        uniform mat4 u_lightTrans;
        varying vec2 v_uv;
        #ifdef SKINNED
        attribute vec2 a_boneWeight0;
        attribute vec2 a_boneWeight1;
        attribute vec2 a_boneWeight2;
        attribute vec2 a_boneWeight3;
        uniform mat4 u_bones[MAX_BONES];
        uniform vec4 u_weightMask;
        vec4 weightedPosition(vec4 position, vec2 influence, float weight) {
            if(weight<=0.0)return vec4(0.0);
            return (u_bones[int(influence.x)]*position)*weight;
        }
        #endif
        void main(){
            vec4 position=vec4(a_position,1.0);
            #ifdef SKINNED
            vec4 weights=u_weightMask*vec4(a_boneWeight0.y,a_boneWeight1.y,a_boneWeight2.y,a_boneWeight3.y);
            if(dot(weights,vec4(1.0))>0.0)
                position=weightedPosition(position,a_boneWeight0,weights.x)
                        +weightedPosition(position,a_boneWeight1,weights.y)
                        +weightedPosition(position,a_boneWeight2,weights.z)
                        +weightedPosition(position,a_boneWeight3,weights.w);
            #endif
            v_uv=a_texCoord0;
            gl_Position=u_lightTrans*position;
        }
        """;
    private static final String FRAGMENT="""
        uniform sampler2D u_diffuse;
        uniform float u_alphaTest;
        varying vec2 v_uv;
        void main(){if(u_alphaTest>0.0&&texture2D(u_diffuse,v_uv).a<u_alphaTest)discard;gl_FragColor=vec4(1.0);}
        """;
    private int tier,size,fbo,depth;
    private ShaderProgram rigidProgram,skinnedProgram;
    private final float[] boneMatrices=new float[MAX_BONES*16];
    private boolean ready,failed;
    private final Matrix4 view=new Matrix4(), projection=new Matrix4(), lightView=new Matrix4();
    /** World to shadow texture coordinates, [0,1] in all three axes. */
    final Matrix4 matrix=new Matrix4();
    private final Matrix4 temp=new Matrix4();
    private final Vector3 tmp=new Vector3(), up=new Vector3();
    private float texelWorld,assetNormalBias;
    private final Vector3 cachedDirection=new Vector3();
    private float cachedRadius;
    private boolean cached;
    long rendersForTests;

    void configure(int tier) {
        if(tier==this.tier)return;
        this.tier=tier;cached=false;ready=false;
        int next=tier==0?0:tier==1?1024:2048;
        if(next!=size)release();
        size=next;
    }
    int tier() { return failed?0:tier; }
    boolean active() { return tier()>0; }
    /** Low casts only big static meshes; Medium and High cast everything opaque. */
    boolean allCasters() { return tier>=2; }
    boolean waterReceives() { return tier()==3&&ready; }
    /** Half-width of the sea box around the boat; High covers a wider area at the same resolution. */
    float seaRadius() { return tier==3?20:12; }
    void invalidate() { cached=false; }
    /** Ashore the sun, village and box are static: a map with the same inputs is reused. */
    boolean reusable(Vector3 lightDirection,float radius) {
        return cached&&ready&&radius==cachedRadius&&cachedDirection.dot(lightDirection)>.99999f;
    }

    /**
     * Prepares the light projection and target. lightDirection points from the scene toward the sun.
     * Returns false when no map should be drawn; receivers then read fully lit.
     */
    boolean begin(Vector3 lightDirection,Vector3 center,float radius,boolean cache) {
        ready=false;
        if(!active())return false;
        try { allocate(); } catch(RuntimeException e) { Gdx.app.error("Mariana","Sun shadows disabled: "+e.getMessage());failed=true;release();return false; }
        up.set(Math.abs(lightDirection.y)>.99f?Vector3.Z:Vector3.Y);
        view.setToLookAt(tmp.set(lightDirection).scl(-1),up);
        // Snap the box to whole texels so the map does not shimmer as the boat moves.
        texelWorld=2*radius/size;
        // At sea, an upward receiver offset moves the contact shadow farther along
        // the deck as the sun drops. Scale it down at grazing angles.
        assetNormalBias=texelWorld*(cache?1.5f:.75f*Math.max(.15f,lightDirection.y));
        tmp.set(center).mul(view);
        float x=Math.round(tmp.x/texelWorld)*texelWorld, y=Math.round(tmp.y/texelWorld)*texelWorld;
        // Casters up to 60 m sunward of the box centre (palms, roofs) still land in the map.
        float near=-tmp.z-60, far=-tmp.z+radius*2+10;
        projection.setToOrtho(x-radius,x+radius,y-radius,y+radius,near,far);
        lightView.set(projection).mul(view);
        matrix.idt().translate(.5f,.5f,.5f).scale(.5f,.5f,.5f).mul(lightView);
        cachedDirection.set(lightDirection);cachedRadius=radius;cached=cache;
        return true;
    }

    /**
     * Draws depth for the given renderables, then restores every bit of GL state the caller's
     * RenderContext may have cached: framebuffers, viewport, depth, cull, blend, masks, program, unit 0.
     */
    void draw(Iterable<Renderable> casters) {
        int drawFbo=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), readFbo=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        int[] viewport=new int[4];glGetIntegerv(GL_VIEWPORT,viewport);
        boolean depthTest=glIsEnabled(GL_DEPTH_TEST), cull=glIsEnabled(GL_CULL_FACE), blend=glIsEnabled(GL_BLEND),
            offset=glIsEnabled(GL_POLYGON_OFFSET_FILL), scissor=glIsEnabled(GL_SCISSOR_TEST), stencil=glIsEnabled(GL_STENCIL_TEST);
        int depthFunc=glGetInteger(GL_DEPTH_FUNC), active=glGetInteger(GL_ACTIVE_TEXTURE), oldProgram=glGetInteger(GL_CURRENT_PROGRAM);
        boolean depthMask=glGetBoolean(GL_DEPTH_WRITEMASK);
        boolean[] colorMask=new boolean[4];
        try(var stack=org.lwjgl.system.MemoryStack.stackPush()){var b=stack.malloc(4);glGetBooleanv(GL_COLOR_WRITEMASK,b);for(int i=0;i<4;i++)colorMask[i]=b.get(i)!=0;}
        float factor=glGetFloat(GL_POLYGON_OFFSET_FACTOR), units=glGetFloat(GL_POLYGON_OFFSET_UNITS);
        glActiveTexture(GL_TEXTURE0);int unit0=glGetInteger(GL_TEXTURE_BINDING_2D);
        try {
            glBindFramebuffer(GL_FRAMEBUFFER,fbo);glViewport(0,0,size,size);
            glDisable(GL_SCISSOR_TEST);glDisable(GL_STENCIL_TEST);glDisable(GL_BLEND);glDisable(GL_CULL_FACE);
            glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LESS);glDepthMask(true);glColorMask(false,false,false,false);
            glClear(GL_DEPTH_BUFFER_BIT);
            glBindTexture(GL_TEXTURE_2D,0); // never leave the map itself readable while writing it
            // Slope-scaled bias against acne on the grazing faces of a low sun.
            glEnable(GL_POLYGON_OFFSET_FILL);
            ShaderProgram program=null;
            for(Renderable r:casters) {
                var blending=(BlendingAttribute)r.material.get(BlendingAttribute.Type);
                if(blending!=null&&blending.blended)continue;
                boolean skinned=r.bones!=null&&r.bones.length>0;
                ShaderProgram casterProgram=skinned?skinnedProgram:rigidProgram;
                if(program!=casterProgram) {
                    program=casterProgram;
                    program.bind();
                    program.setUniformi("u_diffuse",0);
                    // Keep the bias smaller on animated silhouettes so sandals stay grounded.
                    glPolygonOffset(skinned?.75f:2f,4f);
                }
                if(skinned)uploadSkin(program,r);
                var alpha=(FloatAttribute)r.material.get(FloatAttribute.AlphaTest);
                var diffuse=(TextureAttribute)r.material.get(TextureAttribute.Diffuse);
                float cut=alpha!=null&&diffuse!=null?alpha.value:0;
                if(cut>0)glBindTexture(GL_TEXTURE_2D,diffuse.textureDescription.texture.getTextureObjectHandle());
                program.setUniformf("u_alphaTest",cut);
                program.setUniformMatrix("u_lightTrans",temp.set(lightView).mul(r.worldTransform));
                r.meshPart.mesh.render(program,r.meshPart.primitiveType,r.meshPart.offset,r.meshPart.size);
            }
            ready=true;rendersForTests++;
        } finally {
            glBindTexture(GL_TEXTURE_2D,unit0);glActiveTexture(active);glUseProgram(oldProgram);
            glPolygonOffset(factor,units);set(GL_POLYGON_OFFSET_FILL,offset);
            glColorMask(colorMask[0],colorMask[1],colorMask[2],colorMask[3]);glDepthMask(depthMask);glDepthFunc(depthFunc);
            set(GL_DEPTH_TEST,depthTest);set(GL_CULL_FACE,cull);set(GL_BLEND,blend);set(GL_SCISSOR_TEST,scissor);set(GL_STENCIL_TEST,stencil);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,drawFbo);glBindFramebuffer(GL_READ_FRAMEBUFFER,readFbo);
            glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
        }
    }
    private void uploadSkin(ShaderProgram program,Renderable renderable) {
        int count=Math.min(renderable.bones.length,MAX_BONES);
        for(int i=0;i<count;i++)System.arraycopy(renderable.bones[i].val,0,boneMatrices,i*16,16);
        program.setUniformMatrix4fv("u_bones[0]",boneMatrices,0,count*16);

        int weightMask=0;
        var attributes=renderable.meshPart.mesh.getVertexAttributes();
        for(int i=0;i<attributes.size();i++) {
            var attribute=attributes.get(i);
            if(attribute.usage==VertexAttributes.Usage.BoneWeight)weightMask|=1<<attribute.unit;
        }
        program.setUniformf("u_weightMask",weightMask&1,(weightMask>>1)&1,(weightMask>>2)&1,(weightMask>>3)&1);
    }

    private static void set(int cap,boolean on){if(on)glEnable(cap);else glDisable(cap);}

    /** Mode 0 = lit. The caller's program must be bound. Leaves the active unit at 0. */
    void bindAsset(ShaderProgram shader,boolean enabled) {
        if(!shader.hasUniform("u_shadowParams"))return;
        boolean on=enabled&&ready&&active();
        shader.setUniformf("u_shadowParams",on?tier:0,1f/Math.max(1,size),assetNormalBias,0);
        if(!on)return;
        shader.setUniformMatrix("u_shadowMatrix",matrix);
        glActiveTexture(GL_TEXTURE0+ASSET_UNIT);glBindTexture(GL_TEXTURE_2D,depth);shader.setUniformi("u_shadowMap",ASSET_UNIT);
    }
    void bindWater(ShaderProgram shader) {
        if(!shader.hasUniform("u_shadowParams"))return;
        boolean on=waterReceives();
        shader.setUniformf("u_shadowParams",on?tier:0,1f/Math.max(1,size),texelWorld*1.5f,0);
        // Keep the shadow sampler off unit 0 even when unused, so it never aliases a 2D sampler.
        shader.setUniformi("u_shadowMap",WATER_UNIT);
        if(!on)return;
        shader.setUniformMatrix("u_shadowMatrix",matrix);
        glActiveTexture(GL_TEXTURE0+WATER_UNIT);glBindTexture(GL_TEXTURE_2D,depth);
        glActiveTexture(GL_TEXTURE0);
    }
    float texelWorld() { return texelWorld; }

    private void allocate() {
        if(fbo!=0)return;
        if(rigidProgram==null) {
            rigidProgram=new ShaderProgram(VERTEX,FRAGMENT);
            if(!rigidProgram.isCompiled())throw new IllegalStateException(rigidProgram.getLog());
            skinnedProgram=new ShaderProgram("#define SKINNED\n#define MAX_BONES "+MAX_BONES+"\n"+VERTEX,FRAGMENT);
            if(!skinnedProgram.isCompiled())throw new IllegalStateException(skinnedProgram.getLog());
        }
        int active=glGetInteger(GL_ACTIVE_TEXTURE);glActiveTexture(GL_TEXTURE0);
        int bound=glGetInteger(GL_TEXTURE_BINDING_2D), drawFbo=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), readFbo=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        try {
            depth=glGenTextures();glBindTexture(GL_TEXTURE_2D,depth);
            glTexImage2D(GL_TEXTURE_2D,0,GL_DEPTH_COMPONENT24,size,size,0,GL_DEPTH_COMPONENT,GL_UNSIGNED_INT,0L);
            // Hardware compare with linear filtering gives each tap a 2x2 PCF for free.
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_BORDER);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_BORDER);
            glTexParameterfv(GL_TEXTURE_2D,GL_TEXTURE_BORDER_COLOR,new float[]{1,1,1,1});
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_COMPARE_MODE,GL_COMPARE_REF_TO_TEXTURE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_COMPARE_FUNC,GL_LEQUAL);
            fbo=glGenFramebuffers();glBindFramebuffer(GL_FRAMEBUFFER,fbo);
            glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,depth,0);
            glDrawBuffer(GL_NONE);glReadBuffer(GL_NONE);
            int status=glCheckFramebufferStatus(GL_FRAMEBUFFER);
            if(status!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("shadow framebuffer status "+status);
        } finally {
            glBindTexture(GL_TEXTURE_2D,bound);glActiveTexture(active);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,drawFbo);glBindFramebuffer(GL_READ_FRAMEBUFFER,readFbo);
        }
    }
    private void release() {
        if(fbo!=0)glDeleteFramebuffers(fbo);
        if(depth!=0)glDeleteTextures(depth);
        fbo=depth=0;ready=false;cached=false;
    }
    @Override public void dispose() {
        release();
        if(rigidProgram!=null)rigidProgram.dispose();
        if(skinnedProgram!=null)skinnedProgram.dispose();
        rigidProgram=skinnedProgram=null;
    }
}
