package com.fifthtide.debug;

import com.fifthtide.model.GameSession;
import java.nio.file.*;
import java.util.*;

/** Agent-only diagnostics; never changes model state. */
public final class FlightRecorder {
    private final Path run;
    private volatile long heartbeat=System.nanoTime();
    private Set<Integer> hazards=Set.of();
    private String phase="";
    private volatile long writeFailures;
    private static java.io.PrintStream glOutput;
    public static void closeGlLog() {if(glOutput!=null)glOutput.close();}
    private final Thread watchdog;
    private static final java.util.concurrent.atomic.AtomicLong GL_ERRORS=new java.util.concurrent.atomic.AtomicLong(), GL_FAILURES=new java.util.concurrent.atomic.AtomicLong();
    public long writeFailures() {return writeFailures;}
    public void close() {watchdog.interrupt();}
    public static long glErrors() {return GL_ERRORS.get();}
    public static long glFailures() {return GL_FAILURES.get();}
    
    public FlightRecorder(Path run) {
        this.run=run;
        watchdog=new Thread(()->{
            try {
                while(true) {
                    Thread.sleep(1000);
                    if(System.nanoTime()-heartbeat<30_000_000_000L)continue;
                    StringBuilder stacks=new StringBuilder();
                    Thread.getAllStackTraces().forEach((thread,trace)->{
                        stacks.append(thread.getName()).append(" ").append(thread.getState()).append('\n');
                        for(var line:trace)stacks.append("  at ").append(line).append('\n');
                    });
                    if(!DebugEvidence.publish(run.resolve("hang.txt"),stacks.toString(),200))writeFailures++;
                    return;
                }
            } catch(InterruptedException stopped) {Thread.currentThread().interrupt();}
            catch(Exception failure) {DebugEvidence.recordFailure(run.resolve("hang.txt"),failure);}
        },"agent-watchdog");
        watchdog.setDaemon(true);watchdog.start();
    }
    public static java.io.PrintStream openGlLog(Path path) throws java.io.IOException {
        GL_ERRORS.set(0);GL_FAILURES.set(0);
        java.io.OutputStream file=Files.newOutputStream(path);
        glOutput=new java.io.PrintStream(new java.io.OutputStream() {
            private int matched;private boolean errorLine,failed;
            @Override public synchronized void write(int value) {write(new byte[]{(byte)value},0,1);}
            @Override public synchronized void write(byte[] bytes,int offset,int length) {
                for(int i=offset;i<offset+length;i++) {
                    char c=(char)(bytes[i]&255);
                    if(c=='\n'){if(errorLine)GL_ERRORS.incrementAndGet();matched=0;errorLine=false;}
                    else if(c=="ERROR".charAt(matched)){if(++matched==5){errorLine=true;matched=0;}}
                    else matched=c=='E'?1:0;
                }
                if(!failed)try{file.write(bytes,offset,length);}catch(Exception e){failed=true;GL_FAILURES.incrementAndGet();DebugEvidence.recordFailure(path,e);}
            }
            @Override public void flush() {try{file.flush();}catch(Exception e){if(!failed)GL_FAILURES.incrementAndGet();failed=true;}}
            @Override public void close() {try{file.close();}catch(Exception e){GL_FAILURES.incrementAndGet();DebugEvidence.recordFailure(path,e);}}
        },true);
        return glOutput;
    }
    public void attach(GameSession session,DebugClock clock) {session.observeEvents((type,text)->event(clock.steps(),type,text));}
    public void heartbeat(){heartbeat=System.nanoTime();}
    public void event(long step,String type,Object value) {
        try {Files.writeString(run.resolve("events.jsonl"),DebugEvidence.json(Map.of("step",step,"type",type,"value",value))+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(Exception e){writeFailures++;DebugEvidence.recordFailure(run.resolve("events.jsonl"),e);}
    }
    public void observe(long step,GameSession session) {
        String next=session.phase().name();
        if(!next.equals(phase)){event(step,"phase",next);phase=next;}
        Set<Integer> current=new HashSet<>();
        for(var h:session.hazards()){current.add(h.id());if(!hazards.contains(h.id()))event(step,"hazard-spawn",Map.of("id",h.id(),"type",h.type().name()));}
        for(int id:hazards)if(!current.contains(id))event(step,"hazard-resolution",id);
        hazards=current;
    }
    public List<String> watch(long step,GameSession session) {
        List<String> violations=checkInvariants(session);
        for(String message:violations)event(step,"invariant",message);
        return violations;
    }
    public static List<String> checkInvariants(GameSession session) {
        List<String> violations=new ArrayList<>();
        // TODO(human): The owner will add their own game invariants here.
        if(!Float.isFinite(session.flood())||session.flood()<0||session.flood()>100)violations.add("Invariant: flood outside 0..100");
        if(session.coins()<0)violations.add("Invariant: negative coins");
        if(session.hazards().size()>session.day().maxHazards())violations.add("Invariant: hazards exceed daily cap");
        return List.copyOf(violations);
    }
}
