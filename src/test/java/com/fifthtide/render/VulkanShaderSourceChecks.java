package com.fifthtide.render;

import com.fifthtide.render.vulkan.VulkanModel;
import static org.lwjgl.util.shaderc.Shaderc.*;

/** Shader compiler only: no Vulkan loader/device, window, queue or physical GPU. */
public final class VulkanShaderSourceChecks {
    public static void main(String[] args) {
        long compiler=shaderc_compiler_initialize(),options=shaderc_compile_options_initialize();
        if(compiler==0||options==0)throw new AssertionError("shaderc unavailable");
        try {
            shaderc_compile_options_set_target_env(options,shaderc_target_env_vulkan,shaderc_env_version_vulkan_1_0);
            for(String source:new String[]{VulkanOcean.shaderSource(),VulkanWake.shaderSource()}) {
                if(source.contains("\r\n")||!source.contains("layout(push_constant)"))throw new AssertionError("canonical source/push block missing");
                long result=shaderc_compile_into_spv(compiler,source,shaderc_glsl_compute_shader,"production-compute.comp","main",options);
                try{if(result==0||shaderc_result_get_compilation_status(result)!=shaderc_compilation_status_success)throw new AssertionError(result==0?"no result":shaderc_result_get_error_message(result));}
                finally{if(result!=0)shaderc_result_release(result);}
            }
            System.out.println("PASS canonical production FFT/wake shader compilation (CPU only, no GPU)");
        } finally {shaderc_compile_options_release(options);shaderc_compiler_release(compiler);}
    }
}
