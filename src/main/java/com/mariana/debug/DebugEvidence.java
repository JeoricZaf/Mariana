package com.mariana.debug;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.JsonWriter;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

/** Writes one framebuffer and its same-frame state under the isolated run directory. */
public final class DebugEvidence {
    private static final String BUILD_IDENTITY=computeBuildIdentity();
    private final Path run;
    private int sequence;
    private long writeFailures;
    public long writeFailures() {return writeFailures;}
    public boolean write(Path path,String value,int timeoutMs) {
        boolean ok=publish(path,value,timeoutMs);if(!ok)writeFailures++;return ok;
    }
    public void failed(Path path,Exception error) {writeFailures++;recordFailure(path,error);}
    private Map<String,Object> lastSnapshot;
    public DebugEvidence(Path run) { this.run=run; }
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
            Pixmap image=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            try { PixmapIO.writePNG(Gdx.files.absolute(dir.resolve("frame.tmp.png").toString()),image,-1,true); }
            finally { image.dispose(); }
            Files.writeString(dir.resolve("state.tmp.json"),json(state));
            Files.move(dir.resolve("frame.tmp.png"),dir.resolve("frame.png"));
            Files.move(dir.resolve("state.tmp.json"),dir.resolve("state.json"));
            System.out.println("DEBUG_CAPTURE "+dir.toAbsolutePath());
            return dir.toAbsolutePath();
        } catch(Exception e) { throw new IllegalStateException("Debug capture failed",e); }
    }
    public Path crop(Path capture,Map<String,Object> state,String argument) {
        Map<String,Object> options=cropOptions(state,argument);
        int zoom=(int)options.get("zoom");
        java.util.List<?> screen=(java.util.List<?>)options.get("screen");
        Pixmap source=new Pixmap(Gdx.files.absolute(capture.resolve("frame.png").toString()));
        int width=Math.min(192,source.getWidth()),height=Math.min(192,source.getHeight());
        java.util.List<?> logical=(java.util.List<?>)state.get("logicalSize");
        int x=Math.round(((Number)screen.get(0)).floatValue()*source.getWidth()/((Number)logical.get(0)).floatValue())-width/2;
        int y=source.getHeight()-Math.round(((Number)screen.get(1)).floatValue()*source.getHeight()/((Number)logical.get(1)).floatValue())-height/2;
        x=Math.max(0,Math.min(source.getWidth()-width,x));y=Math.max(0,Math.min(source.getHeight()-height,y));
        Pixmap output=new Pixmap(width*zoom,height*zoom,Pixmap.Format.RGBA8888);
        try{output.setFilter(Pixmap.Filter.NearestNeighbour);output.drawPixmap(source,x,y,width,height,0,0,width*zoom,height*zoom);Path path=capture.resolve("crop.png");PixmapIO.writePNG(Gdx.files.absolute(path.toString()),output);return path;}
        finally{source.dispose();output.dispose();}
    }
    public static Map<String,Object> cropOptions(Map<String,Object> state,String argument) {
        var match=java.util.regex.Pattern.compile("crop=(.+?)(?:\\s+zoom=([1-8]))?").matcher(argument);
        if(!match.matches())throw new IllegalArgumentException("capture crop=<target-id> [zoom=1..8]");
        String target=match.group(1);int zoom=match.group(2)==null?2:Integer.parseInt(match.group(2));
        for(Object value:(java.util.List<?>)state.getOrDefault("targets",java.util.List.of())){
            Map<?,?> item=(Map<?,?>)value;
            if(target.equals(item.get("id"))&&Boolean.TRUE.equals(item.get("visible")))return Map.of("screen",item.get("screen"),"zoom",zoom);
        }
        throw new IllegalArgumentException("Crop target is absent or offscreen; use targets");
    }
    public void crash(Throwable failure) throws Exception {
        StringBuilder text=new StringBuilder(failure.toString()).append('\n');
        for(StackTraceElement line:failure.getStackTrace()) { if(text.length()>16000)break; text.append(line).append('\n'); }
        write(run.resolve("crash.txt"),text.substring(0,Math.min(text.length(),16384)),200);
        if(lastSnapshot!=null)write(run.resolve("last-state.json"),json(lastSnapshot),200);
    }
    /** Atomic visibility with bounded retries for Windows readers lacking delete sharing. */
    public static boolean publish(Path path,String value,int timeoutMs) {
        Path temp=path.resolveSibling(path.getFileName()+".tmp");
        long deadline=System.nanoTime()+timeoutMs*1_000_000L;
        Exception failure=null;
        do {
            try {
                Files.writeString(temp,value);
                Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
                return true;
            } catch(Exception e) {failure=e;}
            if(System.nanoTime()>=deadline)break;
            try {Thread.sleep(10);}catch(InterruptedException e){Thread.currentThread().interrupt();failure=e;break;}
        } while(true);
        recordFailure(path,failure);
        return false;
    }
    public static void recordFailure(Path path,Exception failure) {
        String message="Evidence write skipped: "+path+": "+failure+"\n";
        System.err.print(message);
        try {Files.writeString(path.getParent().resolve("io-errors.log"),message,StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(Exception ignored) { /* stderr and the in-memory counter remain available. */ }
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
