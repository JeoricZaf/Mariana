package com.fifthtide.debug;

import java.nio.file.*;
import java.util.Map;

/** Real AgentSession loop without GL, driven by Windows lock regression tests. */
public final class AgentPublicationChecks {
    public static void main(String[] args) throws Exception {
        Path run=Path.of(args[0]);DebugController controller=new DebugController();
        AgentSession agent=new AgentSession(run,controller,new DebugEvidence(run));
        while(!Files.exists(run.resolve("finish"))) {
                agent.beforeFrame(controller.session());controller.clock().nextDelta(true);
                agent.afterFrame(controller.session(),Map.of("frame",controller.clock().steps()),true);
                Thread.sleep(10);
        }
    }
}
