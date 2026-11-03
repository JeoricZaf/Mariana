package com.fifthtide.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.utils.Disposable;

/** Drawing only. GameHud remains the single immediate-mode layout and navigation policy. */
public interface HudCanvas extends Disposable {
    record Image(Object handle) { public Image { java.util.Objects.requireNonNull(handle); } }
    void resize(int width,int height);
    void begin(); void end();
    void color(float r,float g,float b,float a);
    default void color(Color c){color(c.r,c.g,c.b,c.a);}
    void image(Image image,float x,float y,float w,float h);
    void patch(boolean primary,float x,float y,float w,float h);
    void title(float x,float y,float w,float h);
    void rect(float x,float y,float w,float h);
    void disk(float x,float y,float w,float h);
    void gradient(float[] spriteVertices);
    void line(float x,float y,float length,float thickness,float degrees);
    BitmapFont font(String type);
    void text(BitmapFont font,GlyphLayout layout,float x,float y);
}
