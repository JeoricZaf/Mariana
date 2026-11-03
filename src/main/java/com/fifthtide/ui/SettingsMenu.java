package com.fifthtide.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.fifthtide.SettingsRuntime;
import com.fifthtide.model.*;
import java.util.*;
import static com.fifthtide.model.GameSettings.Key.*;
import static com.fifthtide.ui.GameHud.*;

/** Uses the game's existing immediate-mode buttons, sheet, fonts and focus. */
public final class SettingsMenu {
    public interface Host {void apply();void cancel();void keep();void revert();}
    private final SettingsEdit edit;
    private final SettingsRuntime runtime;
    private final Host host;
    private int page,bindingPage;
    private GameSettings.Action capturing;
    private String message="Changes are pending until Apply. * Takes effect on next launch.";
    private boolean captureReady,consumed;
    public boolean consumeInput(){boolean value=consumed;consumed=false;return value;}
    public SettingsMenu(SettingsEdit edit,SettingsRuntime runtime,Host host){this.edit=edit;this.runtime=runtime;this.host=host;}
    public void message(String text){message=text;}
    public boolean capturing(){return capturing!=null;}
    public boolean key(int key){if(capturing==null)return false;consumed=true;if(key==Input.Keys.ESCAPE){capturing=null;message="Binding cancelled.";}else bind(key);return true;}
    public boolean mouse(int button){if(capturing==null||!captureReady)return false;consumed=true;bind(-1-button);return true;}
    private void bind(int code){try{edit.draft(edit.draft().bind(capturing,code));capturing=null;message="Binding changed. Apply to use it.";}catch(IllegalArgumentException e){message=e.getMessage();}}
    public static String binding(GameSettings s,GameSettings.Action a){int c=s.binding(a);return c<0?switch(c){case -1->"Left click";case -2->"Right click";case -3->"Middle click";default->"Mouse "+(-c);}:Objects.toString(Input.Keys.toString(c),"Key "+c);}
    public void draw(GameHud hud){
        hud.sheet(70,30,1140,660);hud.text("display","Settings",108,659,36,PAPER);hud.text("Tab / arrows navigate   Enter changes   Esc cancels",480,651,14,MUTED);
        if(edit.trial()){
            hud.wrap("Keep this display? Reverting in "+edit.seconds(System.nanoTime())+" seconds.",140,530,980,25,GOLD);
            hud.wrap("Enter or choose Keep. Escape, Cancel, or timeout restores the previous settings.",140,460,980,18,PAPER);
            if(hud.button("Keep display","",230,280,380,64,true,true))host.keep();
            if(hud.button("Revert","",650,280,380,64,true,false))host.revert();return;
        }
        String[] tabs={"Display","Graphics","Audio","Comfort","Bindings"};
        for(int i=0;i<tabs.length;i++)if(hud.button(tabs[i],"",106+i*214,566,202,44,true,page==i)){page=i;capturing=null;hud.resetFocus();}
        GameSettings s=edit.draft();
        if(page==0){
            row(hud,FULLSCREEN,0);displayRow(hud,"Monitor",runtime.monitorLabel(s.display().monitor()),1,()->{var d=s.display();edit.draft(s.withDisplay(new GameSettings.Display(d.fullscreen(),d.width(),d.height(),(d.monitor()+1)%runtime.monitors().size(),0)));},runtime.monitors().size()>1);
            displayRow(hud,"Resolution",s.display().width()+" x "+s.display().height()+" logical",2,()->{var sizes=runtime.sizes(s);int index=-1;for(int i=0;i<sizes.size();i++)if(sizes.get(i)[0]==s.display().width()&&sizes.get(i)[1]==s.display().height())index=i;int[] size=sizes.get((index+1)%sizes.size());var d=s.display();edit.draft(s.withDisplay(new GameSettings.Display(d.fullscreen(),size[0],size[1],d.monitor(),0)));},true);
            var rates=runtime.modes(s).stream().filter(m->m.width==s.display().width()&&m.height==s.display().height()).map(m->m.refreshRate).distinct().toList();
            displayRow(hud,"Refresh rate",s.display().fullscreen()?(s.display().hz()==0?"Automatic":s.display().hz()+" Hz"):Gdx.graphics.getDisplayMode().refreshRate+" Hz (desktop)",3,()->{var d=s.display();int i=rates.indexOf(d.hz());edit.draft(s.withDisplay(new GameSettings.Display(true,d.width(),d.height(),d.monitor(),rates.get((i+1)%rates.size()))));},s.display().fullscreen()&&rates.size()>1);
            row(hud,VSYNC,4);row(hud,FPS,5);
            hud.text("Window "+Gdx.graphics.getWidth()+" x "+Gdx.graphics.getHeight()+" | backbuffer "+Gdx.graphics.getBackBufferWidth()+" x "+Gdx.graphics.getBackBufferHeight()+" pixels",126,207,14,MUTED);
        } else if(page==1){
            displayRow(hud,"Graphics preset",s.preset(),0,()->edit.draft(s.preset(s.preset().equals("Low")?1:s.preset().equals("Medium")?2:0)),runtime.supports(MSAA));
            GameSettings.Key[] keys={MSAA,SCALE,ANISOTROPY,TEXTURES,WATER,REFLECTIONS,CAUSTICS,FLUID,WEATHER,EFFECTS};
            for(int i=0;i<keys.length;i++)compactRow(hud,keys[i],i);
            hud.text("MSAA running: "+runtime.actualSamples()+"x | anisotropy limit: "+runtime.maxAnisotropy()+"x",126,207,14,MUTED);
            if(!runtime.limitation().isEmpty())hud.text("Desired values retained; native world quality controls are not implemented yet.",126,184,12,GOLD);
        } else if(page==2){GameSettings.Key[] keys={MASTER,MUTE,SOUND,AMBIENCE};for(int i=0;i<keys.length;i++)row(hud,keys[i],i);hud.wrap("Sea, rain and wind use Ambience. Creaks and interaction sounds use Effects. Command-line mute overrides sound for this run.",126,277,980,16,MUTED);
        } else if(page==3){GameSettings.Key[] keys={SENSITIVITY,INVERT,STEADY,FOV,FLASHING,UI_SCALE,TOGGLE_WORK,TOGGLE_BRACE};for(int i=0;i<keys.length;i++){var key=keys[i];displayRow(hud,key.label,key.display(s.get(key)),i,()->cycle(key),true,40);}}
        else {
            var actions=GameSettings.Action.values();for(int i=0;i<8;i++){int index=bindingPage*8+i;if(index>=actions.length)break;var a=actions[index];if(hud.button(a.label+" : "+(capturing==a?"Press a key or mouse button…":binding(s,a)),"",126,508-i*40,1028,36,true,capturing==a)){capturing=a;captureReady=false;message="Escape cancels. Conflicts are rejected; menu navigation keys stay reserved.";}}
            if(hud.button("Next bindings page ("+(bindingPage+1)+"/3)","",126,194,490,38,true,false))bindingPage=(bindingPage+1)%3;
            if(hud.button("Reset bindings","",636,194,518,38,true,false)){edit.draft(s.resetBindings());capturing=null;}
        }
        hud.wrap(message,126,169,1028,14,GOLD);
        if(hud.button("Apply","",126,66,322,58,capturing==null,true))host.apply();
        if(hud.button("Cancel / Back","Esc",468,66,322,58,true,false)){capturing=null;host.cancel();}
        if(hud.button("Reset defaults","Pending until Apply",810,66,344,58,true,false)){edit.reset();capturing=null;message="All defaults staged. Apply to keep, Cancel to discard.";}
        if(capturing!=null)captureReady=true;
    }
    private void row(GameHud h,GameSettings.Key k,int row){displayRow(h,k.label,k.display(edit.draft().get(k)),row,()->cycle(k),true);}
    private void compactRow(GameHud h,GameSettings.Key k,int index){float x=index%2==0?126:650,y=464-index/2*49;String value=k.display(edit.draft().get(k));boolean allowed=runtime.supports(k)&&(k!=ANISOTROPY||runtime.maxAnisotropy()>1);if(h.button(k.label+": "+value,"",x,y,504,43,allowed,false))cycle(k);}
    private void cycle(GameSettings.Key k){var s=edit.draft();int[] choices=k.choices();int at=0;while(at<choices.length-1&&choices[at]!=s.get(k))at++;do{at=Math.floorMod(at+(Gdx.input.isKeyJustPressed(Input.Keys.LEFT)?-1:1),choices.length);}while((k==ANISOTROPY&&choices[at]>runtime.maxAnisotropy())||(k==MSAA&&!runtime.supportsSamples(choices[at])));edit.draft(s.with(k,choices[at]));}
    private void displayRow(GameHud h,String label,String value,int row,Runnable click,boolean enabled){displayRow(h,label,value,row,click,enabled,49);}
    private void displayRow(GameHud h,String label,String value,int row,Runnable click,boolean enabled,int step){if(h.button(label+": "+value,"",126,508-row*step,1028,43-(step==40?7:0),enabled,false))click.run();}
}
