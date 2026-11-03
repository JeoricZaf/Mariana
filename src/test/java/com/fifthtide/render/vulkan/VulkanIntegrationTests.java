package com.fifthtide.render.vulkan;

/** Explicit integration suite, separate from the GPU-independent model suite. */
public final class VulkanIntegrationTests {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        Class<?> selector;
        try{selector=Class.forName("com.fifthtide.RendererOption");}
        catch(ClassNotFoundException missing){throw new AssertionError("Explicit renderer selection is missing",missing);}
        var parse=selector.getMethod("parse",String[].class);
        com.fifthtide.RendererOptionChecks.verify();
        check(parse.invoke(null,(Object)new String[]{}).toString().equals("VULKAN"),"Vulkan default");
        check(parse.invoke(null,(Object)new String[]{"--renderer=vulkan"}).toString().equals("VULKAN"),"Vulkan compatibility flag");
        try{parse.invoke(null,(Object)new String[]{"--renderer=bogus"});throw new AssertionError("unknown renderer accepted");}catch(java.lang.reflect.InvocationTargetException expected){check(expected.getCause() instanceof IllegalArgumentException,"actionable rejection");}
        System.out.println("PASS renderer selection");
        if(args.length>0&&args[0].equals("--runtime")) {
            Class<?> host;
            try{host=Class.forName("com.fifthtide.platform.VulkanGameHost");}catch(ClassNotFoundException missing){throw new AssertionError("The existing coordinator has no native host",missing);}
            Class.forName("com.fifthtide.render.vulkan.VulkanRuntimeFixture").getMethod("verify",java.nio.file.Path.class).invoke(null,java.nio.file.Path.of(args[1]));
        }
    }
}
