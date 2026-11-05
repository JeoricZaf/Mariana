package com.fifthtide.debug;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class DebugEvidenceChecks {
    public static void verify() throws Exception {
        String plain=DebugEvidence.json(Map.of("count",180,"items",java.util.List.of("one",true)));
        if(!plain.contains("\"count\":180") || plain.contains("\"class\""))throw new AssertionError("JSON must contain plain scalars: "+plain);
        Path root=Files.createTempDirectory(Path.of("build"),"debug-evidence-test-");
        try {
            DebugEvidence evidence=new DebugEvidence(root);
            Map<String,Object> snapshot=new LinkedHashMap<>();snapshot.put("message","quoted \"value\"");
            evidence.remember(snapshot);snapshot.put("message","changed");
            evidence.crash(new IllegalStateException("test failure"));
            String stored=Files.readString(root.resolve("last-state.json"));
            if(!stored.contains("quoted \\\"value\\\"") || stored.contains("changed"))throw new AssertionError("snapshot copy or JSON escaping failed");
            Path missing=root.resolve("missing");
            try {new DebugEvidence(missing).capture(Map.of());throw new AssertionError("capture failure was ignored");}
            catch(IllegalStateException expected) { }
        } finally {
            try(var files=Files.list(root)) {for(Path file:files.toList())Files.delete(file);}
            Files.delete(root);
        }
    }
}
