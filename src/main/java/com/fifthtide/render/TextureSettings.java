package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;

/** Startup texture allocation policy. Lower tiers allocate genuinely smaller mip chains. */
public final class TextureSettings {
    private static int quality=2;
    private TextureSettings(){}
    public static void quality(int value){quality=Math.max(0,Math.min(2,value));}
    static int atlasLevel(){return quality+1;}
    static Texture load(String filename){
        if(quality==2)return new Texture(Gdx.files.internal(filename),true);
        Pixmap original=new Pixmap(Gdx.files.internal(filename));Pixmap reduced=null;
        try{int divisor=quality==0?4:2;reduced=new Pixmap(Math.max(1,original.getWidth()/divisor),Math.max(1,original.getHeight()/divisor),original.getFormat());reduced.setFilter(Pixmap.Filter.BiLinear);reduced.setBlending(Pixmap.Blending.None);reduced.drawPixmap(original,0,0,original.getWidth(),original.getHeight(),0,0,reduced.getWidth(),reduced.getHeight());return new Texture(reduced,true);}finally{original.dispose();if(reduced!=null)reduced.dispose();}
    }
}
