package com.fifthtide.render;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.Texture;
import static org.lwjgl.opengl.GL11.*;

/** Checks actual allocations and ownership, rather than mip bias masquerading as texture quality. */
public final class TextureQualityGpuChecks extends ApplicationAdapter {
    @Override public void create(){
        String name=new com.badlogic.gdx.utils.JsonReader().parse(Gdx.files.internal(BoatAsset.PATH)).get("materials").get(0).get("textures").get(0).getString("filename");
        if(!name.startsWith("models/"))name="models/boat/"+name;
        int width=0,height=0;
        for(int tier=2;tier>=0;tier--){TextureSettings.quality(tier);Texture texture=TextureSettings.load(name);texture.bind();int w=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH),h=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT);if(tier==2){width=w;height=h;}int divisor=1<<(2-tier);if(w!=width/divisor||h!=height/divisor)throw new AssertionError("Texture allocation did not shrink");int handle=texture.getTextureObjectHandle();texture.dispose();if(glIsTexture(handle))throw new AssertionError("Texture not released");System.out.println("PASS texture quality "+tier+" allocates "+w+" x "+h+" texels");}
        TextureSettings.quality(2);if(glGetError()!=GL_NO_ERROR)throw new AssertionError("Texture GL error");Gdx.app.exit();
    }
    public static void main(String[] args){var c=new Lwjgl3ApplicationConfiguration();c.setInitialVisible(false);c.disableAudio(true);c.setWindowedMode(960,540);new Lwjgl3Application(new TextureQualityGpuChecks(),c);}
}
