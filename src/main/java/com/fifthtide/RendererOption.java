package com.fifthtide;

/** Retains the Vulkan CLI spelling for scripts; there is only one backend. */
public enum RendererOption {
    VULKAN;
    public static RendererOption parse(String[] args) {
        boolean seen=false;
        for(String arg:args)if(arg.startsWith("--renderer=")){
            if(seen)throw new IllegalArgumentException("Specify --renderer only once");seen=true;
            if(arg.equals("--renderer=opengl"))throw new IllegalArgumentException("OpenGL has been removed. Vulkan is required; omit --renderer or use --renderer=vulkan.");
            if(!arg.equals("--renderer=vulkan"))throw new IllegalArgumentException("Use --renderer=vulkan or omit --renderer; Vulkan is the only renderer.");
        }
        return VULKAN;
    }
    public static String[] gameArguments(String[] args){return java.util.Arrays.stream(args).filter(a->!a.startsWith("--renderer=")).toArray(String[]::new);}
}
