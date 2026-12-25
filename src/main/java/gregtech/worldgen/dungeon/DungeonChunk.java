package gregtech.worldgen.dungeon;

/** One kind of chunk of a dungeon, like the original's {@code IDungeonChunk}. */
interface DungeonChunk {
    /** @return whether it built something. False if a condition was not met, and then it built nothing */
    boolean generate(DungeonRoom room);
}
