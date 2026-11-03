package com.fifthtide.render;

import com.badlogic.gdx.graphics.Pixmap;

/** Startup texture allocation policy. Lower tiers allocate genuinely smaller mip chains. */
public final class TextureSettings {
    private TextureSettings(){}
    /** CPU pixel allocation and bilinear reduction; caller owns the returned pixels. */
    public static Pixmap pixels(com.badlogic.gdx.files.FileHandle file,int tier){
        if(tier<0||tier>2)throw new IllegalArgumentException("Invalid texture quality");
        Pixmap original=new Pixmap(file);if(tier==2)return original;
        Pixmap reduced=null;
        try{int divisor=tier==0?4:2;reduced=new Pixmap(Math.max(1,original.getWidth()/divisor),Math.max(1,original.getHeight()/divisor),original.getFormat());reduced.setFilter(Pixmap.Filter.BiLinear);reduced.setBlending(Pixmap.Blending.None);reduced.drawPixmap(original,0,0,original.getWidth(),original.getHeight(),0,0,reduced.getWidth(),reduced.getHeight());return reduced;}
        catch(RuntimeException|Error e){if(reduced!=null)reduced.dispose();throw e;}finally{original.dispose();}
    }
}
