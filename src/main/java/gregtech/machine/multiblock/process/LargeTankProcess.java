package gregtech.machine.multiblock.process;

/**
 * What a tank of 3x3x3 or 5x5x5 blocks does with its contents.
 *
 * <p><b>Any part</b> lets any fluid in and out, on every side. The <b>main block</b> only lets fluids out, through all of
 * its sides, but a funnel can fill it. It also pushes them out at its front, as much as goes, unless that would be against gravity.
 *
 * <p>A tank takes whatever comes, even what it cannot hold. That only shows in the next tick, and then all of it is
 * gone, along with some of the tank if the fluid is hot, acid or magic. Call {@link #tick} only while the structure is
 * complete: a broken tank keeps its contents. They are lost when somebody breaks the main block.
 *
 * <p>A plunger takes out 1000 L at a time.
 */
public final class LargeTankProcess {
    /**
     * What it is built for: "gt.gasproof", "gt.acidproof", "gt.plasmaproof" and "gt.magicproof".
     *
     * @param meltingPoint of the material in "gt.material"
     * @param onlySimple   whether it is of wood, and only holds the fluids in the original's list "SIMPLE"
     */
    public record Limits(boolean gasProof, boolean acidProof, boolean plasmaProof, boolean magicProof, long meltingPoint, boolean onlySimple) {}

    /**
     * What is in it. All but the first and the last two are lists of the original, see {@code GTFluids.is}.
     *
     * @param conductsPower whether it is in "POWER_CONDUCTING", which no tank can hold
     * @param isLight       whether its density is below 0
     */
    public record Contents(long temperature, boolean isMagic, boolean isAcid, boolean isPlasma, boolean conductsPower, boolean isSimple,
                           boolean isGas, boolean isLight) {}

    public interface Surroundings {
        /** All of the contents disappear. */
        void empty();

        /** The noise of something that is gone. */
        void fizz();

        /**
         * It melts. Everything in the whole cube, the hollow included, burns off as with fire, and each place becomes
         * fire with a chance of 1 in {@link #FIRE_CHANCE}. The main block becomes fire for sure. In the original,
         * 1000 L or more of lava leave a source of flowing lava in the centre, but only in a tank of 3x3x3, so that
         * has to be found out before it is emptied. This is called first and {@link #empty} follows.
         */
        void meltDown();

        /**
         * Acid has eaten it. Each place in the whole cube becomes air with a chance of 1 in {@link #LEAK_CHANCE}, and
         * the main block for sure.
         */
        void dissolve();

        /**
         * Magic leaks out. The same as with acid, but the places turn into flux of Thaumcraft: goo, or gas if it was
         * one. Without that mod they become air.
         */
        void corrupt();

        /** Pushes as much as possible into whatever is in front of the main block. */
        void pushOut();
    }

    /** The direction in which the main block looks. */
    public enum Facing { UP, DOWN, SIDEWAYS }

    public static final int LEAK_CHANCE = 3;
    public static final int FIRE_CHANCE = 4;
    /** Lava that flows out of a small tank that melts. */
    public static final long LAVA_LITRES = 1_000;
    public static final long PLUNGER_LITRES = 1_000;

    private final Limits limits;

    public LargeTankProcess(Limits limits) {
        this.limits = limits;
    }

    /** Call this if there is anything in it. */
    public void tick(Contents contents, Facing facing, Surroundings surroundings) {
        if (contents.temperature >= limits.meltingPoint) {
            surroundings.meltDown();
            surroundings.empty();
        } else if (contents.isMagic && !limits.magicProof) {
            lose(surroundings);
            surroundings.corrupt();
        } else if (contents.isAcid && !limits.acidProof) {
            lose(surroundings);
            surroundings.dissolve();
        } else if (evaporates(contents)) {
            lose(surroundings);
        } else if (flowsOut(contents, facing)) {
            surroundings.pushOut();
        }
    }

    private static void lose(Surroundings surroundings) {
        surroundings.empty();
        surroundings.fizz();
    }

    /** Whether it is gone without any harm. */
    private boolean evaporates(Contents contents) {
        return contents.isPlasma && !limits.plasmaProof || contents.isGas && !limits.gasProof
                || contents.conductsPower || limits.onlySimple && !contents.isSimple;
    }

    private static boolean flowsOut(Contents contents, Facing facing) {
        return facing == Facing.SIDEWAYS || contents.isGas || facing == (contents.isLight ? Facing.UP : Facing.DOWN);
    }
}
