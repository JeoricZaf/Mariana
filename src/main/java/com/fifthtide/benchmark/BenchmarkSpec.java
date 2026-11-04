package com.fifthtide.benchmark;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.fifthtide.model.GameSettings;
import com.fifthtide.render.SceneState;
import java.nio.file.Path;
import java.util.*;

/** Shared, API-independent presentation workload. No campaign or personal settings are loaded. */
public final class BenchmarkSpec {
    public static final int VERSION=2, FIXTURE_VERSION=2;
    public static final float CAMERA_NEAR=.08f, CAMERA_FAR=650f, CAMERA_FOV=75f;
    public static final long SEED=72831;
    public static final float STEP=1/60f;
    private final List<com.fifthtide.model.FishView> fish=List.copyOf(new com.fifthtide.model.GameSession(SEED).fish());
    public Path output;
    public String scenario="calm",quality="high",stage="render";
    public int width=1280,height=720,frames=0;
    public double warmup=10,seconds=30;
    public boolean vsync=false,instrument=true,capture=false;
    public static BenchmarkSpec parse(String[] args) {
        var s=new BenchmarkSpec();var seen=new HashSet<String>();
        if(args.length%2!=0)throw new IllegalArgumentException("Every option requires a value");
        for(int i=0;i<args.length;i+=2) {
            String k=args[i],v=args[i+1];if(!seen.add(k))throw new IllegalArgumentException("Duplicate "+k);
            switch(k) {
                case "--output"->s.output=Path.of(v).toAbsolutePath();
                case "--scenario"->s.scenario=choice(v,"calm","storm","coast","flood","fishing","composite");
                case "--quality"->s.quality=choice(v,"low","high");
                case "--stage"->s.stage=choice(v,"init","render");
                case "--width"->s.width=Integer.parseInt(v);
                case "--height"->s.height=Integer.parseInt(v);
                case "--frames"->s.frames=Integer.parseInt(v);
                case "--warmup"->s.warmup=Double.parseDouble(v);
                case "--seconds"->s.seconds=Double.parseDouble(v);
                case "--vsync"->s.vsync=bool(v);
                case "--instrument"->s.instrument=bool(v);
                case "--capture"->s.capture=bool(v);
                default->throw new IllegalArgumentException("Unknown option "+k);
            }
        }
        if(s.output==null||s.width<64||s.height<64||s.width>3840||s.height>2160||s.frames<0||!Double.isFinite(s.warmup)||!Double.isFinite(s.seconds)||s.warmup<0||s.warmup>600||s.seconds<=0||s.seconds>600)throw new IllegalArgumentException("Invalid benchmark bounds/output");
        return s;
    }
    private static String choice(String v,String... values){if(!Arrays.asList(values).contains(v))throw new IllegalArgumentException("Unsupported value "+v);return v;}
    private static boolean bool(String v){choice(v,"true","false");return Boolean.parseBoolean(v);}
    public GameSettings settings(){return new GameSettings().preset(quality.equals("low")?0:2).with(GameSettings.Key.VSYNC,vsync?1:0).with(GameSettings.Key.FPS,0);}
    /** Fixed simulated warmup frames precede wall-duration measurement; all frames advance 1/60 s. */
    public void update(SceneState s,PerspectiveCamera c,long frame) {
        float t=frame*STEP;
        s.fish=fish;
        c.near=CAMERA_NEAR;c.far=CAMERA_FAR;c.fieldOfView=CAMERA_FOV;
        s.time=t;s.day=1;s.dayProgress=.35f;s.wind=.2f;s.rain=0;s.storm=0;s.flood=0;s.fogAmount=0;
        s.equippedTool="ROD";s.bailing=false;s.fishing=false;s.reeling=false;s.fishOnLine=false;s.charging=false;s.lineTension=0;s.castCharge=0;s.workAmount=0;
        s.leaks.clear();s.sharks.clear();s.cinematic=false;s.steadyCamera=false;
        c.position.set((float)Math.sin(t*.21)*.12f,2.15f,1.4f);
        c.up.set(0,1,0);c.direction.set((float)Math.sin(t*.17)*.35f,-.17f,-1).nor();
        switch(scenario) {
            case "storm"->{s.rain=1;s.storm=1;s.wind=1;s.fogAmount=.65f;}
            case "coast"->{s.cinematic=true;s.storm=.6f;s.wind=.7f;c.position.set(-70+(float)Math.sin(t*.13)*4,4,-140);c.lookAt(-122,1,-184);}
            case "flood"->{s.flood=.65f;s.equippedTool="BUCKET";s.bailing=true;s.workAmount=.8f;s.leaks.add(new SceneState.LeakVisual(-.7f,0,.9f));c.direction.set(-.25f,-.85f,-1).nor();}
            case "fishing"->hookFish(s,t);
            case "composite"->{s.rain=1;s.storm=1;s.wind=1;s.fogAmount=.65f;s.flood=.65f;s.equippedTool="BUCKET";s.bailing=true;s.workAmount=.8f;s.leaks.add(new SceneState.LeakVisual(-.7f,0,.9f));s.sharks.add(new SceneState.SharkVisual(4,-5,.5f,10));hookFish(s,t);c.direction.set((float)Math.sin(t*.17)*.5f,-.35f,-1).nor();}
        }
        s.playerX=c.position.x;s.playerZ=c.position.z;c.update();
    }
    private void hookFish(SceneState s,float t) {
        s.fishing=true;s.fishOnLine=true;s.reeling=true;s.lineTension=.6f+.2f*(float)Math.sin(t*2);s.baitX=-3;s.baitZ=-8;s.reelKick=.4f+.2f*(float)Math.sin(t*5);
        var hooked=fish.get(0);var snapshot=new ArrayList<>(fish);snapshot.set(0,new com.fifthtide.model.FishView(hooked.id(),hooked.species(),s.baitX,s.baitZ,hooked.heading(),com.fifthtide.model.FishView.Activity.HOOKED));s.fish=List.copyOf(snapshot);
    }
    public static void main(String[] args) {
        var spec=parse(new String[]{"--output","build/spec-check","--scenario","composite"});
        var state=new SceneState();
        com.badlogic.gdx.utils.GdxNativesLoader.load();
        if(spec.settings().get(GameSettings.Key.MSAA)!=4||spec.vsync||state.day!=1)throw new AssertionError("defaults");
        for(String scenario:new String[]{"calm","storm","coast","flood","fishing","composite"}) {
            spec.scenario=scenario;var a=new SceneState();var b=new SceneState();var ca=new PerspectiveCamera(75,1280,720);var cb=new PerspectiveCamera(75,1280,720);
            spec.update(a,ca,123);spec.update(b,cb,123);
            if(ca.near!=CAMERA_NEAR||ca.far!=CAMERA_FAR||ca.fieldOfView!=CAMERA_FOV)throw new AssertionError("camera "+scenario);
            long hooked=a.fish.stream().filter(f->f.activity()==com.fifthtide.model.FishView.Activity.HOOKED).count();boolean fishing=scenario.equals("fishing")||scenario.equals("composite");
            if(hooked!=(fishing?1:0)||a.fishOnLine!=fishing||(fishing&&(a.fish.get(0).x()!=a.baitX||a.fish.get(0).z()!=a.baitZ||a.lineTension<=0)))throw new AssertionError("fishing fixture "+scenario);
            if(a.time!=b.time||a.flood!=b.flood||a.rain!=b.rain||!ca.position.equals(cb.position)||!ca.direction.equals(cb.direction)||a.leaks.size()!=b.leaks.size()||a.fish.size()!=24||!a.fish.equals(b.fish))throw new AssertionError("nondeterministic/population "+scenario);
        }
        for(String[] bad:new String[][]{{"--output","x","--seconds","NaN"},{"--output","x","--instrument","yes"},{"--output","x","--scenario","unknown"}}) {
            try{parse(bad);throw new AssertionError("accepted invalid options");}catch(IllegalArgumentException expected){}
        }
        System.out.println("PASS benchmark spec bounds/defaults (no physical GPU)");
    }
}
