package com.fifthtide;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.fifthtide.model.GameSettings;
import java.lang.reflect.Proxy;
import java.util.*;
import static com.fifthtide.model.GameSettings.Key.*;

/** Records actual Sound calls, including voices/loops already playing when settings change. */
public final class AudioDirectorChecks {
    private static final class Voice {
        final Map<Long,Float> volumes=new HashMap<>();long next;boolean disposed;
        Sound sound(){return (Sound)Proxy.newProxyInstance(Sound.class.getClassLoader(),new Class[]{Sound.class},(p,m,a)->{
            return switch(m.getName()){
                case "loop","play"->{long id=++next;volumes.put(id,a.length==0?1:(float)a[0]);yield id;}
                case "setVolume"->{volumes.put((long)a[0],(float)a[1]);yield null;}
                case "dispose"->{disposed=true;yield null;}
                default->null;
            };
        });}
    }
    private static void close(float actual,float expected){if(Math.abs(actual-expected)>.00001)throw new AssertionError("Audio gain "+actual+" expected "+expected);}
    public static void verify() throws Exception {
        var audio=Gdx.audio;var files=Gdx.files;var graphics=Gdx.graphics;
        var voices=new LinkedHashMap<String,Voice>();
        try{
            Gdx.files=(com.badlogic.gdx.Files)Proxy.newProxyInstance(com.badlogic.gdx.Files.class.getClassLoader(),new Class[]{com.badlogic.gdx.Files.class},(p,m,a)->new FileHandle((String)a[0]));
            Gdx.graphics=(com.badlogic.gdx.Graphics)Proxy.newProxyInstance(com.badlogic.gdx.Graphics.class.getClassLoader(),new Class[]{com.badlogic.gdx.Graphics.class},(p,m,a)->m.getName().equals("getDeltaTime")?.016f:null);
            Gdx.audio=(com.badlogic.gdx.Audio)Proxy.newProxyInstance(com.badlogic.gdx.Audio.class.getClassLoader(),new Class[]{com.badlogic.gdx.Audio.class},(p,m,a)->{var voice=new Voice();voices.put(((FileHandle)a[0]).nameWithoutExtension(),voice);return voice.sound();});
            var director=new AudioDirector(false);
            var settings=new GameSettings().with(MASTER,50).with(SOUND,20).with(AMBIENCE,40);
            director.configure(settings);director.update(1,true,.8f);director.play("bite");
            close(voices.get("sea").volumes.get(1L),.38f*.2f);close(voices.get("wind").volumes.get(1L),.18f*.2f);close(voices.get("bite").volumes.get(1L),.45f*.1f);
            director.configure(settings.with(MASTER,10));close(voices.get("bite").volumes.get(1L),.45f*.02f);
            director.configure(settings.with(MUTE,1));director.update(1,true,1);
            for(var voice:voices.values())for(float volume:voice.volumes.values())close(volume,0);
            director.dispose();if(voices.values().stream().anyMatch(v->!v.disposed))throw new AssertionError("Audio resources leaked");
            var forced=new AudioDirector(true);forced.configure(settings);if(!forced.muted())throw new AssertionError("CLI mute was overridden");forced.dispose();
            // A failed device leaves a usable silent service and disposes partial allocations.
            voices.clear();Gdx.audio=(com.badlogic.gdx.Audio)Proxy.newProxyInstance(com.badlogic.gdx.Audio.class.getClassLoader(),new Class[]{com.badlogic.gdx.Audio.class},(p,m,a)->{if(voices.size()==2)throw new IllegalStateException("test device unavailable");var voice=new Voice();voices.put(((FileHandle)a[0]).nameWithoutExtension(),voice);return voice.sound();});
            var silent=new AudioDirector(false);silent.configure(settings);silent.update(1,true);silent.play("bite");silent.dispose();if(voices.values().stream().anyMatch(v->!v.disposed))throw new AssertionError("Partial audio allocation leaked");
        }finally{Gdx.audio=audio;Gdx.files=files;Gdx.graphics=graphics;}
    }
}
