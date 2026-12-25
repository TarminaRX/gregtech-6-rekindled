package gregtech.machine.multiblock.process;

import gregtech.machine.steam.BoilerCycle;

/**
 * Makes steam like a small boiler, only more of it.
 *
 * <p>Differences from the small one: it holds 128,000 L of water, gives its steam to up to five blocks, bursts if its
 * structure breaks while the gauge is above 4, and the explosion is computed in another way. Pipes may also pull steam
 * out of it.
 *
 * <p><b>Heat</b> goes in through the nine heat transmitters of the lowest layer, which is below the main block, and
 * through the main block itself, in any amount and on every side. <b>Water</b> goes in through the layer of the main
 * block, itself included. <b>Steam</b> is pushed out of the five holes, see {@link Surroundings#fill}, and pipes can pull
 * it out of any part of the two upper layers and the main block.
 *
 * <p>A plunger empties the water, or the steam if there is no water.
 *
 * <p>Call {@link #tick} in every tick, whether the structure is complete or not.
 */
public final class LargeBoilerProcess extends BoilerCycle {
    public interface Surroundings extends BoilerCycle.Surroundings {
        /**
         * Offers steam to one of the {@link #OUTLETS} blocks around the boiler. Seen from the centre of the boiler, which
         * is behind the main block: 0 is 3 above, and 1 to 4 are 2 to the west, east, north and south, all 1 above the
         * main block. 0 is filled from below, the others from the side of the boiler.
         *
         * @return how much it took, or would take
         */
        long fill(int outlet, long steam, boolean simulate);

        /** Whether the structure is complete. */
        boolean isComplete();

        /** It bursts, with {@link #explosionStrength()}. */
        void explode();
    }

    /** How much water the block has to have room for, in L. */
    public static final int WATER_CAPACITY = 128_000;
    public static final int OUTLETS = 5;
    private static final double BASE_EXPLOSION = 2;

    /** @param output steam per tick that it is made for, "gt.output.su" */
    public LargeBoilerProcess(long output) {
        super(output);
    }

    public void tick(Surroundings surroundings) {
        boilAndCool(surroundings);
        long steam = Math.min(Integer.MAX_VALUE, steamToEmit());
        if (steam > 0) emit(steam, surroundings);
        if (bursts() || isDangerousToRemove() && !surroundings.isComplete()) surroundings.explode();
    }

    public float explosionStrength() {
        return (float) (BASE_EXPLOSION + Math.max(1, Math.sqrt(process().steam()) / 1_000));
    }

    /** Shares the steam between all that want any. Those that want little leave more for the others, up to a point. */
    private void emit(long steam, Surroundings surroundings) {
        long[] wanted = new long[OUTLETS];
        long allWanted = 0;
        int targets = 0;
        for (int i = 0; i < OUTLETS; i++) {
            wanted[i] = surroundings.fill(i, steam, true);
            allWanted += wanted[i];
            if (wanted[i] > 0) targets++;
        }
        if (targets > 1 && steam < targets) return;
        if (targets <= 1 || allWanted <= steam) {
            for (int i = 0; i < OUTLETS; i++) if (wanted[i] > 0) move(i, wanted[i], surroundings);
            return;
        }

        long left = steam;
        long fairShare = steam / targets;
        for (int i = 0; i < OUTLETS && targets > 1; i++) {
            if (wanted[i] <= 0 || wanted[i] > fairShare) continue;
            left -= move(i, fairShare, surroundings);
            wanted[i] = 0;
            targets--;
        }
        if (left < targets) return;
        for (int i = 0; i < OUTLETS; i++) if (wanted[i] > 0) left -= move(i, left / targets--, surroundings);
    }

    private long move(int outlet, long amount, Surroundings surroundings) {
        long moved = surroundings.fill(outlet, Math.min(amount, process().steam()), false);
        removeSteam(moved);
        return moved;
    }
}
