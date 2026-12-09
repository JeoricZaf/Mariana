package com.mariana.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.mariana.model.Fish;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Original bitmap artwork, kept separate from layout and live game data. */
final class CoastalArt implements Disposable {
    static final String LOGO_PATH = "assets/coastal/mariana-logo.png";
    private final List<Texture> textures=new ArrayList<>();
    private final Map<String,TextureRegion> icons=new HashMap<>();
    private final EnumMap<Fish.Species,TextureRegion> fish=new EnumMap<>(Fish.Species.class);
    final TextureRegion book, paper, logo;
    final TextureRegion fishingBand, fishingMouse;
    final TextureRegion inkWashStrip, boatWash, promptWash, toolTile, toolTileActive, thoughtStrip;
    CoastalArt() {
        book=load("journal-book");paper=load("ledger-paper");logo=loadRegion(LOGO_PATH);
        fishingBand=load("fishing-band");fishingMouse=load("fishing-mouse");
        inkWashStrip=loadFull("ink-wash-strip");
        boatWash=loadFull("boat-wash");
        promptWash=loadFull("prompt-wash");
        toolTile=loadFull("tool-tile");
        toolTileActive=loadFull("tool-tile-active");
        thoughtStrip=loadFull("thought-strip");
        fish.put(Fish.Species.SARDINE,load("fish-sardine"));
        fish.put(Fish.Species.ROUND_SCAD,load("fish-round-scad"));
        fish.put(Fish.Species.MACKEREL,load("fish-mackerel"));
        fish.put(Fish.Species.FLYING_FISH,load("fish-flying-fish"));
        fish.put(Fish.Species.TREVALLY,load("fish-trevally"));fish.put(Fish.Species.TUNA,load("fish-tuna"));

        loadIcons("assets/coastal/coastal-icons.png", "rod","bucket","hammer","spear","hull","sun","cloud","weather","book");
        loadIcons("models/ui/emergency-alerts/alert-icons.png",
            "alert-leak","alert-shark","alert-wave","alert-water","alert-heat","alert-hull");
    }
    private void loadIcons(String path,String... names) {
        Pixmap pixels=new Pixmap(Gdx.files.internal(path));
        Texture atlas=texture(pixels);
        int rows=(names.length+2)/3;
        for(int i=0;i<names.length;i++) {
            int col=i%3,row=i/3,x=col*pixels.getWidth()/3,y=row*pixels.getHeight()/rows;
            int x2=(col+1)*pixels.getWidth()/3,y2=(row+1)*pixels.getHeight()/rows;
            icons.put(names[i],trim(atlas,pixels,x,y,x2-x,y2-y));
        }
        pixels.dispose();
    }
    private Texture texture(Pixmap pixels) {
        Texture texture=new Texture(pixels,true);
        texture.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);
        textures.add(texture);return texture;
    }
    private TextureRegion load(String name) {
        return loadRegion("assets/coastal/"+name+".png");
    }
    private TextureRegion loadFull(String name) {
        Pixmap pixels=new Pixmap(Gdx.files.internal("assets/coastal/"+name+".png"));
        TextureRegion result=new TextureRegion(texture(pixels));
        pixels.dispose();return result;
    }
    private TextureRegion loadRegion(String path) {
        Pixmap pixels=new Pixmap(Gdx.files.internal(path));
        TextureRegion result=trim(texture(pixels),pixels,0,0,pixels.getWidth(),pixels.getHeight());
        pixels.dispose();return result;
    }
    static TextureRegion trim(Texture texture,Pixmap pixels,int x,int y,int width,int height) {
        int left=x+width,top=y+height,right=x,bottom=y;
        for(int py=y;py<y+height;py++)for(int px=x;px<x+width;px++)if((pixels.getPixel(px,py)&255)>16) {
            left=Math.min(left,px);top=Math.min(top,py);right=Math.max(right,px);bottom=Math.max(bottom,py);
        }
        return right>=left&&bottom>=top?new TextureRegion(texture,left,top,right-left+1,bottom-top+1):new TextureRegion(texture,x,y,width,height);
    }
    TextureRegion icon(String name){return icons.getOrDefault(name,icons.get("rod"));}

    TextureRegion fish(Fish.Species species){
        if(species==Fish.Species.UNIDENTIFIED)return fish.get(Fish.Species.TREVALLY);
        return fish.getOrDefault(species,fish.get(Fish.Species.SARDINE));
    }
    @Override public void dispose(){for(Texture texture:textures)texture.dispose();}
}
