package gregtech.bee;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * What goes on in a bumbliary: a princess meets a drone, lives as a queen, stings and works, and leaves her children behind.
 *
 * <p>Knows nothing about Minecraft. All random numbers are drawn in the order of the original.
 *
 * @param <S> stacks of bees and combs. They are never changed, only replaced
 */
public final class HiveProcess<S> {
    /** How to read and make stacks. */
    public interface Stacks<S> {
        boolean isEmpty(S stack);

        S empty();

        int count(S stack);

        S withCount(S stack, int count);

        /** Null for everything that is no bumblebee. */
        @Nullable BeeKind kind(S stack);

        /** Only asked for bumblebees. */
        BeeStage stage(S stack);

        S withStage(S stack, BeeStage stage);

        @Nullable Genes genes(S stack);

        S withGenes(S stack, Genes genes);

        S bee(BeeKind kind, BeeStage stage, Genes genes);

        S comb(Comb comb);

        /** Whether both are the same, and together no more than a slot can hold. */
        boolean fitTogether(S present, S added);
    }

    public interface Slots<S> {
        S get(int slot);

        void set(int slot, S stack);
    }

    /** The world around it. */
    public interface Surroundings {
        /** Whether rain would fall on any side but the lower one. */
        boolean seesSky();

        long temperature();

        float humidity();

        boolean isRaining();

        boolean isThundering();

        boolean isDay();

        /** Looks for what a family needs. */
        boolean finds(BeeFamily family, int range, Random random);

        /** Stings everybody within reach. */
        void sting(BeeKind queen);
    }

    /** How long a princess looks for a drone, and how long a queen has to be gone before the next one. */
    public static final int REST = 1200;
    private static final int NEXT_TRY = 600;
    private static final int LOOK_AROUND = 1200;
    private static final int STING_INTERVAL = 300;
    private static final int WORK_INTERVAL = 1200;

    private final HiveLayout layout;
    private final Stacks<S> stacks;
    private final Slots<S> slots;
    private List<S> offspring = List.of();
    private long life;
    private long rest;
    private boolean hasEnded;
    private boolean seesSky;
    private long temperature = 293;
    private float humidity = 1;

    public HiveProcess(HiveLayout layout, Stacks<S> stacks, Slots<S> slots) {
        this.layout = layout;
        this.stacks = stacks;
        this.slots = slots;
    }

    /** Ticks that the queen has left, or 0 if there is none. */
    public long life() {
        return life;
    }

    /** Ticks until a princess looks for a drone. */
    public long rest() {
        return rest;
    }

    /** The children of the queen, who hatch when she dies. */
    public List<S> offspring() {
        return offspring;
    }

    /** Whether a queen died in the last tick. */
    public boolean hasEnded() {
        return hasEnded;
    }

    public long temperature() {
        return temperature;
    }

    public float humidity() {
        return humidity;
    }

    public void restore(long life, long rest, List<S> offspring) {
        this.life = life;
        this.rest = rest;
        this.offspring = List.copyOf(offspring);
    }

    /** Somebody looked inside. */
    public void disturb() {
        rest = layout.disturbance();
    }

    public boolean hasQueen() {
        return isStage(slots.get(layout.royal()), BeeStage.QUEEN);
    }

    /** Has to be called before the first tick. Once it has seen the sky it never forgets that, until it is loaded again. */
    public void lookAround(Surroundings surroundings) {
        seesSky |= surroundings.seesSky();
        temperature = surroundings.temperature();
        humidity = surroundings.humidity();
    }

    public void tick(long time, Surroundings surroundings, Random random) {
        hasEnded = false;
        if (time % LOOK_AROUND == 0) lookAround(surroundings);
        S royal = slots.get(layout.royal());
        if (stacks.isEmpty(royal) || stacks.kind(royal) == null) {
            leaveAlone();
            forgetChildren();
            return;
        }
        Genes genes = genesAt(layout.royal(), random);
        royal = slots.get(layout.royal());
        if (life > 0 && isStage(royal, BeeStage.QUEEN)) {
            leaveAlone();
            reign(royal, genes, surroundings, random);
            return;
        }
        forgetChildren();
        if (!isStage(royal, BeeStage.PRINCESS)) {
            leaveAlone();
        } else if (--rest <= 0) {
            rest = NEXT_TRY;
            int drone = findDrone(stacks.kind(royal));
            if (drone >= 0) marry(royal, genes, drone, random);
        }
    }

    private void leaveAlone() {
        if (!layout.keepsRest() || rest < REST) rest = REST;
    }

    private void forgetChildren() {
        life = 0;
        offspring = List.of();
    }

    // The queen

    private void reign(S queen, Genes genes, Surroundings surroundings, Random random) {
        if (!endures(genes)) {
            slots.set(layout.royal(), stacks.empty());
            bury(killed(queen));
            return;
        }
        if (--life <= 0) {
            succeed(queen, random);
            return;
        }
        BeeKind kind = stacks.kind(queen);
        if (life % STING_INTERVAL == STING_INTERVAL / 2 && random.nextInt(Genes.CERTAIN) < genes.aggressiveness()) surroundings.sting(kind);
        if (life % WORK_INTERVAL == WORK_INTERVAL / 2 && random.nextInt(Genes.CERTAIN) < genes.workForce() && canFly(genes, surroundings)
                && surroundings.finds(kind.family(), layout.range(), random) && random.nextInt(layout.outOf()) < Breeding.productChance(kind)) {
            store(stacks.comb(kind.family().comb()));
        }
    }

    private boolean endures(Genes genes) {
        return genes.endures(temperature, humidity, seesSky);
    }

    private boolean canFly(Genes genes, Surroundings surroundings) {
        if (seesSky && surroundings.isThundering() && !genes.stormproof()) return false;
        if (seesSky && surroundings.isRaining() && humidity > 0 && !genes.rainproof()) return false;
        return surroundings.isDay() ? genes.dayActive() : genes.nightActive();
    }

    /** Prefers stacks that are there already. A comb without room is lost. */
    private void store(S comb) {
        for (int slot : layout.combs()) if (!stacks.isEmpty(slots.get(slot)) && add(slot, comb)) return;
        addToAny(layout.combs(), comb);
    }

    /** The queen and all who live here die, and her children hatch. The most aggressive princess is the next. */
    private void succeed(S queen, Random random) {
        hasEnded = true;
        for (int slot : layout.dead()) if (isBee(slots.get(slot))) slots.set(slot, stacks.empty());
        slots.set(layout.royal(), stacks.empty());
        bury(killed(queen));
        for (int slot : layout.drones()) {
            S old = slots.get(slot);
            if (!isBee(old)) continue;
            slots.set(slot, stacks.empty());
            bury(killed(old));
        }
        for (S child : offspring) {
            if (!endures(stacks.genes(child))) {
                bury(killed(child));
            } else if (stacks.isEmpty(slots.get(layout.drone())) || !add(layout.drone(), child)) {
                addToAny(layout.drones(), child);
            }
        }
        offspring = List.of();

        int heir = -1;
        for (int slot : layout.drones()) {
            if (!isStage(slots.get(slot), BeeStage.PRINCESS)) continue;
            if (heir < 0 || genesAt(slot, random).aggressiveness() > genesAt(heir, random).aggressiveness()) heir = slot;
        }
        if (heir < 0) return;
        slots.set(layout.royal(), stacks.withCount(slots.get(heir), 1));
        remove(heir, 1);
    }

    // The princess

    /** The slot for drones comes first, and then those of the same kind. */
    private int findDrone(BeeKind princess) {
        if (isStage(slots.get(layout.drone()), BeeStage.DRONE)) return layout.drone();
        int found = -1;
        for (int slot : layout.drones()) {
            S drone = slots.get(slot);
            if (!isStage(drone, BeeStage.DRONE)) continue;
            found = slot;
            if (stacks.kind(drone).equals(princess)) break;
        }
        return found;
    }

    private void marry(S princess, Genes genes, int droneSlot, Random random) {
        rest = REST;
        int princesses = 1 + random.nextInt(5) / 2;
        BeeKind mother = stacks.kind(princess);
        BeeKind father = stacks.kind(slots.get(droneSlot));
        List<BeeKind> kinds = new ArrayList<>();
        for (int child = 0; child < genes.offspring() + princesses; child++) kinds.add(kindOfChild(mother, father, random));
        Genes ofFather = genesAt(droneSlot, random);
        List<S> children = new ArrayList<>();
        for (int child = 0; child < kinds.size(); child++) {
            BeeStage stage = child < princesses ? BeeStage.PRINCESS : BeeStage.DRONE;
            children.add(stacks.bee(kinds.get(child), stage, Genes.child(genes, ofFather, random)));
        }
        offspring = List.copyOf(children);
        life = genes.lifeSpan();

        S drones = slots.get(droneSlot);
        int lost = droneSlot == layout.drone() && stacks.count(drones) > 1 ? 2 : 1;
        bury(killed(stacks.withCount(drones, lost)));
        remove(droneSlot, lost);
        slots.set(layout.royal(), stacks.withCount(stacks.withStage(princess, stacks.stage(princess).as(BeeStage.QUEEN)), 1));
        // She does not like other princesses.
        for (int slot : layout.drones()) {
            S rival = slots.get(slot);
            if (!isBee(rival) || isStage(rival, BeeStage.DRONE)) continue;
            slots.set(slot, stacks.empty());
            bury(killed(rival));
        }
    }

    private static BeeKind kindOfChild(BeeKind mother, BeeKind father, Random random) {
        if (mother.equals(father)) {
            return random.nextInt(Genes.CERTAIN) < Breeding.mutationChance(mother) ? Breeding.mutate(mother, random) : mother;
        }
        return switch (random.nextInt(4)) {
            case 0 -> mother;
            case 1 -> father;
            case 2 -> Breeding.combine(mother, father);
            default -> Breeding.combine(father, mother);
        };
    }

    // Slots

    private boolean isBee(S stack) {
        return !stacks.isEmpty(stack) && stacks.kind(stack) != null;
    }

    private boolean isStage(S stack, BeeStage life) {
        return isBee(stack) && stacks.stage(stack).life() == life;
    }

    /** A bee without genes gets some as soon as anybody asks. */
    private Genes genesAt(int slot, Random random) {
        Genes genes = stacks.genes(slots.get(slot));
        if (genes != null) return genes;
        Genes created = Genes.ofAnybody(random);
        slots.set(slot, stacks.withGenes(slots.get(slot), created));
        return created;
    }

    /** The same bees after their death. */
    public S killed(S bees) {
        return stacks.withStage(bees, stacks.stage(bees).as(BeeStage.DEAD));
    }

    /** Dead ones without room are gone. */
    private void bury(S dead) {
        addToAny(layout.dead(), dead);
    }

    private void addToAny(int[] places, S stack) {
        for (int slot : places) if (add(slot, stack)) return;
    }

    /** Adds a whole stack or nothing. */
    private boolean add(int slot, S stack) {
        S present = slots.get(slot);
        if (stacks.isEmpty(present)) {
            slots.set(slot, stack);
            return true;
        }
        if (!stacks.fitTogether(present, stack)) return false;
        slots.set(slot, stacks.withCount(present, stacks.count(present) + stacks.count(stack)));
        return true;
    }

    private void remove(int slot, int count) {
        S stack = slots.get(slot);
        slots.set(slot, stacks.count(stack) <= count ? stacks.empty() : stacks.withCount(stack, stacks.count(stack) - count));
    }
}
