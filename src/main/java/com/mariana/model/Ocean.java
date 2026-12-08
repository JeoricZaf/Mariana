package com.mariana.model;

import java.util.Random;

/** Seeded, bounded living populations. The line attracts these same fish, never a catch roll. */
public final class Ocean {
    private static final int SCHOOL_COUNT = 6;
    private static final float FULL_TURN = (float)(Math.PI * 2);
    private static final float SWIM_SPEED = .9f;
    private static final class School {
        float radiusX, radiusZ;
        final int capacity;
        float angle, x, z, speed, targetSpeed, courseRemaining;

        School(float angle, float radiusX, float radiusZ, int capacity) {
            this.angle = angle;
            this.radiusX = radiusX;
            this.radiusZ = radiusZ;
            this.capacity = capacity;
        }

        void position() {
            x = (float)Math.cos(angle) * radiusX;
            z = (float)Math.sin(angle) * radiusZ;
            // Keep close schools outside both the hull and the outrigger clearance.
            float scale=Math.min(6f/Math.max(.001f,Math.abs(x)),8.3f/Math.max(.001f,Math.abs(z)));
            if(scale>1) {x*=scale;z*=scale;}
        }
    }
    private final School[] schools = new School[SCHOOL_COUNT];
    private int schoolPopulation;
    private final java.util.List<Swimmer> swimmers=new java.util.ArrayList<>();
    private static final Fish.Species[] ACTIVE=Fish.Species.active().toArray(Fish.Species[]::new);
    private static final int[] WEIGHTS={50,40,22,18,12,8};
    private int day=1;
    private boolean storyFish;
    private float renewalInterval;
    private float time,renewal;
    private Random movementRandom;
    private int nextId;
    public java.util.List<FishView> fish() { return swimmers.stream().map(Swimmer::view).toList(); }
    public void update(float dt) {
        if(!Float.isFinite(dt)||dt<=0||dt>3600)return;
        for (float remaining = dt; remaining > .00001f; remaining -= .1f)
            updateStep(Math.min(.1f, remaining));
    }

    private void updateStep(float dt) {
        time+=dt;renewal+=dt;
        for (School school : schools) {
            school.courseRemaining -= dt;
            if (school.courseRemaining <= 0f) chooseCourse(school);
            school.speed += (school.targetSpeed - school.speed) * Math.min(1f, dt * .8f);
            float nextAngle = (school.angle + school.speed * dt) % FULL_TURN;
            boolean clear = true;
            for (School other : schools) if (school != other) {
                float gap=(float)Math.atan2(Math.sin(nextAngle-other.angle),Math.cos(nextAngle-other.angle));
                if(Math.abs(gap)<.48f)clear=false;
            }
            if(clear)school.angle=nextAngle;
            else {
                school.targetSpeed=-Math.copySign(Math.abs(school.targetSpeed),school.speed);
                school.speed=0f;
            }
            school.position();
        }
        for(Swimmer f:swimmers) if(f.activity==FishView.Activity.SWIMMING) {
            float phase=time*.38f+f.phase;
            boolean fixedHome=f.school==null || f.species==Fish.Species.UNIDENTIFIED
                || (storyFish && day==3 && f.species==Fish.Species.TUNA);
            float homeX = fixedHome ? f.homeX : f.school.x + f.offsetX;
            float homeZ = fixedHome ? f.homeZ : f.school.z + f.offsetZ;
            float x=homeX+(float)Math.cos(phase)*.65f,z=homeZ+(float)Math.sin(phase)*.45f;
            if (!fixedHome && Math.hypot(x-f.x,z-f.z)>3f) {
                // A released fish rejoins along the outside of the hull, even after a long fight.
                float angle=(float)Math.atan2(f.z/f.school.radiusZ,f.x/f.school.radiusX);
                float radius=(float)Math.hypot(f.x/f.school.radiusX,f.z/f.school.radiusZ);
                if (radius>=.98f) {
                    float targetAngle=(float)Math.atan2(z/f.school.radiusZ,x/f.school.radiusX);
                    float turn=(float)Math.atan2(Math.sin(targetAngle-angle),Math.cos(targetAngle-angle));
                    angle+=Math.max(-.12f,Math.min(.12f,turn));
                }
                x=(float)Math.cos(angle)*f.school.radiusX;
                z=(float)Math.sin(angle)*f.school.radiusZ;
            }
            float clearance=Math.min(5.1f/Math.max(.001f,Math.abs(x)),7.5f/Math.max(.001f,Math.abs(z)));
            if(clearance>1) {x*=clearance;z*=clearance;}
            f.heading=(float)Math.toDegrees(Math.atan2(x-f.x,-(z-f.z)));
            float distance=(float)Math.hypot(x-f.x,z-f.z),step=Math.min(distance,SWIM_SPEED*dt);
            if(distance>0) {f.x+=(x-f.x)/distance*step;f.z+=(z-f.z)/distance*step;}
        }
        if (renewal >= renewalInterval && swimmers.size() < schoolPopulation) {
            renewSchool();
            renewal = 0f;
        }
    }
    private Random random;
    Ocean(long seed) { reset(seed); }
    void reset(long seed) { reset(seed,1); }
    void reset(long seed,int day) {
        reset(seed, day, null);
    }
    void reset(long seed,int day,EndlessDifficulty difficulty) {
        if(day<1||difficulty==null&&day>5)throw new IllegalArgumentException("Invalid fishing day");
        this.day=day;
        storyFish = difficulty == null;
        renewalInterval = difficulty == null ? 4f : difficulty.fishRespawnSeconds;
        random = new Random(seed);swimmers.clear();time=renewal=0;nextId=1;
        movementRandom = new Random(seed ^ 0x5C40015L);
        float angle = movementRandom.nextFloat() * FULL_TURN;
        float[] gaps = new float[SCHOOL_COUNT];
        float totalGap = 0;
        for (int group=0;group<SCHOOL_COUNT;group++) {
            gaps[group]=1f+movementRandom.nextFloat()*4f;
            totalGap+=gaps[group];
        }
        Random populationRandom = new Random(seed ^ 0x51A11F15L);
        schoolPopulation = 0;
        for (int group=0;group<SCHOOL_COUNT;group++) {
            int capacity = schoolCapacity(populationRandom);
            if (difficulty != null) capacity = Math.max(1, capacity + difficulty.fishPerSchoolAdjustment);
            School school = new School(angle,
                6.2f+movementRandom.nextFloat()*3f,8.5f+movementRandom.nextFloat()*3f,capacity);
            chooseCourse(school);
            school.speed=school.targetSpeed;
            school.position();
            schools[group]=school;
            schoolPopulation += school.capacity;
            Fish.Species species = nextSpecies();
            for (int slot = 0; slot < school.capacity; slot++) {
                if(storyFish && slot==0 && day==3 && group==1)
                    swimmers.add(new Swimmer(nextId++, storyCatch(day), 8.6f, .4f, random.nextFloat()*FULL_TURN, school, slot));
                else if(storyFish && slot==0 && day==4 && group==0)
                    swimmers.add(new Swimmer(nextId++, storyCatch(day), -8.6f, .4f, random.nextFloat()*FULL_TURN, school, slot));
                else spawn(school, slot, species);
            }
            angle+=.50f+(FULL_TURN-SCHOOL_COUNT*.50f)*gaps[group]/totalGap;
        }
        random=new Random(seed);
    }

    private static int schoolCapacity(Random populationRandom) {
        int draw = populationRandom.nextInt(100);
        if (draw < 40) return 1;
        if (draw < 80) return 2;
        if (draw < 95) return 3;
        return 4;
    }

    private void chooseCourse(School school) {
        school.targetSpeed=(movementRandom.nextBoolean()?1:-1)*(.024f+movementRandom.nextFloat()*.014f);
        school.courseRemaining=24f+movementRandom.nextFloat()*18f;
    }

    private void renewSchool() {
        for (int offset = 0; offset < schools.length; offset++) {
            School school = schools[(nextId + offset) % schools.length];
            boolean[] occupied = new boolean[school.capacity];
            int count = 0;
            for (Swimmer fish : swimmers) {
                if (fish.school == school) {
                    occupied[fish.slot] = true;
                    count++;
                }
            }
            if (count == school.capacity) continue;
            if (count==0) relocate(school);
            Fish.Species species = nextSpecies();
            for (int slot = 0; slot < occupied.length; slot++) {
                if (!occupied[slot]) {
                    spawn(school, slot, species);
                    return;
                }
            }
        }
    }

    private void relocate(School school) {
        float oldAngle=school.angle,oldX=school.x,oldZ=school.z;
        float oldRadiusX=school.radiusX,oldRadiusZ=school.radiusZ;
        for(int attempt=0;attempt<40;attempt++) {
            school.angle=movementRandom.nextFloat()*FULL_TURN;
            school.radiusX=6.2f+movementRandom.nextFloat()*3f;
            school.radiusZ=8.5f+movementRandom.nextFloat()*3f;
            school.position();
            boolean clear=Math.hypot(school.x-oldX,school.z-oldZ)>4f;
            for(School other:schools)if(other!=school) {
                float gap=(float)Math.atan2(Math.sin(school.angle-other.angle),Math.cos(school.angle-other.angle));
                if(Math.abs(gap)<.48f||Math.hypot(school.x-other.x,school.z-other.z)<2.5f)clear=false;
            }
            if(clear) {chooseCourse(school);return;}
        }
        school.angle=oldAngle;school.radiusX=oldRadiusX;school.radiusZ=oldRadiusZ;school.position();
    }

    private void spawn(School school, int slot, Fish.Species species) {
        float x = school.x + (slot % 3 - 1) * .42f + (random.nextFloat()-.5f)*.3f;
        float z = school.z + (slot / 3 - 1) * .40f + (random.nextFloat()-.5f)*.3f;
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
            if(f.species==Fish.Species.UNIDENTIFIED&&d<1.21f)return f;
            if(d<best) {best=d;nearest=f;}
        }
        return nearest;
    }
    void remove(int id) {swimmers.removeIf(f->f.id==id);}
    static final class Swimmer {
        final int id;final Fish.Species species;final float homeX,homeZ,phase;
        private final School school;
        private final int slot;
        private final float offsetX, offsetZ;
        float x,z,heading;
        FishView.Activity activity=FishView.Activity.SWIMMING;
        Swimmer(int id,Fish.Species species,float x,float z,float phase,School school,int slot) {
            this.id=id;this.species=species;homeX=this.x=x;homeZ=this.z=z;this.phase=phase;
            this.school=school;this.slot=slot;
            offsetX=school==null?0f:x-school.x;offsetZ=school==null?0f:z-school.z;
        }
        FishView view() {return new FishView(id,species,x,z,heading,activity);}
    }

    /** Story days open species in order: Day 1 two, Day 2 four, Day 3 five, Day 4 on all six. */
    private static int storySpecies(int day) { return day==1?2:day==2?4:day==3?5:ACTIVE.length; }

    /** Spawn weight of each species a story day's ocean can hold, in spawn order. */
    static java.util.Map<Fish.Species,Integer> storySpeciesWeights(int day) {
        var weights=new java.util.LinkedHashMap<Fish.Species,Integer>();
        for(int i=0;i<storySpecies(day);i++)weights.put(ACTIVE[i],WEIGHTS[i]);
        return java.util.Collections.unmodifiableMap(weights);
    }

    /** The one placed story fish a story day's ocean holds (see reset), or null. */
    static Fish.Species storyCatch(int day) {
        return day==3?Fish.Species.TUNA:day==4?Fish.Species.UNIDENTIFIED:null;
    }

    Fish.Species nextSpecies() {
        int available=storyFish&&day<=3?storySpecies(day):ACTIVE.length;
        int total=0;
        for(int i=0;i<available;i++)total+=WEIGHTS[i];
        int draw=random.nextInt(total);
        for(int i=0;i<available;i++)if((draw-=WEIGHTS[i])<0)return ACTIVE[i];
        throw new AssertionError("Species weights");
    }

}
