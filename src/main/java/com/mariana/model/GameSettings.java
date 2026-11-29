package com.mariana.model;

import java.util.*;

/** Immutable preferences, deliberately independent of graphics and campaign saves. */
public final class GameSettings {
    public enum Key {
        FULLSCREEN("Display mode",0,"Windowed","Fullscreen"),
        VSYNC("VSync",1,"Off","On"), FPS("Frame limit",60,0,30,60,90,120,144,240),
        MSAA("Anti-aliasing *",4,0,2,4,8), SCALE("World render scale",100,50,67,75,100),
        FSR("AMD FSR 1",0,"Off","Ultra Quality","Quality","Balanced","Performance"),
        PIXEL_FILTER("Pixel filter",0,"Off","Fine","Medium","Coarse","Bold"),
        AMBIENT_OCCLUSION("Ambient occlusion",2,"Off","Low","High"),
        SHADOWS("Sun shadows",3,"Off","Low","Medium","High"),
        ANISOTROPY("Anisotropy",4,1,2,4,8,16), TEXTURES("Texture quality *",2,"Quarter","Half","Full"),
        WATER("Ocean mesh density",1,"Low","Normal","High"),
        LOD_DISTANCE("LOD distance",100,50,75,100,150),
        REFLECTIONS("Water reflections",2,"Sky only","Low","High"),
        CAUSTICS("Water caustics",2,"Off","Low","High"), FLUID("Fluid detail",2,"Low","Medium","High"),
        WEATHER("Weather detail",2,"Low","Medium","High"), EFFECTS("Decorative water effects",2,"Low","Medium","High"),
        MASTER("Master volume",100,0,10,20,30,40,50,60,70,80,90,100),
        MUTE("Mute",0,"Off","On"),
        SOUND("Effects volume",100,0,10,20,30,40,50,60,70,80,90,100),
        AMBIENCE("Ambience volume",100,0,10,20,30,40,50,60,70,80,90,100),
        SENSITIVITY("Mouse sensitivity",13,4,6,8,10,13,16,19,24,30),
        INVERT("Invert vertical look",0,"Off","On"), STEADY("Steady camera",0,"Off","On"),
        FOV("Field of view",75,60,65,70,75,80,85,90,95,100),
        FLASHING("Reduced flashing",0,"Off","On"), UI_SCALE("Text scale",100,100,110,120),
        TOGGLE_WORK("Bail / patch / crate input",0,"Hold","Toggle"),
        // Retained in settings files for compatibility. Wave bracing uses held input.
        TOGGLE_BRACE("Wave brace input",0,"Hold","Toggle");
        public final String label;
        public final int defaultValue;
        private final int[] choices;
        private final String[] names;
        Key(String label,int initial,int... choices) { this.label=label;defaultValue=initial;this.choices=choices;names=null; }
        Key(String label,int initial,String... names) { this.label=label;defaultValue=initial;this.names=names;choices=new int[names.length];for(int i=0;i<names.length;i++)choices[i]=i; }
        public int[] choices(){return choices.clone();}
        public boolean accepts(int v){return Arrays.stream(choices).anyMatch(c->c==v);}
        public String display(int v){return names==null?(v==0&&this==FPS?"Unlimited":v+((this==SCALE||this==LOD_DISTANCE||this==UI_SCALE||this==MASTER||this==SOUND||this==AMBIENCE)?"%":this==MSAA||this==ANISOTROPY?"x":"")):names[v];}
    }
    /** Negative bindings encode mouse buttons as -1-button. Escape/navigation are reserved. */
    public enum Action {
        FORWARD("Forward",51), BACKWARD("Backward",47), LEFT("Port / left",29), RIGHT("Starboard / right",32),
        USE("Cast / reel / tool",-1), INTERACT("Interact / brace / alternate tool",33),
        REEL("Put line away",45), JUMP("Jump",62), SPRINT("Walk faster",59), FALL("Fast fall",129),
        ROD("Equip rod",8), BUCKET("Equip bucket",9), HAMMER("Equip hammer",10), SPEAR("Equip spear",11),
        STEADY("Steady camera shortcut",50), FULLSCREEN("Fullscreen shortcut",141),
        HELP("Help / settings shortcut",131), CAPTURE("Screenshot",142);
        public final String label;public final int initial;
        Action(String label,int initial){this.label=label;this.initial=initial;}
    }
    public record Display(boolean fullscreen,int width,int height,int monitor,int hz,int windowWidth,int windowHeight) {
        public Display(boolean fullscreen,int width,int height,int monitor,int hz){this(fullscreen,width,height,monitor,hz,fullscreen?1440:width,fullscreen?810:height);}
        public Display {windowWidth=Math.max(960,Math.min(16384,windowWidth));windowHeight=Math.max(540,Math.min(16384,windowHeight));width=Math.max(960,Math.min(16384,width));height=Math.max(540,Math.min(16384,height));monitor=Math.max(0,Math.min(32,monitor));hz=Math.max(0,Math.min(1000,hz));}
    }
    public enum FsrPreset {
        OFF(1), ULTRA_QUALITY(1.3), QUALITY(1.5), BALANCED(1.7), PERFORMANCE(2);
        public final double divisor;
        FsrPreset(double divisor){this.divisor=divisor;}
        public int pixels(int output){return Math.max(1,(int)Math.floor(Math.max(1,output)/divisor));}
    }
    private static final Set<Key> GRAPHICS=EnumSet.of(Key.MSAA,Key.SCALE,Key.FSR,Key.AMBIENT_OCCLUSION,Key.SHADOWS,Key.ANISOTROPY,Key.TEXTURES,Key.WATER,Key.LOD_DISTANCE,Key.REFLECTIONS,Key.CAUSTICS,Key.FLUID,Key.WEATHER,Key.EFFECTS);
    private final EnumMap<Key,Integer> values;
    private final EnumMap<Action,Integer> bindings;
    private final Display display;
    public GameSettings(){values=new EnumMap<>(Key.class);for(Key k:Key.values())values.put(k,k.defaultValue);bindings=new EnumMap<>(Action.class);for(Action a:Action.values())bindings.put(a,a.initial);display=new Display(false,1440,810,0,0);}
    private GameSettings(EnumMap<Key,Integer> v,EnumMap<Action,Integer> b,Display d){values=v;bindings=b;display=d;}
    public int get(Key k){return values.get(k);} public boolean on(Key k){return get(k)!=0;} public int binding(Action a){return bindings.get(a);} public Display display(){return display;}
    public boolean hasBinding(int code){return bindings.containsValue(code);}
    public float lodDistanceScale(){return get(Key.LOD_DISTANCE)/100f;}
    public FsrPreset fsrPreset(){return FsrPreset.values()[get(Key.FSR)];}
    /** Integer output pixels per world pixel; zero keeps the normal scaling path. */
    public boolean boldPixels(){return get(Key.PIXEL_FILTER)==4;}
    public int pixelScale(){return switch(get(Key.PIXEL_FILTER)){case 1->2;case 2->4;case 3->6;case 4->8;default->0;};}
    /** Pixelation owns the world resolution; otherwise FSR takes precedence over world scale. */
    public int worldPixels(int output){int scale=pixelScale();return scale>0?1+(Math.max(1,output)-1)/scale:on(Key.FSR)?fsrPreset().pixels(output):Math.max(1,Math.max(1,output)*get(Key.SCALE)/100);}
    public GameSettings with(Key k,int v){if(!k.accepts(v))throw new IllegalArgumentException("Unsupported "+k.label);if(k==Key.FULLSCREEN)return withDisplay(new Display(v!=0,v==0?display.windowWidth:display.width,v==0?display.windowHeight:display.height,display.monitor,display.hz));var m=new EnumMap<>(values);m.put(k,v);return new GameSettings(m,new EnumMap<>(bindings),k==Key.FULLSCREEN?new Display(v!=0,display.width,display.height,display.monitor,display.hz):display);}
    public GameSettings withDisplay(Display d){if(d.fullscreen)d=new Display(true,d.width,d.height,d.monitor,d.hz,display.windowWidth,display.windowHeight);var m=new EnumMap<>(values);m.put(Key.FULLSCREEN,d.fullscreen?1:0);return new GameSettings(m,new EnumMap<>(bindings),d);}
    public static boolean bindable(int code){return code>=-5&&code<=255&&code!=0&&code!=66&&code!=61&&code!=111&&code!=19&&code!=20&&code!=21&&code!=22&&!(code>=132&&code<=140);}
    public GameSettings bind(Action a,int code){if(!bindable(code))throw new IllegalArgumentException("That key is reserved for menu navigation or diagnostics.");for(Action other:Action.values())if(other!=a&&binding(other)==code)throw new IllegalArgumentException("Already assigned to "+other.label);var b=new EnumMap<>(bindings);b.put(a,code);return new GameSettings(new EnumMap<>(values),b,display);}
    public GameSettings resetBindings(){var b=new EnumMap<Action,Integer>(Action.class);for(Action a:Action.values())b.put(a,a.initial);return new GameSettings(new EnumMap<>(values),b,display);}
    public GameSettings preset(int tier){GameSettings s=this;for(Key k:GRAPHICS){int v=switch(k){case MSAA->tier==0?0:4;case SCALE->tier==0?67:100;case FSR->0;case ANISOTROPY->tier==0?1:4;case TEXTURES->tier==0?1:2;case WATER->tier==0?0:1;case LOD_DISTANCE->tier==0?50:tier==1?75:100;case SHADOWS->tier+1;default->tier;};s=s.with(k,v);}return s;}
    public String preset(){for(int tier=0;tier<3;tier++){GameSettings p=new GameSettings().preset(tier);boolean same=true;for(Key k:GRAPHICS)same&=get(k)==p.get(k);if(same)return new String[]{"Low","Medium","High"}[tier];}return "Custom";}
    public float gain(boolean ambience,boolean forcedMute){return forcedMute||on(Key.MUTE)?0:get(Key.MASTER)*get(ambience?Key.AMBIENCE:Key.SOUND)/10000f;}
    public Properties properties(){Properties p=new Properties();p.setProperty("version","1");for(Key k:Key.values())p.setProperty(k.name(),""+get(k));for(Action a:Action.values())p.setProperty("binding."+a.name(),""+binding(a));p.setProperty("width",""+display.width);p.setProperty("height",""+display.height);p.setProperty("monitor",""+display.monitor);p.setProperty("hz",""+display.hz);p.setProperty("windowWidth",""+display.windowWidth);p.setProperty("windowHeight",""+display.windowHeight);return p;}
    private static int number(Properties p,String key,int fallback){try{return Integer.parseInt(p.getProperty(key));}catch(Exception e){return fallback;}}
    public static GameSettings from(Properties p){GameSettings s=new GameSettings();for(Key k:Key.values()){int v=number(p,k.name(),k.defaultValue);if(k.accepts(v))s=s.with(k,v);}// Files from before shadows existed keep their tier: AO tracks the preset (Off/Low/High -> Low/Medium/High).
        if(!Key.SHADOWS.accepts(number(p,Key.SHADOWS.name(),-1)))s=s.with(Key.SHADOWS,s.get(Key.AMBIENT_OCCLUSION)+1);
        if(!p.containsKey("WATER")&&p.containsKey("waterDetail")){s=s.with(Key.WATER,switch(p.getProperty("waterDetail").toLowerCase(Locale.ROOT)){case "low"->0;case "high"->2;default->1;});}s=new GameSettings(s.values,s.bindings,new Display(s.on(Key.FULLSCREEN),number(p,"width",1440),number(p,"height",810),number(p,"monitor",0),number(p,"hz",0),number(p,"windowWidth",1440),number(p,"windowHeight",810)));var bindings=new EnumMap<Action,Integer>(Action.class);var used=new HashSet<Integer>();boolean valid=true;for(Action a:Action.values()){int code=number(p,"binding."+a.name(),a.initial);valid&=bindable(code)&&used.add(code);bindings.put(a,code);}if(valid)s=new GameSettings(s.values,bindings,s.display);return s;}
    @Override public boolean equals(Object o){return o instanceof GameSettings s&&values.equals(s.values)&&bindings.equals(s.bindings)&&display.equals(s.display);}
    @Override public int hashCode(){return Objects.hash(values,bindings,display);}
}
