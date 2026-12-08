package com.mariana.debug;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.mariana.model.GameSession;
import java.nio.file.*;
import java.util.*;

/** One outstanding file command, acknowledged only after its final rendered frame. */
public final class AgentSession {
    private static final Map<String,String> COMMANDS=Map.ofEntries(
        Map.entry("start","Start title or practice:1..practice:5 (through virtual menu input)"),Map.entry("status","Read compact live status"),
        Map.entry("stop","Record quit and stop"),Map.entry("replay","Run a recorded debug script"),
        Map.entry("help","List game commands without a window"),Map.entry("step","Advance count=1..600 fixed frames"),
        Map.entry("state","Read live state"),Map.entry("capture","Capture full frame and same-frame state; crop=<target-id> zoom=1..8"),Map.entry("filmstrip","Client: count=1..16 every=1..600; captures and contact sheet"),Map.entry("compare","Client: before.png after.png; heatmap and changed percentage"),
        Map.entry("events","Read latest N event objects (default 100, range 1..1000); type=<name> keeps one type, e.g. type=sound"),Map.entry("inspect","Read fields: session.<field>.<field>"),
        Map.entry("press","Queue a key or mouse button for one step"),Map.entry("hold","Hold a key across steps"),Map.entry("release","Release a held key"),
        Map.entry("look","Queue dx dy in virtual pixels for the next step"),Map.entry("scroll","Queue signed integer wheel notches for the next step"),Map.entry("click","Queue click by exact label, otherwise unique case-insensitive prefix; then step"));
    private final ScriptedInput input; private final HudInventory ui;
    private DeveloperCommands developer; private Object commandResult;
    public void developer(DeveloperCommands commands){developer=commands;}
    private GameSession observed;
    private boolean settling;
    private final Path run;
    private final DebugController controller;
    private final DebugEvidence evidence;
    private final FlightRecorder recorder;
    private final List<Map<String,Object>> replay=new ArrayList<>();
    private String id,action,argument;
    private Map<String,Object> error;
    private long watchedStep=-1;
    private boolean initialized;
    public void close() {recorder.close();FlightRecorder.closeGlLog();}
    /** Logs a game-side event (e.g. a sound) at the current simulation step. */
    public void event(String type,Object value) {recorder.event(controller.clock().steps(),type,value);}
    private long recordingErrors() {return evidence.writeFailures()+recorder.writeFailures()+FlightRecorder.glFailures();}
    private List<String> invariants=List.of(), commandInvariants=List.of();
    public AgentSession(Path run,DebugController controller,DebugEvidence evidence) {this(run,controller,evidence,null,null);}
    public AgentSession(Path run,DebugController controller,DebugEvidence evidence,ScriptedInput input,HudInventory ui) {
        this.input=input;this.ui=ui;observed=controller.session();
        this.run=run;this.controller=controller;this.evidence=evidence;recorder=new FlightRecorder(run);recorder.attach(controller.session(),controller.clock());
        replay.add(Map.of("action","title"));writeReplay();
    }
    public static String help(){return DebugEvidence.json(Map.of("ok",true,"step",0,"screen","offline","skipped",List.of(),"ui",Map.of(),"glErrors",0,"runDirectory","","commands",commandHelp(),"keys",ScriptedInput.keyNames()));}
    private static Map<String,String> commandHelp(){var help=new TreeMap<>(COMMANDS);help.putAll(DeveloperCommands.HELP);return help;}
    public static void validateRun(Path run) throws Exception {
        Path root=Path.of("build/verification/agent").toAbsolutePath().normalize();
        if(!run.toAbsolutePath().normalize().getParent().equals(root)||!run.toRealPath().equals(run.toAbsolutePath().normalize()))throw new IllegalArgumentException("Run directory escaped agent root");
    }
    public void beforeFrame(GameSession session) {
        recorder.heartbeat();
        if(input!=null)input.beginFrame(false);
        if(id!=null){if(input!=null)input.beginFrame(controller.clock().pending()>0);return;}
        Path command=run.resolve("command.json");
        if(!Files.exists(command))return;
        try {
            validateRun(run);
            if(Files.size(command)>4096)throw new IllegalArgumentException("Command exceeds 4096 bytes");
            var json=new JsonReader().parse(Files.readString(command));
            id=json.getString("id");action=json.getString("action");argument=json.getString("argument","");
            Files.delete(command);
            recorder.event(controller.clock().steps(),"command",Map.of("action",action,"argument",argument));
            if(developer!=null&&DeveloperCommands.HELP.containsKey(action)) {
                commandResult=developer.execute(action,argument);
                if(action.equals("step"))replay.add(Map.of("action","step","count",argument.isBlank()?1:Integer.parseInt(argument)));
                else if(action.equals("capture"))replay.add(Map.of("action","capture"));
                else if(!Set.of("help","state","status","inspect","events","targets","anchors","ui").contains(action))replay.add(Map.of("action",action,"argument",argument));
                writeReplay();
            } else switch(action) {
                case "step" -> {int count=Integer.parseInt(argument);controller.clock().requestSteps(count);replay.add(Map.of("action","step","count",count));writeReplay();}
                case "capture" -> {if(!argument.isEmpty()&&!argument.startsWith("crop="))throw new IllegalArgumentException("capture [crop=<target-id> zoom=1..8]");replay.add(Map.of("action","capture"));writeReplay();}
                case "press","hold","release","look","scroll","click" -> {
                    if(input==null)throw new IllegalArgumentException("Virtual input requires --agent");
                    ScriptedInput.validate(action,argument);
                    if(action.equals("click")) {var button=ui.resolve(argument);input.click((int)button.get("x")+(int)button.get("w")/2,(int)button.get("y")+(int)button.get("h")/2);}
                    else input.queue(action,argument);
                    replay.add(Map.of("action",action,"argument",argument));writeReplay();
                }
                case "inspect" -> inspect(session,argument);
                case "events" -> eventCount(argument);
                case "stop","status","state" -> {if(!argument.isEmpty())throw new IllegalArgumentException("Unexpected argument");}
                case "test-fault" -> {
                    // Test faults are reachable only from the agent file session.
                    if(argument.equals("crash"))throw new AssertionError("Agent test fault: deliberate crash");
                    if(!argument.equals("hang"))throw new IllegalArgumentException("Test fault must be hang or crash");
                    for(;;)java.util.concurrent.locks.LockSupport.parkNanos(1_000_000_000L);
                }
                default -> {if(developer==null)throw new IllegalArgumentException("Unknown command: "+action);commandResult=developer.execute(action,argument);replay.add(Map.of("action",action,"argument",argument));writeReplay();}
            }
        } catch(Exception e) {
            if(id==null)id="invalid";
            error=Map.of("code","invalid-command","message",e.toString(),"hint","Use agent.py help");
            try{Files.deleteIfExists(command);}catch(Exception ignored){}
        }
        if(input!=null)input.beginFrame(controller.clock().pending()>0);
    }
    public void afterFrame(GameSession session,Map<String,Object> snapshot,boolean title) {
        if(id==null&&initialized)return;
        long step=controller.clock().steps();
        if(observed!=session) {observed=session;recorder.attach(session,controller.clock());recorder.event(step,"announcement",session.message());}
        recorder.observe(step,session);
        if(step!=watchedStep) {
            watchedStep=step;invariants=recorder.watch(step,session);
            if(!invariants.isEmpty()) {
                controller.clock().cancelSteps();
                if(id!=null) {
                    commandInvariants=invariants;
                    error=Map.of("code","invariant","message","Invariant watch detected a violation","hint","Session is frozen; use inspect, state or capture to investigate");
                }
            }
        }
        Map<String,Object> state=new LinkedHashMap<>(snapshot);
        state.put("ok",true);state.put("step",step);state.put("screen",snapshot.getOrDefault("screen",title?"title":session.phase().name().toLowerCase(Locale.ROOT)));
        state.put("skipped",snapshot.getOrDefault("skipped",List.of()));state.put("ui",snapshot.getOrDefault("ui",Map.of()));state.put("runDirectory",run.toString());
        if(!invariants.isEmpty())state.put("invariants",invariants);
        try {
            state.put("glErrors",FlightRecorder.glErrors());
            state.put("recordingErrors",recordingErrors());
            evidence.remember(state);
            if(controller.clock().pending()>0)return;
            if(input!=null&&input.active()){settling=true;return;}
            settling=false;
            evidence.write(run.resolve("last-state.json"),DebugEvidence.json(state),200);
            state.put("recordingErrors",recordingErrors());
            if(!initialized) {initialized=true;evidence.write(run.resolve("ready.json"),DebugEvidence.json(compact(state)),500);}
            if(id==null)return;
            Map<String,Object> reply="state".equals(action)?new LinkedHashMap<>(state):compact(state);
            reply.put("id",id);
            if(commandResult!=null&&!Set.of("state","status","inspect","events").contains(action))reply.put("result",commandResult);
            if(error!=null) {
                reply.put("ok",false);reply.put("error",error);
                if(!commandInvariants.isEmpty())reply.put("invariants",commandInvariants);
                if("click".equals(action)&&ui!=null)reply.put("availableLabels",ui.labels());
            } else switch(action) {
                case "capture" -> {Path dir=evidence.capture(state);reply.put("capture",dir.resolve("frame.png").toString());reply.put("captureState",dir.resolve("state.json").toString());if(!argument.isBlank())reply.put("crop",evidence.crop(dir,state,argument).toString());}
                case "inspect" -> reply.put("inspection",commandResult==null?inspect(session,argument):commandResult);
                case "events" -> reply.putAll(events(run.resolve("events.jsonl"),eventCount(argument),eventType(argument)));
                case "stop" -> Gdx.app.exit();
            }
            publishReply(reply);
        } catch(Exception e) {
            evidence.failed(run.resolve("reply.json"),e);
            if(id!=null) {
                Map<String,Object> reply=compact(state);reply.put("id",id);reply.put("ok",false);
                reply.put("error",Map.of("code","evidence-write","message",e.toString(),"hint","Release file locks and retry; the session is still alive"));
                publishReply(reply);
            }
        } finally {if(controller.clock().pending()==0&&!settling){id=null;error=null;commandResult=null;commandInvariants=List.of();}}
    }
    private void publishReply(Map<String,Object> reply) {
        reply.put("recordingErrors",recordingErrors());
        if(evidence.write(run.resolve("reply.json"),DebugEvidence.json(reply),500))return;
        reply.put("ok",false);reply.put("recordingErrors",recordingErrors());
        reply.put("error",Map.of("code","publication","message","Could not replace reply.json within 500 ms","hint","Release the reply file lock and retry; session remains alive"));
        evidence.write(run.resolve("reply-error.json"),DebugEvidence.json(reply),200);
    }
    public static Map<String,Object> compact(Map<String,Object> state) {
        Map<String,Object> reply=new LinkedHashMap<>();
        for(String key:List.of("ok","step","screen","skipped","ui","glErrors","runDirectory","recordingErrors","developer","macro","selectedTarget","lodReferencePosition"))reply.put(key,state.get(key));
        return reply;
    }
    /** Argument is {@code [count] [type=<name>]} in either order. */
    public static int eventCount(String argument) {
        String number="";
        for(String part:argument.trim().split("\s+")){if(part.isEmpty()||part.startsWith("type="))continue;if(!number.isEmpty())throw new IllegalArgumentException("events [count] [type=<name>]");number=part;}
        int count=number.isEmpty()?100:Integer.parseInt(number);
        if(count<1||count>1000)throw new IllegalArgumentException("events count must be 1..1000");
        return count;
    }
    public static String eventType(String argument) {
        for(String part:argument.trim().split("\s+"))if(part.startsWith("type=")){String type=part.substring(5);if(type.isEmpty())throw new IllegalArgumentException("type= needs a name");return type;}
        return null;
    }
    public static Map<String,Object> events(Path path,int count) throws Exception {return events(path,count,null);}
    /** The latest {@code count} events, keeping only {@code type} when it is not null. */
    public static Map<String,Object> events(Path path,int count,String type) throws Exception {
        ArrayDeque<Object> tail=new ArrayDeque<>();long total=0;
        if(Files.exists(path))try(var lines=Files.newBufferedReader(path)) {
            String line;
            while((line=lines.readLine())!=null) {
                JsonValue event=new JsonReader().parse(line);
                if(type!=null&&!type.equals(event.getString("type","")))continue;
                total++;tail.addLast(jsonValue(event));
                if(tail.size()>count)tail.removeFirst();
            }
        }
        return Map.of("events",List.copyOf(tail),"eventsTotal",total,"eventsPath",path.toAbsolutePath().toString());
    }
    private static Object jsonValue(JsonValue value) {
        if(value.isObject()) {Map<String,Object> map=new LinkedHashMap<>();for(var child:value)map.put(child.name,jsonValue(child));return map;}
        if(value.isArray()) {List<Object> list=new ArrayList<>();for(var child:value)list.add(jsonValue(child));return list;}
        if(value.isLong())return value.asLong();
        if(value.isDouble())return value.asDouble();
        if(value.isBoolean())return value.asBoolean();
        return value.isNull()?null:value.asString();
    }
    public static Object inspect(Object root,String path) throws Exception {
        String[] parts=path.split("\\.",-1);
        if(parts.length>8||!parts[0].equals("session"))throw new IllegalArgumentException("Expected session.field (max depth 8)");
        Object value=root;
        for(int i=1;i<parts.length;i++) {
            if(!parts[i].matches("[A-Za-z_][A-Za-z_0-9]*"))throw new IllegalArgumentException("Fields only; no evaluation");
            var field=value.getClass().getDeclaredField(parts[i]);
            if(java.lang.reflect.Modifier.isStatic(field.getModifiers()))throw new IllegalArgumentException("Instance fields only");
            field.setAccessible(true);value=field.get(value);
        }
        if(value==null||value instanceof Number||value instanceof Boolean||value instanceof String)return value;
        return value instanceof Enum<?> e?e.name():Map.of("type",value.getClass().getName());
    }
    private void writeReplay(){
        // ponytail: Full-history rewrites have quadratic cost and v2 parsing stops at 16 MiB; upgrade to a journal plus bounded export for long sessions.
        var commands=new ArrayList<>(replay);commands.add(Map.of("action","quit"));
        evidence.write(run.resolve("replay.json"),DebugEvidence.json(Map.of("version",2,"commands",commands)),200);
    }
    public static boolean atomic(Path path,String value) {return DebugEvidence.publish(path,value,200);}
}
