package com.fifthtide.debug;

import java.nio.file.Path;

/** Frame barrier checks without a window. */
public final class DebugScriptIntegrationChecks {
    public static void verify() {
        DebugController controller=new DebugController();
        DebugScript script=DebugScript.parse("{\"version\":1,\"commands\":[{\"action\":\"step\",\"count\":3},{\"action\":\"capture\"},{\"action\":\"quit\"}]}");
        DebugScriptRunner runner=new DebugScriptRunner(script,controller,Path.of("build"));
        for(int i=0;i<3;i++) {
            runner.beforeFrame(()->{});
            if(runner.captureReady())throw new AssertionError("capture preceded final rendered step");
            if(controller.clock().nextDelta(true)!=DebugClock.STEP)throw new AssertionError("missing simulation step");
            runner.afterFrame();
        }
        runner.beforeFrame(()->{});
        if(!runner.captureReady() || controller.clock().steps()!=3)throw new AssertionError("capture did not follow three rendered steps");
    }
}
