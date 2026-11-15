package com.mariana.debug;

import com.badlogic.gdx.math.Vector3;
import java.util.*;

/** Detached world-space view. Never writes player or model coordinates. */
public final class FreeCamera {
    public final Vector3 position=new Vector3(), direction=new Vector3(0,0,-1);
    private boolean enabled; private float speed=12,yaw,pitch;
    public boolean enabled(){return enabled;}
    public void enabled(boolean value,Vector3 eye,Vector3 view){if(value&&!enabled){position.set(eye);direction.set(view);pitch=(float)Math.toDegrees(Math.asin(view.y));yaw=(float)Math.toDegrees(Math.atan2(view.x,-view.z));}enabled=value;}
    public float speed(){return speed;}
    public void look(float yaw,float pitch){this.yaw=yaw;this.pitch=Math.max(-89,Math.min(89,pitch));double y=Math.toRadians(yaw),p=Math.toRadians(this.pitch);direction.set((float)(Math.sin(y)*Math.cos(p)),(float)Math.sin(p),(float)(-Math.cos(y)*Math.cos(p)));}
    public void turn(float dx,float dy){look(yaw+dx,pitch-dy);}
    public void fly(float forward,float right,float up,float seconds,boolean fast){Vector3 motion=new Vector3(direction).scl(forward).mulAdd(new Vector3(direction).crs(Vector3.Y).nor(),right).add(0,up,0);if(motion.len2()>1)motion.nor();position.mulAdd(motion,seconds*speed*(fast?4:1));}
    public Object command(String argument){
        String[] p=argument.split("\\s+");
        switch(p[0]){
            case "speed" -> {if(p.length!=2)throw new IllegalArgumentException("camera speed .1..100");speed=DeveloperCommands.number(p[1],.1f,100);}
            case "look" -> {if(p.length!=3)throw new IllegalArgumentException("camera look yaw pitch");look(DeveloperCommands.number(p[1],-3600,3600),DeveloperCommands.number(p[2],-89,89));}
            case "position","move" -> {if(p.length!=4)throw new IllegalArgumentException("camera position|move x y z");Vector3 v=new Vector3(DeveloperCommands.number(p[1],-10000,10000),DeveloperCommands.number(p[2],-10000,10000),DeveloperCommands.number(p[3],-10000,10000));if(p[0].equals("position"))position.set(v);else position.add(v);}
            default -> throw new IllegalArgumentException("camera position|move|look|speed; enable with freecam on");
        }return snapshot();
    }
    public Map<String,Object> snapshot(){return Map.of("enabled",enabled,"position",List.of(position.x,position.y,position.z),"direction",List.of(direction.x,direction.y,direction.z),"speed",speed);}
}
