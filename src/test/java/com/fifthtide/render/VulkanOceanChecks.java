package com.fifthtide.render;

import com.fifthtide.render.vulkan.VulkanContext;
import java.nio.file.*;

/** Real native compute against the same upstream golden data used by OceanGpuChecks. */
public final class VulkanOceanChecks {
    public static void main(String[] args)throws Exception {
        try(VulkanContext context=new VulkanContext(320,240,false);
            VulkanOcean ocean=new VulkanOcean(context)) {
            context.immediate(cmd->ocean.record(cmd,2,1/60f,1/3f));
            float[][] fields=ocean.readFields();double error=0;int samples=0;
            for(String row:Files.readAllLines(Path.of("src/test/resources/tidewater-spectrum.txt"))) {
                if(row.startsWith("#")||row.isBlank())continue;
                String[] p=row.split(" ");int c=Integer.parseInt(p[0]),x=Integer.parseInt(p[1]),z=Integer.parseInt(p[2]);
                int index=((c*256+z)*256+x)*4;
                for(int component=0;component<8;component++) {
                    if(component==3)continue;
                    float actual=fields[component/4][index+(component&3)];
                    if(!Float.isFinite(actual))throw new AssertionError("Nonfinite native FFT output");
                    error=Math.max(error,Math.abs(actual-Float.parseFloat(p[component+3])));samples++;
                }
            }
            if(error>.003)throw new AssertionError("Native FFT discrepancy="+error);
            float[] before=fields[0].clone();
            for(int i=0;i<16;i++){final int frame=i;context.immediate(cmd->ocean.record(cmd,3+frame/60f,1/60f,frame/15f));}
            fields=ocean.readFields();float foam=0;boolean moved=false;
            for(int i=0;i<fields[0].length;i++) {
                if(!Float.isFinite(fields[0][i])||!Float.isFinite(fields[1][i]))throw new AssertionError("Nonfinite weather transition");
                if((i&3)==3)foam=Math.max(foam,fields[0][i]);else if(Math.abs(fields[0][i]-before[i])>.001f)moved=true;
            }
            if(!moved||foam<=0)throw new AssertionError("Native ocean motion/whitecaps missing");
            if(context.validationErrors!=0)throw new AssertionError(context.validationMessages.toString());
            System.out.println("PASS native Vulkan FFT device="+context.deviceName+" samples="+samples+" maxError="+error+" foam="+foam+" validationAvailable="+context.validationEnabled);
        }
    }
}
