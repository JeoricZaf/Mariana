package com.fifthtide.benchmark;
import com.badlogic.gdx.utils.*;
import java.util.*;

/** CPU-only regression for plain machine-readable backend identity. */
public final class BenchmarkJsonChecks {
    public static void main(String[] args) {
        var encoded=BenchmarkMain.value(Map.of("backend","vulkan","status","complete","capabilities",Map.of("bits",64,"enabled",true,"heap",List.of(9408517693L)))).toJson(JsonWriter.OutputType.json);
        var decoded=new JsonReader().parse(encoded);
        if(!decoded.getString("backend").equals("vulkan")||!decoded.getString("status").equals("complete")||decoded.get("capabilities").getInt("bits")!=64||!decoded.get("capabilities").getBoolean("enabled")||decoded.get("capabilities").get("heap").getLong(0)!=9408517693L)throw new AssertionError(encoded);
        BenchmarkMain.requireSubmission(2,3,3);
        try{BenchmarkMain.requireSubmission(2,2,2);throw new AssertionError("accepted skipped frame");}catch(IllegalStateException expected){}
        System.out.println("PASS benchmark plain identity JSON (no GPU)");
    }
}
