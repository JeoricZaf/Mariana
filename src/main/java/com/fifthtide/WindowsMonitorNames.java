package com.fifthtide;

import java.nio.ByteBuffer;
import java.util.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.windows.WindowsLibrary;
import static org.lwjgl.system.JNI.*;
import static org.lwjgl.system.MemoryUtil.*;

/** Windows DisplayConfig names keyed by the GDI adapter name used by GLFW. */
final class WindowsMonitorNames {
    private WindowsMonitorNames() {}

    static Map<String,String> read() {
        Map<String,String> names=new HashMap<>();
        try(var stack=MemoryStack.stackPush()) {
            var user32=new WindowsLibrary("user32.dll");
            try {
                long sizes=user32.getFunctionAddress("GetDisplayConfigBufferSizes"), query=user32.getFunctionAddress("QueryDisplayConfig"), info=user32.getFunctionAddress("DisplayConfigGetDeviceInfo");
                if(sizes==0||query==0||info==0)return names;
                var pathCount=stack.callocInt(1);var modeCount=stack.callocInt(1);
                for(int attempt=0;attempt<3;attempt++) {
                    if(invokePPI(2,memAddress(pathCount),memAddress(modeCount),sizes)!=0)return names;
                    int paths=pathCount.get(0), modes=modeCount.get(0);
                    if(paths<=0||modes<=0||paths>4096||modes>8192)return names;
                    ByteBuffer path=memCalloc(paths,72), mode=memCalloc(modes,64);
                    try {
                        // LWJGL has no int-plus-five-pointers overload; the flags occupy one native argument slot.
                        int result=invokePPPPPPI(2L,memAddress(pathCount),memAddress(path),memAddress(modeCount),memAddress(mode),0L,query);
                        if(result==122)continue;
                        if(result!=0)return names;
                        Set<String> ambiguous=new HashSet<>();
                        var source=stack.calloc(84);var target=stack.calloc(420);
                        for(int i=0;i<pathCount.get(0);i++) {
                            int base=i*72;
                            header(source,1,84,path,base);header(target,2,420,path,base+20);
                            if(invokePI(memAddress(source),info)!=0)continue;
                            String adapter=memUTF16(memAddress(source)+20);
                            String name=invokePI(memAddress(target),info)==0?memUTF16(memAddress(target)+36).trim():"";
                            add(names,ambiguous,adapter,name);
                        }
                        ambiguous.forEach(names::remove);
                        names.values().removeIf(String::isEmpty);
                        return names;
                    } finally {memFree(path);memFree(mode);}
                }
            } finally {user32.free();}
        } catch(RuntimeException|LinkageError ignored) {return Map.of();}
        return names;
    }

    static void add(Map<String,String> names,Set<String> ambiguous,String adapter,String name) {
        if(names.containsKey(adapter))ambiguous.add(adapter);else names.put(adapter,name);
    }

    private static void header(ByteBuffer result,int type,int size,ByteBuffer path,int offset) {
        result.putInt(0,type).putInt(4,size).putInt(8,path.getInt(offset)).putInt(12,path.getInt(offset+4)).putInt(16,path.getInt(offset+8));
    }
}
