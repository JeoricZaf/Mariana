package com.mariana.debug;

import com.mariana.model.GameSession;
import java.nio.file.*;
import java.util.*;
import com.badlogic.gdx.utils.JsonReader;

public final class AgentChecks {
    public static void verify() throws Exception {
        for(String flag:new String[]{"--save-dir","--settings-dir","--screenshots","--debug-script"}) {
            try {DebugOptions.parse(new String[]{"--agent",flag,"outside"});throw new AssertionError("Path override accepted");}
            catch(IllegalArgumentException expected){}
        }
        if(!DebugOptions.parse(new String[]{"--agent"}).agent())throw new AssertionError("agent flag");
        Path root=Path.of("build/verification/agent").toAbsolutePath();Files.createDirectories(root);
        Path run=Files.createTempDirectory(root,"check-");
        try {AgentSession.validateRun(run);}finally{Files.delete(run);}
        try{AgentSession.validateRun(root);throw new AssertionError("unlocked root");}catch(IllegalArgumentException expected){}
        GameSession session=new GameSession(72831);
        if(!FlightRecorder.checkInvariants(session).isEmpty())throw new AssertionError("healthy invariants");
        invariantWatch(root);
        eventTail(root);
        recorderFailures(root);
        idleEvidence(root);
        if(!AgentSession.inspect(session,"session.phase").equals("STORY"))throw new AssertionError("reflection");
        try{AgentSession.inspect(session,"session.phase()");throw new AssertionError("evaluation");}catch(IllegalArgumentException expected){}
        String script="{\"version\":2,\"commands\":[{\"action\":\"title\"},"+"{\"action\":\"step\",\"count\":1},".repeat(130)+"{\"action\":\"quit\"}]}";
        if(DebugScript.parse(script).commands().size()!=132)throw new AssertionError("v2 live replay");
        if(!AgentSession.help().contains("capture"))throw new AssertionError("command help");
    }
    private static void invariantWatch(Path root) throws Exception {
        Path run=Files.createTempDirectory(root,"check-invariant-");
        try {
            DebugController controller=new DebugController();
            GameSession session=controller.session();
            AgentSession agent=new AgentSession(run,controller,new DebugEvidence(run));
            var boatField=GameSession.class.getDeclaredField("boat");boatField.setAccessible(true);
            Object boat=boatField.get(session);
            var flood=boat.getClass().getDeclaredField("flood");flood.setAccessible(true);
            flood.setFloat(boat,101f); // Corrupt test-owned state without adding a model setter.
            if(!FlightRecorder.checkInvariants(session).equals(List.of("Invariant: flood outside 0..100")))throw new AssertionError("violation must be returned, not thrown");
            AgentSession.atomic(run.resolve("command.json"),"{\"id\":\"step\",\"action\":\"step\",\"argument\":\"10\"}");
            agent.beforeFrame(session);controller.clock().nextDelta(true);
            agent.afterFrame(session,Map.of("renderer","full diagnostic payload"),false);
            var reply=new JsonReader().parse(Files.readString(run.resolve("reply.json")));
            if(reply.getBoolean("ok")||!reply.get("error").getString("code").equals("invariant")||reply.get("invariants").size!=1)throw new AssertionError("invariant error reply");
            if(!controller.clock().frozen()||controller.clock().pending()!=0||controller.clock().steps()!=1)throw new AssertionError("watch must stop remaining steps without resetting time");
            var events=AgentSession.events(run.resolve("events.jsonl"),100);
            if(!events.get("events").toString().contains("type=invariant"))throw new AssertionError("invariant event missing");
            for(String action:List.of("inspect","state")) {
                String arg=action.equals("inspect")?"session.phase":"";
                AgentSession.atomic(run.resolve("command.json"),DebugEvidence.json(Map.of("id",action,"action",action,"argument",arg)));
                agent.beforeFrame(session);agent.afterFrame(session,Map.of("renderer","full diagnostic payload"),false);
                reply=new JsonReader().parse(Files.readString(run.resolve("reply.json")));
                if(!reply.getBoolean("ok"))throw new AssertionError("inspection must remain available after a violation");
                if(reply.has("renderer")!=action.equals("state"))throw new AssertionError("only state replies contain full diagnostics");
            }
        } finally {try(var files=Files.walk(run)){for(Path file:files.sorted(Comparator.reverseOrder()).toList())Files.delete(file);}}
    }
    private static void recorderFailures(Path root) throws Exception {
        Path run=Files.createTempDirectory(root,"check-recorder-");
        FlightRecorder recorder=new FlightRecorder(run);
        try {
            Files.createDirectory(run.resolve("events.jsonl"));
            GameSession session=new GameSession(72831);
            recorder.attach(session,new DebugClock());session.startDay();
            if(session.phase()!=GameSession.Phase.PLAYING||recorder.writeFailures()!=1)throw new AssertionError("recorder I/O must not interrupt model operation");
            try(var log=FlightRecorder.openGlLog(run.resolve("gl.log"))) {log.print("ERR");log.println("OR synthetic");log.println("ordinary line");}
            if(FlightRecorder.glErrors()!=1)throw new AssertionError("incremental GL line count");
        } finally {recorder.close();try(var files=Files.walk(run)){for(Path file:files.sorted(Comparator.reverseOrder()).toList())Files.delete(file);}}
    }
    private static void idleEvidence(Path root) throws Exception {
        Path run=Files.createTempDirectory(root,"check-idle-");
        AgentSession agent=new AgentSession(run,new DebugController(),new DebugEvidence(run));
        try {
            GameSession session=new GameSession(72831);
            agent.afterFrame(session,Map.of("frame",1),true);
            String first=Files.readString(run.resolve("last-state.json"));
            agent.afterFrame(session,Map.of("frame",2),true);
            if(!first.equals(Files.readString(run.resolve("last-state.json"))))throw new AssertionError("idle frame must not republish evidence");
        } finally {agent.close();try(var files=Files.walk(run)){for(Path file:files.sorted(Comparator.reverseOrder()).toList())Files.delete(file);}}
    }
    private static void eventTail(Path root) throws Exception {
        Path file=Files.createTempFile(root,"check-events-",".jsonl");
        try {
            StringBuilder lines=new StringBuilder();
            for(int i=0;i<110;i++)lines.append(DebugEvidence.json(Map.of("step",i,"type","test","value",Map.of("nested",true)))).append('\n');
            Files.writeString(file,lines);
            var tail=AgentSession.events(file,AgentSession.eventCount(""));
            var events=(List<?>)tail.get("events");
            if(events.size()!=100||!tail.get("eventsTotal").equals(110L)||!((Map<?,?>)events.get(0)).get("step").equals(10L))throw new AssertionError("bounded object event tail");
            if(((List<?>)AgentSession.events(file,AgentSession.eventCount("2")).get("events")).size()!=2)throw new AssertionError("custom event count");
            for(String arg:List.of("0","1001","invalid","2 3","type="))try{AgentSession.eventCount(arg);AgentSession.eventType(arg);throw new AssertionError("invalid event argument accepted: "+arg);}catch(IllegalArgumentException expected){}
            Files.writeString(file,DebugEvidence.json(Map.of("step",200,"type","sound","value",Map.of("name","bite")))+"\n",java.nio.file.StandardOpenOption.APPEND);
            for(String arg:List.of("type=sound","5 type=sound","type=sound 5")) {
                var sounds=AgentSession.events(file,AgentSession.eventCount(arg),AgentSession.eventType(arg));
                var only=(List<?>)sounds.get("events");
                if(only.size()!=1||!sounds.get("eventsTotal").equals(1L)||!((Map<?,?>)only.get(0)).get("type").equals("sound"))throw new AssertionError("event type filter: "+arg);
            }
            if(AgentSession.eventType("7")!=null)throw new AssertionError("no type filter by default");
        } finally {Files.delete(file);}
        bugReport(root);
    }
    private static void bugReport(Path root) throws Exception {
        Path dir=Files.createTempDirectory(root,"check-report-");
        try {
            Path events=dir.resolve("events.jsonl"),save=dir.resolve("save.properties"),capture=Files.createDirectory(dir.resolve("capture-0001"));
            StringBuilder lines=new StringBuilder();
            for(int i=0;i<BugReport.EVENT_LINES+5;i++)lines.append("{\"step\":").append(i).append("}\n");
            Files.writeString(events,lines);Files.writeString(save,"day=3\n");
            Files.writeString(capture.resolve("frame.png"),"png");Files.writeString(capture.resolve("state.json"),"{}");
            var time=java.time.LocalDateTime.of(2026,12,7,14,32,5);
            Path first=BugReport.open(dir.resolve("reports"),time,"  boat sank  ",Map.of("day",3),events,save,dir.resolve("missing.properties"));
            Path second=BugReport.open(dir.resolve("reports"),time,"",null,null,null,null);
            if(!first.getFileName().toString().equals("20261207-143205")||!second.getFileName().toString().equals("20261207-143205-2"))throw new AssertionError("report folder names");
            var copied=Files.readAllLines(first.resolve("events.jsonl"));
            if(copied.size()!=BugReport.EVENT_LINES||!copied.get(0).equals("{\"step\":5}"))throw new AssertionError("report keeps the latest events");
            if(!Files.readString(first.resolve("save.properties")).equals("day=3\n")||Files.exists(first.resolve("settings.properties")))throw new AssertionError("report copies only existing files");
            String report=Files.readString(first.resolve("report.json"));
            if(!report.contains("\"note\":\"boat sank\"")||!report.contains("\"day\":3")||!report.contains("\"hasSettings\":false"))throw new AssertionError("report facts: "+report);
            BugReport.attachCapture(first,capture);
            if(!Files.exists(first.resolve("frame.png"))||!Files.exists(first.resolve("state.json")))throw new AssertionError("report frame");
        } finally {try(var files=Files.walk(dir)){for(Path file:files.sorted(Comparator.reverseOrder()).toList())Files.delete(file);}}
    }

}
