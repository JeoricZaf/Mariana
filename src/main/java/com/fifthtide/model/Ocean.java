package com.fifthtide.model;

import java.util.Random;

/** Seeded, bounded living populations. The line attracts these same fish, never a catch roll. */
public final class Ocean {
    private final java.util.List<Swimmer> swimmers=new java.util.ArrayList<>();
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
    void reset(long seed) {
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
        float chance = random.nextFloat();
        // Preserve the overall common/uncommon/rare odds, sharing each tier evenly.
        if (chance < .16f) return Fish.Species.SMALL;
        if (chance < .32f) return Fish.Species.SARDINE;
        if (chance < .48f) return Fish.Species.ANCHOVY;
        if (chance < .61f) return Fish.Species.MEDIUM;
        if (chance < .74f) return Fish.Species.MACKEREL;
        return chance < .87f ? Fish.Species.SNAPPER : Fish.Species.LARGE;
    }

}
