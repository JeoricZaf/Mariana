package com.mariana;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.mariana.model.GameSettings;
import com.mariana.render.SceneState;
import java.lang.reflect.Proxy;
import java.util.*;
import static com.mariana.model.GameSettings.Key.*;

/** Records actual Sound calls, including voices/loops already playing when settings change. */
public final class AudioDirectorChecks {
    private static final class Voice {
        final Map<Long,Float> volumes=new HashMap<>(), pitches=new HashMap<>();long next;boolean disposed;
        Sound sound(){return (Sound)Proxy.newProxyInstance(Sound.class.getClassLoader(),new Class[]{Sound.class},(p,m,a)->{
            return switch(m.getName()){
                case "loop","play"->{long id=++next;volumes.put(id,a.length==0?1:(float)a[0]);if(a.length>1)pitches.put(id,(float)a[1]);yield id;}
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
            director.play("tally-tick",1.2f);
            close(voices.get("tally-tick").pitches.get(1L),1.2f);
            close(voices.get("tally-tick").volumes.get(1L),.45f*.1f);
            director.play("tally-tick",9);close(voices.get("tally-tick").pitches.get(2L),1.4f);
            director.configure(settings.with(SOUND,0));director.play("tally-complete");
            close(voices.get("tally-complete").volumes.get(1L),0);
            director.configure(settings.with(MASTER,10));close(voices.get("bite").volumes.get(1L),.45f*.02f);
            director.configure(settings.with(MUTE,1));director.update(1,true,1);
            for(var voice:voices.values())for(float volume:voice.volumes.values())close(volume,0);
            long ticks=voices.get("tally-tick").next;director.play("tally-tick",1.2f);
            if(voices.get("tally-tick").next!=ticks)throw new AssertionError("Mute emitted a tally sound");
            verifyFightSplashes(director,voices,settings);
            director.dispose();if(voices.values().stream().anyMatch(v->!v.disposed))throw new AssertionError("Audio resources leaked");
            var forced=new AudioDirector(true);forced.configure(settings);if(!forced.muted())throw new AssertionError("CLI mute was overridden");forced.dispose();
            // A failed device leaves a usable silent service and disposes partial allocations.
            voices.clear();Gdx.audio=(com.badlogic.gdx.Audio)Proxy.newProxyInstance(com.badlogic.gdx.Audio.class.getClassLoader(),new Class[]{com.badlogic.gdx.Audio.class},(p,m,a)->{if(voices.size()==2)throw new IllegalStateException("test device unavailable");var voice=new Voice();voices.put(((FileHandle)a[0]).nameWithoutExtension(),voice);return voice.sound();});
            var silent=new AudioDirector(false);silent.configure(settings);silent.update(1,true);silent.play("bite");silent.play("tally-tick",1.1f);silent.dispose();if(voices.values().stream().anyMatch(v->!v.disposed))throw new AssertionError("Partial audio allocation leaked");
        }finally{Gdx.audio=audio;Gdx.files=files;Gdx.graphics=graphics;}
    }

    private static void verifyFightSplashes(AudioDirector director,Map<String,Voice> voices,GameSettings settings) {
        director.configure(settings);
        Voice splash=voices.get("fish-thrash");
        SceneState scene=new SceneState();
        scene.fishing=true;
        scene.fishOnLine=true;
        director.updateFishFight(scene.fightSplashPulse(),true);
        if(splash.next!=0)throw new AssertionError("The hook-set has its own cue");
        scene.fightSeconds=.34f;
        director.updateFishFight(scene.fightSplashPulse(),true);
        director.updateFishFight(scene.fightSplashPulse(),true);
        if(splash.next!=1)throw new AssertionError("A thrash should sound once per pulse");
        close(splash.volumes.get(1L),.45f*.1f);

        scene.fightSeconds=.68f;
        director.updateFishFight(scene.fightSplashPulse(),true);
        if(splash.next!=1)throw new AssertionError("Fight splashes should be spaced apart");
        scene.fightSeconds=1.30f;
        director.updateFishFight(scene.fightSplashPulse(),true);
        if(splash.next!=2)throw new AssertionError("A fish still on the line should splash again");

        scene.fightSeconds=2.27f;
        director.updateFishFight(scene.fightSplashPulse(),false);
        director.updateFishFight(scene.fightSplashPulse(),true);
        scene.fishOnLine=false;
        director.updateFishFight(scene.fightSplashPulse(),true);
        if(splash.next!=2)throw new AssertionError("Paused pulses and finished fights should stay quiet");

        director.configure(settings.with(MUTE,1));
        scene.fishOnLine=true;
        scene.fightSeconds=.34f;
        director.updateFishFight(scene.fightSplashPulse(),true);
        if(splash.next!=2)throw new AssertionError("Mute emitted a fight splash");
    }
}
