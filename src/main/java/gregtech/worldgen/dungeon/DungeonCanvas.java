package gregtech.worldgen.dungeon;

/**
 * Where a dungeon is built, and what the original asks about the place before it builds. All coordinates are absolute. The
 * questions are those of the original about the blocks of 1.7.10, answered for whatever is there today.
 */
public interface DungeonCanvas {
    void set(int x, int y, int z, OldPlacement placement);

    /** {@code WD.opq}: a full block that light does not pass. */
    boolean isOpaque(int x, int y, int z);

    /** What a pillar has to stand on is not there: a block that falls, lets light through, or is sand or soft ground. */
    boolean isWeak(int x, int y, int z);

    /** Nothing can break it, like bedrock. */
    boolean isUnbreakable(int x, int y, int z);

    boolean isLiquid(int x, int y, int z);

    boolean canSeeSky(int x, int y, int z);

    /** {@code WD.easyRep} or wood: what an entrance may cut through on its way up. */
    boolean isOpenOrWood(int x, int y, int z);

    /** The lowest place of the world, where bedrock is. The original's was 0. */
    int bottom();

    /** Where the world ends at the top. The original's was 256. */
    int top();
}
