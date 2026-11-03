package com.fifthtide;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.fifthtide.model.GameSettings;
import java.util.*;
import static com.fifthtide.model.GameSettings.Key.*;

/** Backend capabilities and display operations; no campaign state. */
public final class SettingsRuntime {
    private final boolean automated;
    private int windowWidth,windowHeight;
    private final com.fifthtide.platform.GamePlatform platform;
    public SettingsRuntime(boolean automated,com.fifthtide.platform.GamePlatform platform){this.platform=platform;this.automated=automated;windowWidth=Gdx.graphics.getWidth();windowHeight=Gdx.graphics.getHeight();}
    public boolean supports(GameSettings.Key key){return platform.supports(key);}
    public String limitation(){return platform.limitation();}
    public int maxAnisotropy(){return platform.maxAnisotropy();}
    public int maxSamples(){return platform.maxSamples();}
    public int actualSamples(){return platform.actualSamples();}
    public boolean supportsSamples(int count){return platform.supportsSamples(count);}
    public List<Graphics.Monitor> monitors(){return Arrays.asList(Gdx.graphics.getMonitors());}
    public String monitorLabel(int index){var monitors=monitors();index=Math.min(monitors.size()-1,index);return monitorLabel(index,monitors.size(),monitors.get(index).name);}
    static String monitorLabel(int index,int count,String name){return (index+1)+" of "+count+": "+name+(index==0?" (Primary)":"");}
    private Graphics.Monitor monitor(GameSettings s){var m=Gdx.graphics.getMonitors();return m[Math.min(m.length-1,s.display().monitor())];}
    public List<Graphics.DisplayMode> modes(GameSettings s){return Arrays.stream(Gdx.graphics.getDisplayModes(monitor(s))).filter(m->m.width>=960&&m.height>=540).sorted(Comparator.comparingInt((Graphics.DisplayMode m)->m.width).thenComparingInt(m->m.height).thenComparingInt(m->m.refreshRate)).toList();}
    public List<int[]> sizes(GameSettings s){
        var result=new ArrayList<int[]>();var maximum=Gdx.graphics.getDisplayMode(monitor(s));
        if(s.display().fullscreen()){for(var m:modes(s))if(result.stream().noneMatch(r->r[0]==m.width&&r[1]==m.height))result.add(new int[]{m.width,m.height});}
        else for(int[] r:new int[][]{{960,540},{1024,768},{1280,720},{1280,800},{1440,810},{1600,900},{1920,1080},{2560,1440}})if(r[0]<=maximum.width&&r[1]<=maximum.height)result.add(r);
        if(result.isEmpty())result.add(new int[]{960,540});return result;
    }
    public GameSettings normalize(GameSettings s){
        for(var action:GameSettings.Action.values())if(s.binding(action)>=0&&com.badlogic.gdx.Input.Keys.toString(s.binding(action))==null){s=s.resetBindings();break;}
        int a=1;for(int n:ANISOTROPY.choices())if(n<=maxAnisotropy()&&n<=s.get(ANISOTROPY))a=n;
        int samples=0;for(int n:MSAA.choices())if(supportsSamples(n)&&n<=s.get(MSAA))samples=n;
        if(!platform.preserveDesiredQuality())s=s.with(ANISOTROPY,a).with(MSAA,samples);
        var d=s.display();var maximum=Gdx.graphics.getDisplayMode(monitor(s));
        return s.withDisplay(new GameSettings.Display(d.fullscreen(),Math.max(960,Math.min(d.width(),maximum.width)),Math.max(540,Math.min(d.height(),maximum.height)),Math.min(monitors().size()-1,d.monitor()),d.hz()));
    }
    public void timing(GameSettings s){if(automated)return;Gdx.graphics.setVSync(s.on(VSYNC));Gdx.graphics.setForegroundFPS(s.get(FPS));}
    public void rememberedWindow(GameSettings s){windowWidth=s.display().windowWidth();windowHeight=s.display().windowHeight();}
    public GameSettings display(GameSettings next){
        var d=next.display();boolean ok;
        if(d.fullscreen()) {
            if(!Gdx.graphics.isFullscreen()){windowWidth=Gdx.graphics.getWidth();windowHeight=Gdx.graphics.getHeight();}
            var available=modes(next);if(available.isEmpty())throw new IllegalStateException("No supported fullscreen modes");
            Graphics.DisplayMode mode=available.stream().filter(m->m.width==d.width()&&m.height==d.height()&&(d.hz()==0||m.refreshRate==d.hz())).max(Comparator.comparingInt(m->m.refreshRate)).orElse(Gdx.graphics.getDisplayMode(monitor(next)));
            ok=Gdx.graphics.setFullscreenMode(mode)&&Gdx.graphics.isFullscreen();
            next=next.withDisplay(new GameSettings.Display(true,mode.width,mode.height,d.monitor(),mode.refreshRate));
        } else {
            ok=Gdx.graphics.setWindowedMode(d.width(),d.height());
            if(ok){windowWidth=d.width();windowHeight=d.height();var monitors=Gdx.graphics.getMonitors();var m=monitors[Math.min(monitors.length-1,d.monitor())];platform.positionWindow(m.virtualX+32,m.virtualY+32);}
        }
        if(!ok)throw new IllegalStateException("The display rejected that mode");return next;
    }
    public GameSettings shortcutDisplay(GameSettings s){
        if(Gdx.graphics.isFullscreen())return s.withDisplay(new GameSettings.Display(false,windowWidth,windowHeight,s.display().monitor(),0));
        var m=Gdx.graphics.getDisplayMode(monitor(s));return s.withDisplay(new GameSettings.Display(true,m.width,m.height,s.display().monitor(),m.refreshRate));
    }
}
