package com.mariana;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.Map;

/** Audio service with a silent fallback. */
public final class AudioDirector implements Disposable {
    private static final int THRASH_PULSES_PER_SPLASH=3;
    private final Map<String,Sound> sounds=new HashMap<>();
    private boolean muted;
    private final boolean forcedMute;
    private com.mariana.model.GameSettings settings=new com.mariana.model.GameSettings();
    private final Map<String,java.util.ArrayDeque<Long>> voices=new HashMap<>();
    /** Receives every sound request, audible or not, for developer event logs. */
    public interface Listener { void sound(Map<String,Object> detail); }
    private Listener listener;
    private final Map<String,Integer> loopBuckets=new HashMap<>();
    public void listen(Listener next) { listener=next; }
    /** {@code level} is the volume the sound gets with mute off, so muted agent runs still log the mix. */
    private void report(String kind,String name,float level,float pitch,Map<String,Object> extra) {
        if(listener==null)return;
        Map<String,Object> detail=new java.util.LinkedHashMap<>();
        detail.put("kind",kind);detail.put("name",name);
        detail.put("level",Math.round(level*1000)/1000.0);detail.put("pitch",Math.round(pitch*1000)/1000.0);
        detail.put("audible",!muted&&sounds.containsKey(name)&&level>0);
        if(extra!=null)detail.putAll(extra);
        try { listener.sound(detail); } catch(RuntimeException ignored) {}
    }
    /** Loops change every frame; report only when a loop's volume crosses a 0.05 step. */
    private void reportLoop(String name,float level,float pitch) {
        int bucket=Math.round(Math.max(0,level)*20);
        Integer previous=loopBuckets.put(name,bucket);
        if(previous==null&&bucket==0||previous!=null&&previous==bucket)return;
        report("loop",name,level,pitch,null);
    }
    public void configure(com.mariana.model.GameSettings next){float oldGain=settings.gain(false,forcedMute);creakVolume*=oldGain>0?next.gain(false,forcedMute)/oldGain:0;settings=next;muted=forcedMute||next.on(com.mariana.model.GameSettings.Key.MUTE);for(var e:voices.entrySet())for(long id:e.getValue())sounds.get(e.getKey()).setVolume(id,.45f*settings.gain(false,forcedMute));if(muted&&!sounds.isEmpty()){sounds.get("sea").setVolume(sea,0);sounds.get("wind").setVolume(wind,0);sounds.get("rain").setVolume(rain,0);sounds.get("creak").setVolume(creak,0);creakVolume=0;}}

    private long sea=-1,wind=-1,rain=-1,creak=-1,engine=-1;
    private float creakVolume;
    private int lastFightPulse=-1;
    public AudioDirector(boolean disabled) {
        forcedMute=disabled;muted=disabled;
        if(disabled)return;
        try {
            for(String name:new String[]{"sea","wind","rain","catch","buy","bite","cast-reel","fishing-splash",
                    "fish-thrash","shark-crunch","bail-scoop","bail-pour","fail","thunder","creak","tally-tick","tally-complete",
                    "ending-engine","bird-call","bird-flap"})
                sounds.put(name,Gdx.audio.newSound(Gdx.files.internal("assets/"+name+".wav")));
            for(var voice:com.mariana.model.VoiceBlips.Voice.values())
                for(int variant=0;variant<com.mariana.model.VoiceBlips.VARIANTS;variant++)
                    sounds.put(voice.sample(variant),Gdx.audio.newSound(Gdx.files.internal("assets/"+voice.sample(variant)+".wav")));
            sea=sounds.get("sea").loop(.20f);wind=sounds.get("wind").loop(0);rain=sounds.get("rain").loop(0);
            creak=sounds.get("creak").loop(0);
        } catch(RuntimeException e) { System.err.println("Audio unavailable; continuing silently: "+e.getMessage()); dispose(); }
    }
    public void endingEngine(float throttle) {
        float pitch=.65f+throttle*.6f;
        float volume=settings.gain(false,forcedMute)*(.14f+.29f*throttle);
        reportLoop("ending-engine",throttle<=0?0:settings.gain(false,false)*(.14f+.29f*throttle),pitch);
        if(sounds.isEmpty())return;
        Sound motor=sounds.get("ending-engine");
        if(throttle<=0||muted) {
            if(engine>=0){motor.stop(engine);engine=-1;}
            return;
        }
        if(engine<0)engine=motor.loop(volume,pitch,0);
        else {motor.setVolume(engine,volume);motor.setPitch(engine,pitch);}
    }
    public void update(float storm,boolean playing) { update(storm,playing,0); }
    /** Tilt is the normalized magnitude used by the boat's balance warning. */
    public void update(float storm,boolean playing,float tilt) { update(storm,playing,tilt,1); }
    /** {@code level} 0..1 fades the whole soundscape, e.g. to silence on a black screen. */
    public void update(float storm,boolean playing,float tilt,float level) {
        level=Math.max(0,Math.min(1,level));
        float volume=settings.gain(true,forcedMute)*(playing?1:.45f)*level;
        float seaVolume=volume*(.20f+storm*.18f),windVolume=volume*storm*.18f,rainVolume=volume*Math.max(0,storm-.2f)*.26f;
        float strain=Math.max(0,Math.min(1,(Math.abs(tilt)-.08f)/.92f));
        float target=playing&&!muted&&strain>0?(.10f+strain*.46f)*settings.gain(false,forcedMute)*level:0;
        float mix=settings.gain(true,false)*(playing?1:.45f)*level;
        reportLoop("sea",mix*(.20f+storm*.18f),1);reportLoop("wind",mix*storm*.18f,1);reportLoop("rain",mix*Math.max(0,storm-.2f)*.26f,1);
        reportLoop("creak",playing&&strain>0?(.10f+strain*.46f)*settings.gain(false,false)*level:0,.78f+strain*.40f);
        if(sounds.isEmpty())return;
        sounds.get("sea").setVolume(sea,seaVolume);
        sounds.get("wind").setVolume(wind,windVolume);
        sounds.get("rain").setVolume(rain,rainVolume);
        // Stop immediately for menus/mute; ease changing strain so the hull does not pop.
        if(target==0)creakVolume=0;
        else creakVolume+=(target-creakVolume)*Math.min(1,Gdx.graphics.getDeltaTime()*7f);
        sounds.get("creak").setVolume(creak,creakVolume);
        sounds.get("creak").setPitch(creak,.78f+strain*.40f);
    }
    /** Sound the first thrash after the hook-set, then every third visual pulse. */
    public void updateFishFight(int thrashPulse,boolean playing) {
        if(thrashPulse==lastFightPulse)return;
        lastFightPulse=thrashPulse;
        if(playing&&thrashPulse%THRASH_PULSES_PER_SPLASH==1) {
            int splash=thrashPulse/THRASH_PULSES_PER_SPLASH;
            play("fish-thrash",.94f+.06f*(splash%3));
        }
    }
    public void play(String name) { play(name,1); }
    public void play(String name,float pitch) {
        if(!Float.isFinite(pitch))throw new IllegalArgumentException("Invalid sound pitch");
        float volume=.45f*settings.gain(false,forcedMute),clamped=Math.max(.8f,Math.min(1.4f,pitch));
        report("one-shot",name,.45f*settings.gain(false,false),clamped,null);
        if(!muted&&sounds.containsKey(name)) {
            Sound sound=sounds.get(name);
            long id=sound.play(volume,clamped,0);
            var ids=voices.computeIfAbsent(name,k->new java.util.ArrayDeque<>());
            ids.addLast(id);if(ids.size()>64)ids.removeFirst();
        }
    }
    /** One voice blip; short enough that it is never tracked for volume changes. */
    public void blip(String sample,float pitch) { blip(sample,pitch,-1); }
    /** {@code letter} is the index of the typed letter that sounded, or -1 when unknown. */
    public void blip(String sample,float pitch,int letter) {
        if(!Float.isFinite(pitch))return;
        float volume=.30f*settings.gain(false,forcedMute),clamped=Math.max(.5f,Math.min(2f,pitch));
        report("blip",sample,.30f*settings.gain(false,false),clamped,letter<0?null:Map.of("letter",letter));
        if(muted||!sounds.containsKey(sample))return;
        sounds.get(sample).play(volume,clamped,0);
    }
    public boolean muted() { return muted; }
    @Override public void dispose() { for(Sound s:sounds.values())s.dispose();sounds.clear();voices.clear(); }
}
