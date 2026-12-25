package gregtech.worldgen.dungeon;

/**
 * Everything about a dungeon that is decided once, for all of its chunks.
 *
 * @param seed       from which the original's generator without a seed takes its numbers in every room
 * @param layout     see {@link DungeonLayout}
 * @param originX    the west edge of the layout's first cell, which lies outside the dungeon
 * @param y          of its floors
 * @param color      of concrete, glass and paint, a damage value of the original
 * @param keyNumbers of the five keys, which the safes of the dungeon fit
 * @param keyItems   the five keys, and which kind of key each is
 */
public record Dungeon(long seed, byte[][] layout, int originX, int y, int originZ, int color, String primary, String secondary,
                      long[] keyNumbers, OldStack[] keyItems, String coinMaterial) {
    public int inverseColor() {
        return 15 - color;
    }

    public int width() {
        return layout.length;
    }

    public int depth() {
        return layout[0].length;
    }

    int connections(int roomX, int roomZ) {
        return DungeonLayout.connections(layout, roomX, roomZ);
    }

    /** The seed that stands in for the original's generator without a seed in a room. The exporter uses the same. */
    long chanceSeed(int roomX, int roomZ) {
        return seed ^ (roomX * 341873128712L + roomZ * 132897987541L);
    }

    public int chunkX(int roomX) {
        return (originX >> 4) + roomX;
    }

    public int chunkZ(int roomZ) {
        return (originZ >> 4) + roomZ;
    }
}
