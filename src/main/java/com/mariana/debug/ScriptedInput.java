package com.mariana.debug;

import com.badlogic.gdx.*;
import java.lang.reflect.Proxy;
import java.util.*;

/** A closed virtual device: no polling or cursor operation is forwarded to hardware. */
public final class ScriptedInput {
    private static final Map<String,Integer> KEYS=keys();
    private final Set<Integer> held=new HashSet<>(), just=new HashSet<>(), pulse=new HashSet<>();
    private Input backend;
    private InputProcessor processor;
    private boolean active,captured;
    private int x,y,scroll;
    private double lookX,lookY,pendingX,pendingY;
    private final Input device=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(proxy,method,args)->{
        String name=method.getName();
        return switch(name) {
            case "isKeyPressed" -> active&&held.contains((int)args[0]);
            case "isKeyJustPressed" -> active&&just.contains((int)args[0]);
            case "isButtonPressed" -> active&&held.contains(-1-(int)args[0]);
            case "isButtonJustPressed" -> active&&just.contains(-1-(int)args[0]);
            case "isTouched","justTouched" -> active&&(name.equals("justTouched")?just:held).contains(-1);
            case "getX" -> x;
            case "getY" -> y;
            case "getMaxPointers" -> 1;
            case "setInputProcessor" -> {processor=(InputProcessor)args[0];yield null;}
            case "getInputProcessor" -> processor;
            case "setCursorCatched" -> {captured=(boolean)args[0];yield null;}
            case "isCursorCatched" -> captured;
            case "getNativeOrientation" -> Input.Orientation.Landscape;
            default -> {Class<?> type=method.getReturnType();if(type==boolean.class)yield false;if(type==int.class)yield 0;if(type==long.class)yield 0L;if(type==float.class)yield 0f;yield null;}
        };
    });
    public void install() {backend=Gdx.input;processor=backend.getInputProcessor();backend.setInputProcessor(null);Gdx.input=device;}
    public void close() {if(backend!=null){Gdx.input=backend;backend.setInputProcessor(processor);}}
    public boolean active() {return active;}
    public void beginFrame(boolean stepping) {
        Gdx.input=device;active=stepping;
        if(!active)return;
        lookX+=pendingX;lookY+=pendingY;pendingX=pendingY=0;
        if(processor!=null) {
            for(int key:just)if(key>=0)processor.keyDown(key);else processor.touchDown(x,y,0,-1-key);
            if(scroll!=0)processor.scrolled(0,scroll);
        }
        scroll=0;
    }
    public void endFrame() {if(!active)return;held.removeAll(pulse);pulse.clear();just.clear();active=false;}
    public void cursor(double[] cx,double[] cy) {cx[0]=lookX;cy[0]=lookY;}
    public void click(int x,int y) {this.x=x;this.y=y;queue("press","MOUSE_LEFT");}
    public static List<String> keyNames() {return List.copyOf(KEYS.keySet());}
    private static Map<String,Integer> keys() {
        Map<String,Integer> keys=new TreeMap<>();
        for(int i=1;i<256;i++){String name=Input.Keys.toString(i);if(name!=null)keys.put(name.toUpperCase(Locale.ROOT).replace(' ','_'),i);}
        keys.put("SHIFT_LEFT",Input.Keys.SHIFT_LEFT);keys.put("SHIFT_RIGHT",Input.Keys.SHIFT_RIGHT);
        keys.put("MOUSE_LEFT",-1);keys.put("MOUSE_RIGHT",-2);keys.put("MOUSE_MIDDLE",-3);keys.put("MOUSE_BACK",-4);keys.put("MOUSE_FORWARD",-5);
        return Collections.unmodifiableMap(keys);
    }
    public static int key(String name) {
        Integer code=KEYS.get(name.toUpperCase(Locale.ROOT));
        if(code==null)throw new IllegalArgumentException("Unknown key: "+name+"; use help for accepted names");
        return code;
    }
    public static void validate(String action,String argument) {
        switch(action) {
            case "press","hold","release" -> key(argument);
            case "look" -> {String[] parts=argument.trim().split("\\s+");if(parts.length!=2)throw new IllegalArgumentException("look requires dx dy in virtual pixels");for(String part:parts){double n=Double.parseDouble(part);if(!Double.isFinite(n)||Math.abs(n)>10000)throw new IllegalArgumentException("look delta must be finite, within +/-10000 pixels");}}
            case "scroll" -> {int count=Integer.parseInt(argument);if(count==0||Math.abs((long)count)>100)throw new IllegalArgumentException("scroll requires an integer -100..100 except 0");}
            case "click" -> {if(argument.isBlank()||argument.length()>192)throw new IllegalArgumentException("click requires a label of 1..192 characters");}
            default -> throw new IllegalArgumentException("Unknown virtual input action: "+action);
        }
    }
    public void queue(String action,String argument) {
        validate(action,argument);
        switch(action) {
            case "press","hold" -> {int key=key(argument);if(held.add(key))just.add(key);if(action.equals("press"))pulse.add(key);else pulse.remove(key);}
            case "release" -> {int key=key(argument);held.remove(key);just.remove(key);pulse.remove(key);}
            case "look" -> {String[] p=argument.trim().split("\\s+");pendingX+=Double.parseDouble(p[0]);pendingY+=Double.parseDouble(p[1]);}
            case "scroll" -> scroll+=Integer.parseInt(argument);
            default -> throw new IllegalArgumentException("Resolve click through the current HUD inventory");
        }
    }
}
