package com.mariana.debug;

import com.badlogic.gdx.Gdx;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Processes at most one command per frame, keeping each simulation step on its own frame. */
public final class DebugScriptRunner {
    private final DebugScript script;
    private final DebugController controller;
    private final Path run;
    private final List<Map<String,Object>> results=new ArrayList<>();
    private final List<String> captures=new ArrayList<>();
    private int index;
    private boolean stepping, capture;
    public DebugScriptRunner(DebugScript script,DebugController controller,Path run) {this.script=script;this.controller=controller;this.run=run;}
    public void beforeFrame(Runnable reset) {
        if(stepping || capture || index>=script.commands().size())return;
        DebugScript.Command command=script.commands().get(index);
        switch(command.action()) {
            case SCENARIO -> {controller.reset(command.name());reset.run();complete();}
            case OVERLAY -> {controller.setOverlay(command.name(),command.enabled());complete();}
            case STEP -> {controller.clock().requestSteps(command.count());stepping=true;}
            case SUNSET -> {
                if(!controller.finishDay())throw new IllegalStateException("Sunset requires an active practice day");
                complete();
            }
            case RADIO -> {
                if(!controller.session().turnOnRadio(0,com.mariana.model.BoatDeck.RADIO_HATCH_Z))
                    throw new IllegalStateException("Radio requires an active Day 5 practice session");
                complete();
            }
            case PRESS,HOLD,RELEASE,LOOK,CLICK,SCROLL -> throw new IllegalArgumentException("Use tools/agent.py replay for agent input recordings");
            case TITLE -> {complete();}
            case CAPTURE -> capture=true;
            case QUIT -> {complete();writeResult(true,null);Gdx.app.exit();}
        }
    }
    public boolean captureReady() {return capture;}
    public void captured(Path path) {captures.add(path.toString());capture=false;complete();}
    public void afterFrame() {if(stepping && controller.clock().pending()==0){stepping=false;complete();}}
    private void complete() {results.add(Map.of("index",index,"action",script.commands().get(index).action().name().toLowerCase(java.util.Locale.ROOT),"ok",true));index++;}
    public void fail(Throwable failure) {writeResult(false,failure.toString());}
    private void writeResult(boolean ok,String error) {
        try {
            Map<String,Object> result=new LinkedHashMap<>();result.put("schemaVersion",1);result.put("fixedStepCount",controller.clock().steps());result.put("ok",ok);result.put("commands",results);
            result.put("runDirectory",run.toAbsolutePath().toString());result.put("captures",captures);
            if(error!=null){result.put("errorIndex",index);result.put("error",error);}
            Path file=run.resolve("result.json").toAbsolutePath();Files.writeString(file,DebugEvidence.json(result));
            System.out.println("DEBUG_RESULT "+file);
        } catch(Exception e) {throw new IllegalStateException("Could not write debug result",e);}
    }
}
