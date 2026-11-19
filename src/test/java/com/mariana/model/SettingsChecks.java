package com.mariana.model;

import java.nio.file.*;
import java.util.Properties;
import static com.mariana.model.GameSettings.Key.*;
import static com.mariana.model.GameSettings.Action.*;

/** Behavioral preference checks, all file operations confined to a disposable directory. */
public final class SettingsChecks {
    private static void check(boolean v,String text){if(!v)throw new AssertionError(text);}
    public static void verify() throws Exception {
        GameSettings defaults=new GameSettings();
        check(defaults.get(AMBIENT_OCCLUSION)==2,"AO defaults High");
        for(int tier=0;tier<3;tier++){
            var s=defaults.preset(tier);
            check(s.get(AMBIENT_OCCLUSION)==tier,"AO follows graphics tier");
            check(GameSettings.from(s.properties()).equals(s),"AO survives preference round trip");
        }
        check(defaults.with(AMBIENT_OCCLUSION,0).preset().equals("Custom"),"AO participates in preset identity");
        for(String value:new String[]{"-1","3","NaN"}){
            Properties p=new Properties();p.setProperty("AMBIENT_OCCLUSION",value);
            check(GameSettings.from(p).get(AMBIENT_OCCLUSION)==2,"Invalid AO defaults High");
        }
        check(GameSettings.from(new Properties()).get(AMBIENT_OCCLUSION)==2,"Old preferences default AO High");
        check(defaults.get(SHADOWS)==3,"Shadows default High");
        for(int tier=0;tier<3;tier++){
            var s=defaults.preset(tier);
            check(s.get(SHADOWS)==tier+1,"Preset maps Low/Medium/High to shadow tier");
            check(GameSettings.from(s.properties()).equals(s),"Shadows survive preference round trip");
            Properties old=s.properties();old.remove("SHADOWS");
            check(GameSettings.from(old).get(SHADOWS)==tier+1,"Old file without shadow key keeps its preset tier");
            check(GameSettings.from(old).preset().equals(s.preset()),"Old file keeps its preset name");
            old.setProperty("SHADOWS","9");
            check(GameSettings.from(old).get(SHADOWS)==tier+1,"Invalid shadow value infers tier, not High");
        }
        check(defaults.with(SHADOWS,0).preset().equals("Custom"),"Shadows Off is manual only");
        for(int tier=0;tier<3;tier++)check(defaults.preset(tier).with(SHADOWS,0).preset(tier).get(SHADOWS)==tier+1,"Preset re-enables shadows");
        Properties custom=defaults.with(AMBIENT_OCCLUSION,1).with(MSAA,8).properties();custom.remove("SHADOWS");
        check(GameSettings.from(custom).get(SHADOWS)==2,"Custom old file infers shadow tier from AO");
        check(GameSettings.from(new Properties()).get(SHADOWS)==3,"Missing file keeps High defaults");
        check(defaults.preset().equals("High")&&defaults.get(MSAA)==4&&defaults.get(SCALE)==100&&defaults.get(WATER)==1,"Current visual defaults retained");
        check(defaults.get(SENSITIVITY)==13&&defaults.get(FOV)==75&&!defaults.on(GameSettings.Key.MUTE),"Current input/audio defaults retained");
        for(int i=0;i<3;i++)check(defaults.preset(i).preset().equals(new String[]{"Low","Medium","High"}[i]),"Preset coherent");
        check(defaults.with(WEATHER,0).preset().equals("Custom"),"Individual graphics setting selects Custom");
        check(defaults.with(GameSettings.Key.MUTE,1).preset().equals("High"),"Audio does not alter graphics preset");
        Properties partial=new Properties();partial.setProperty("waterDetail","HIGH");partial.setProperty("FOV","NaN");partial.setProperty("SCALE","999");partial.setProperty("width","-5");
        var migrated=GameSettings.from(partial);check(migrated.get(WATER)==2&&migrated.get(FOV)==75&&migrated.get(SCALE)==100&&migrated.display().width()==960,"Migration, partial and invalid values safe");
        try{defaults.bind(FORWARD,defaults.binding(BACKWARD));throw new AssertionError("Conflict accepted");}catch(IllegalArgumentException expected){}
        for(int key:new int[]{111,66,61,19,20,21,22,132})try{defaults.bind(FORWARD,key);throw new AssertionError("Reserved menu/debug key accepted");}catch(IllegalArgumentException expected){}
        var rebound=defaults.bind(FORWARD,54).bind(BACKWARD,51).bind(FORWARD,47).bind(USE,-2);
        check(GameSettings.from(rebound.properties()).equals(rebound),"Valid swapped keyboard and mouse bindings survive restart");
        check(rebound.resetBindings().equals(defaults),"Binding reset restores usable defaults");
        check(defaults.with(GameSettings.Key.MASTER,50).with(SOUND,20).gain(false,false)==.1f,"Effects gain multiplies master and category");
        check(defaults.with(GameSettings.Key.MASTER,50).with(AMBIENCE,40).gain(true,false)==.2f,"Ambience gain independent");
        check(defaults.gain(false,true)==0&&defaults.with(GameSettings.Key.MUTE,1).gain(true,false)==0,"Forced and persisted mute respected");
        var edit=new SettingsEdit(defaults);edit.draft(defaults.preset(0));check(edit.confirmed().equals(defaults),"Pending values do not mutate confirmed state");edit.cancel();check(edit.draft().equals(defaults),"Cancel restores all uncommitted values");
        edit.draft(defaults.with(AMBIENT_OCCLUSION,1));check(!edit.displayChanged(),"AO applies without a display trial");edit.cancel();check(edit.draft().get(AMBIENT_OCCLUSION)==2,"Cancel restores AO");
        edit.draft(defaults.with(AMBIENT_OCCLUSION,0));edit.confirm();check(edit.confirmed().get(AMBIENT_OCCLUSION)==0,"Apply confirms AO");edit=new SettingsEdit(defaults);
        edit.draft(defaults.preset(0));edit.confirm();check(edit.confirmed().preset().equals("Low"),"Apply confirms draft");edit.reset();check(edit.draft().equals(defaults)&&edit.confirmed().preset().equals("Low"),"Reset is pending");edit.cancel();
        edit.draft(edit.draft().withDisplay(new GameSettings.Display(true,1920,1080,0,60)));check(edit.displayChanged(),"Disruptive display changes detected");edit.trial(100);check(!edit.expired(100+SettingsEdit.TRIAL_NANOS-1)&&edit.expired(100+SettingsEdit.TRIAL_NANOS),"Display timeout uses real time");edit.cancel();check(!edit.trial()&&!edit.displayChanged(),"Cancel resets display trial");
        Path root=Files.createTempDirectory("fifth-tide-settings-");
        try{
            Path file=root.resolve("prefs/settings.properties");var store=new SettingsStore(file);
            check(store.load().equals(defaults),"Missing file defaults");store.save(rebound);check(store.load().equals(rebound),"Preferences persist independently");
            store.beginTrial();check(store.load().equals(rebound),"Interrupted trial recovers confirmed preferences");check(store.warning().contains("Interrupted"),"Recovery is visible");
            Files.writeString(file,"bad=\\uNOTHEX");check(store.load().equals(defaults)&&!store.warning().isEmpty(),"Corrupt file falls back visibly");check(Files.readString(file).contains("NOTHEX"),"Corrupt user file preserved");
            Path obstacle=root.resolve("not-a-directory");Files.writeString(obstacle,"keep");var failure=new SettingsStore(obstacle.resolve("settings.properties"));try{failure.save(defaults);throw new AssertionError("Write failure hidden");}catch(java.io.IOException expected){}check(Files.readString(obstacle).equals("keep"),"Failure preserves existing files");
            var fullscreen=defaults.withDisplay(new GameSettings.Display(false,1024,768,0,0)).withDisplay(new GameSettings.Display(true,1920,1080,0,60));store.save(fullscreen);store.beginTrial();var safe=new SettingsStore(file).load();check(!safe.display().fullscreen()&&safe.display().width()==1024&&safe.display().height()==768,"Interrupted fullscreen trial restores saved window dimensions");
        }finally{try(var files=Files.walk(root)){for(Path p:files.sorted(java.util.Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
