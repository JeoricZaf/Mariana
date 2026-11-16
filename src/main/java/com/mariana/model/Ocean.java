package com.mariana.model;

import java.util.Random;

/** Seeded, bounded living populations. The line attracts these same fish, never a catch roll. */
public final class Ocean {
    private final java.util.List<Swimmer> swimmers=new java.util.ArrayList<>();
    private static final Fish.Species[] ACTIVE=Fish.Species.active().toArray(Fish.Species[]::new);
    private static final int[] WEIGHTS={50,40,22,18,12,8};
    private int day=1;
    private float time,renewal;
    private int nextId;
    public java.util.List<FishView> fish() { return swimmers.stream().map(Swimmer::view).toList(); }
    public void update(float dt) {
        if(!Float.isFinite(dt)||dt<=0||dt>3600)return;
        time+=dt;renewal+=dt;
        for(Swimmer f:swimmers) if(f.activity==FishView.Activity.SWIMMING) {
            float phase=time*.38f+f.phase;
            float x=f.homeX+(float)Math.cos(phase)*.65f,z=f.homeZ+(float)Math.sin(phase)*.45f;
            f.heading=(float)Math.toDegrees(Math.atan2(x-f.x,-(z-f.z)));
            float distance=(float)Math.hypot(x-f.x,z-f.z),step=Math.min(distance,.9f*dt);
            if(distance>0) {f.x+=(x-f.x)/distance*step;f.z+=(z-f.z)/distance*step;}
        }
        if(renewal>=4&&swimmers.size()<24) {spawn(nextId%6,1);renewal=0;}
    }
    private Random random;
    Ocean(long seed) { reset(seed); }
    void reset(long seed) { reset(seed,1); }
    void reset(long seed,int day) {
        if(day<1||day>5)throw new IllegalArgumentException("Invalid fishing day");
        this.day=day;
        random = new Random(seed);swimmers.clear();time=renewal=0;nextId=1;
        int[] sizes={8,6,5,3,1,1};
        for(int group=0;group<sizes.length;group++)spawn(group,sizes[group]);
        random=new Random(seed);
    }
    private void spawn(int group,int count) {
        float[][] centers={{-6.8f,-1.6f},{6.8f,1.4f},{0,-8.4f},{0,8.4f},{-8.7f,3},{8.7f,-3}};
        Fish.Species species=nextSpecies();
        for(int i=0;i<count;i++) {
            float x=centers[group][0]+(i%3-1)*.42f,z=centers[group][1]+(i/3-1)*.40f;
            swimmers.add(new Swimmer(nextId++,species,x,z,random.nextFloat()*6.28f));
        }
    }
    void spawnForTesting(Fish.Species species, float playerZ) {
        if (swimmers.size() >= 30) {
            var spare = swimmers.stream().filter(f -> f.activity == FishView.Activity.SWIMMING).findFirst();
            if (spare.isEmpty()) throw new IllegalArgumentException("Fish population limit reached");
            swimmers.remove(spare.get());
        }
        swimmers.add(new Swimmer(nextId++, species, 7.1f, playerZ, random.nextFloat()*6.28f));
    }

    Swimmer find(int id) {return swimmers.stream().filter(f->f.id==id).findFirst().orElse(null);}
    Swimmer nearby(float x,float z,float radius) {
        Swimmer nearest=null;float best=radius*radius;
        for(Swimmer f:swimmers)if(f.activity==FishView.Activity.SWIMMING) {
            float d=(f.x-x)*(f.x-x)+(f.z-z)*(f.z-z);
            if(d<best) {best=d;nearest=f;}
        }
        return nearest;
    }
    void remove(int id) {swimmers.removeIf(f->f.id==id);}
    static final class Swimmer {
        final int id;final Fish.Species species;final float homeX,homeZ,phase;
        float x,z,heading;
        FishView.Activity activity=FishView.Activity.SWIMMING;
        Swimmer(int id,Fish.Species species,float x,float z,float phase) {
            this.id=id;this.species=species;homeX=this.x=x;homeZ=this.z=z;this.phase=phase;
        }
        FishView view() {return new FishView(id,species,x,z,heading,activity);}
    }

    Fish.Species nextSpecies() {
        int available=day==1?2:day==2?4:day==3?5:6;
        int total=0;
        for(int i=0;i<available;i++)total+=WEIGHTS[i];
        int draw=random.nextInt(total);
        for(int i=0;i<available;i++)if((draw-=WEIGHTS[i])<0)return ACTIVE[i];
        throw new AssertionError("Species weights");
    }

}
