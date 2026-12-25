package gregtech.machine.multiblock.process;

import gregtech.material.MaterialUnits;

/**
 * The numbers that tell the large crucible from the small one. {@link gregtech.machine.melting.CrucibleProcess} has
 * those of the small one built in, and would do for both if it took them from here.
 *
 * <p>Other differences of the large crucible:
 * <ul>
 *   <li>While its structure is not complete, it does nothing but take on the temperature around it, by 1 K whenever the
 *       time of the server is divisible by 10. It keeps its contents, but takes none and gives none, neither by hand nor
 *       through faucets or shovels.
 *   <li>It collects ten times as much rain, 1/100 unit where a small one gets 1/1000, and looks for it above the place
 *       over the main block.
 *   <li>It catches items in a box from (-0.5, 1/8, -0.5) to (1.5, 3 1/8, 1.5) around the corner of the main block.
 *   <li>If it melts, all 27 blocks become flowing lava, not only one.
 *   <li>If acid eats it, only the main block disappears.
 *   <li>Nothing happens if somebody takes away a hot one. A small one of 1300 K or more turns into lava.
 *   <li>The main block and the places above it are open: two places over it have to be air.
 * </ul>
 *
 * <p><b>Heat</b>, <b>items</b>, <b>molten metal</b> and faucets work as with the small crucible, through the parts that
 * the structure gives a role for it.
 *
 * @param capacity           how much material fits in
 * @param ownAmount          the amount of material in its walls, which has to be heated along with the contents
 * @param heatResistance     how far beyond the melting point of its material it can go
 * @param strongestExplosion of explosive contents that boil away, if it was full of them
 * @param dangerRange        how far away boiling metal and a meltdown hurt creatures and start fires
 * @param heatDamageFactor   what the damage of that is multiplied with
 */
public record CrucibleSize(long capacity, long ownAmount, double heatResistance, int strongestExplosion, int dangerRange, float heatDamageFactor) {
    public static final CrucibleSize SMALL = new CrucibleSize(16 * MaterialUnits.UNIT, 7 * MaterialUnits.UNIT, 1.25, 6, 3, 2);
    public static final CrucibleSize LARGE = new CrucibleSize(27 * 16 * MaterialUnits.UNIT, 100 * MaterialUnits.UNIT, 1.10, 8, 5, 4);

    /** The highest temperature it survives. */
    public long maximumTemperature(long meltingPoint) {
        return (long) (meltingPoint * heatResistance);
    }
}
