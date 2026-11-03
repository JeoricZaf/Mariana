package com.fifthtide.debug;

import com.badlogic.gdx.utils.JsonWriter;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

/** Writes one framebuffer and its same-frame state under the isolated run directory. */
public final class DebugEvidence {
    @FunctionalInterface public interface Capture {void write(Path target)throws Exception;}
    private static final String BUILD_IDENTITY=computeBuildIdentity();
    private final Path run;
    private final Capture capture;
    private int sequence;
    private Map<String,Object> lastSnapshot;
    public DebugEvidence(Path run,Capture capture) { this.run=run;this.capture=java.util.Objects.requireNonNull(capture); }
    public static Path createRun()throws Exception {
        Path root=Path.of("build","verification","developer-mode","runtime").toAbsolutePath().normalize(),part=root.getRoot();
        for(Path component:root) {
            part=part.resolve(component);
            if(Files.isSymbolicLink(part)||(Files.exists(part)&&!part.toRealPath().equals(part)))throw new IllegalArgumentException("Debug output directory must not contain symlinks");
            if(!Files.exists(part))Files.createDirectory(part);
        }
        if(!root.toRealPath().equals(root))throw new IllegalArgumentException("Debug output directory must not contain symlinks");
        return Files.createTempDirectory(root,"run-");
    }
    public void remember(Map<String,Object> snapshot) {lastSnapshot=new java.util.LinkedHashMap<>(snapshot);}
    public Path capture(Map<String,Object> state) {
        try {
            if(Files.isSymbolicLink(run) || !run.toRealPath().equals(run.toAbsolutePath().normalize()))
                throw new IllegalStateException("Debug run directory changed or contains a symlink");
            Path dir;
            do { dir=run.resolve(String.format("capture-%04d",++sequence)); } while(Files.exists(dir));
            Files.createDirectory(dir);
            state=new java.util.LinkedHashMap<>(state);
            state.put("captureId",dir.getFileName().toString());
            capture.write(dir.resolve("frame.tmp.png"));
            Files.writeString(dir.resolve("state.tmp.json"),json(state));
            Files.move(dir.resolve("frame.tmp.png"),dir.resolve("frame.png"));
            Files.move(dir.resolve("state.tmp.json"),dir.resolve("state.json"));
            System.out.println("DEBUG_CAPTURE "+dir.toAbsolutePath());
            return dir.toAbsolutePath();
        } catch(Exception e) { throw new IllegalStateException("Debug capture failed",e); }
    }
    public void crash(Throwable failure) throws Exception {
        StringBuilder text=new StringBuilder(failure.toString()).append('\n');
        for(StackTraceElement line:failure.getStackTrace()) { if(text.length()>16000)break; text.append(line).append('\n'); }
        Files.writeString(run.resolve("crash.txt"),text.substring(0,Math.min(text.length(),16384)));
        if(lastSnapshot!=null)Files.writeString(run.resolve("last-state.json"),json(lastSnapshot));
    }
    public static String json(Object value) {
        try {
            java.io.StringWriter out=new java.io.StringWriter();
            JsonWriter writer=new JsonWriter(out);writer.setOutputType(JsonWriter.OutputType.json);
            writeValue(writer,value);writer.close();return out.toString();
        } catch(java.io.IOException e) {throw new IllegalStateException("JSON serialization failed",e);}
    }
    private static void writeValue(JsonWriter writer,Object value) throws java.io.IOException {
        if(value instanceof Map<?,?> map) {
            writer.object();
            for(var entry:map.entrySet()) {writer.name((String)entry.getKey());writeValue(writer,entry.getValue());}
            writer.pop();
        } else if(value instanceof Iterable<?> list) {
            writer.array();for(Object item:list)writeValue(writer,item);writer.pop();
        } else if(value==null || value instanceof String || value instanceof Number || value instanceof Boolean)writer.value(value);
        else throw new IllegalArgumentException("Unsupported JSON value: "+value.getClass());
    }
    public static String buildIdentity() { return BUILD_IDENTITY; }
    private static String computeBuildIdentity() {
        try {
            Path path=Path.of(DebugEvidence.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if(!Files.isRegularFile(path))return "unavailable";
            return "sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
        } catch(Exception e) { return "unavailable"; }
    }
}
