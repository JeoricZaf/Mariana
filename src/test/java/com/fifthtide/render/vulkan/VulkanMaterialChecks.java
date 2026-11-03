package com.fifthtide.render.vulkan;

import static org.lwjgl.util.shaderc.Shaderc.*;

/** CPU shader compilation only; no Vulkan instance, window or driver. */
public final class VulkanMaterialChecks {
    public static void main(String[] args) {
        long compiler=shaderc_compiler_initialize(),options=shaderc_compile_options_initialize();
        if(compiler==0||options==0)throw new AssertionError("Shader compiler unavailable");
        try {
            shaderc_compile_options_set_target_env(options,shaderc_target_env_vulkan,shaderc_env_version_vulkan_1_0);
            for(boolean pbr:new boolean[]{false,true})for(boolean vertex:new boolean[]{false,true}) {
                String source=VulkanMaterials.shader(pbr,vertex),name=(pbr?"authored":"boat")+(vertex?".vert":".frag");
                long result=shaderc_compile_into_spv(compiler,source,vertex?shaderc_glsl_vertex_shader:shaderc_glsl_fragment_shader,name,"main",options);
                try {
                    if(result==0||shaderc_result_get_compilation_status(result)!=shaderc_compilation_status_success)throw new AssertionError(name+": "+(result==0?"no result":shaderc_result_get_error_message(result)));
                    if(vertex&&!source.contains("gl_Position.y=-gl_Position.y"))throw new AssertionError("Clip conversion missing");
                    if(pbr&&!vertex&&!source.contains("-dFdy(v_position)"))throw new AssertionError("Normal maps use opposite screen derivative");
                } finally {if(result!=0)shaderc_result_release(result);}
            }
            for(boolean vertex:new boolean[]{false,true}) {
                long result=shaderc_compile_into_spv(compiler,vertex?VulkanDebugOverlay.vertex():VulkanDebugOverlay.fragment(),vertex?shaderc_glsl_vertex_shader:shaderc_glsl_fragment_shader,"debug-overlay","main",options);
                try{if(result==0||shaderc_result_get_compilation_status(result)!=shaderc_compilation_status_success)throw new AssertionError(result==0?"No overlay shader":shaderc_result_get_error_message(result));}
                finally{if(result!=0)shaderc_result_release(result);}
            }
            System.out.println("PASS CPU original boat/PBR shaders=4 and native debug shaders=2 (no device/window)");
        } finally {shaderc_compile_options_release(options);shaderc_compiler_release(compiler);}
    }
}
