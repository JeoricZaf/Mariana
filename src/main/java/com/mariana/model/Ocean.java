package com.mariana.model;

import java.util.Random;

/** Seeded, bounded living populations. The line attracts these same fish, never a catch roll. */
public final class Ocean {
    private record School(float x, float z, int capacity) { }
    private static final School[] SCHOOLS = {
        new School(-6.8f, -1.6f, 4), new School(6.8f, 1.4f, 4),
        new School(0, -8.4f, 4), new School(0, 8.4f, 3),
        new School(-8.7f, 3, 2), new School(8.7f, -3, 2)
    };
    private static final int MIN_SCHOOL_SIZE = 2;
    private static final int SCHOOL_POPULATION = java.util.Arrays.stream(SCHOOLS).mapToInt(School::capacity).sum();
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
        if (renewal >= 4f && swimmers.size() < SCHOOL_POPULATION) {
            renewSchool();
            renewal = 0f;
        }
    }
    private Random random;
    Ocean(long seed) { reset(seed); }
    void reset(long seed) { reset(seed,1); }
    void reset(long seed,int day) {
        if(day<1||day>5)throw new IllegalArgumentException("Invalid fishing day");
        this.day=day;
        random = new Random(seed);swimmers.clear();time=renewal=0;nextId=1;
        for (School school : SCHOOLS) {
            Fish.Species species = nextSpecies();
            for (int slot = 0; slot < school.capacity(); slot++) {
                // Keep the story fish apart from the school so a cast can target it.
                if (slot == 0 && day == 3 && school == SCHOOLS[1])
                    spawnAt(school, slot, Fish.Species.TUNA, 8.6f, .4f);
                else if (slot == 0 && day == 4 && school == SCHOOLS[0])
                    spawnAt(school, slot, Fish.Species.UNIDENTIFIED, -8.6f, .4f);
                else spawn(school, slot, species);
            }
        }
        random=new Random(seed);
    }

    private void renewSchool() {
        for (int offset = 0; offset < SCHOOLS.length; offset++) {
            School school = SCHOOLS[(nextId + offset) % SCHOOLS.length];
            boolean[] occupied = new boolean[school.capacity()];
            int count = 0;
            for (Swimmer fish : swimmers) {
                if (fish.school == school) {
                    occupied[fish.slot] = true;
                    count++;
                }
            }
            if (count == school.capacity()) continue;
            Fish.Species species = nextSpecies();
            int replacements = Math.max(1, MIN_SCHOOL_SIZE - count);
            for (int slot = 0; slot < occupied.length && replacements > 0; slot++) {
                if (!occupied[slot]) {
                    spawn(school, slot, species);
                    replacements--;
                }
            }
            return;
        }
    }

    private void spawn(School school, int slot, Fish.Species species) {
        float x = school.x() + (slot % 3 - 1) * .42f;
        float z = school.z() + (slot / 3 - 1) * .40f;
        spawnAt(school, slot, species, x, z);
    }

    private void spawnAt(School school, int slot, Fish.Species species, float x, float z) {
        swimmers.add(new Swimmer(nextId++, species, x, z, random.nextFloat() * 6.28f, school, slot));
    }
    void spawnForTesting(Fish.Species species, float playerZ) {
        if (swimmers.size() >= 30) {
            var spare = swimmers.stream().filter(f -> f.activity == FishView.Activity.SWIMMING).findFirst();
            if (spare.isEmpty()) throw new IllegalArgumentException("Fish population limit reached");
            swimmers.remove(spare.get());
        }
        swimmers.add(new Swimmer(nextId++, species, 7.1f, playerZ, random.nextFloat()*6.28f, null, -1));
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
        private final School school;
        private final int slot;
        float x,z,heading;
        FishView.Activity activity=FishView.Activity.SWIMMING;
        Swimmer(int id,Fish.Species species,float x,float z,float phase,School school,int slot) {
            this.id=id;this.species=species;homeX=this.x=x;homeZ=this.z=z;this.phase=phase;
            this.school=school;this.slot=slot;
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
