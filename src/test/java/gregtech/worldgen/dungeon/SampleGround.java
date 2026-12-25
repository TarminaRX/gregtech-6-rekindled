package gregtech.worldgen.dungeon;

import java.util.HashMap;
import java.util.Map;

/**
 * The ground of the exported dungeon samples, as the exporter's {@code DungeonWorld} builds it, with whatever was put into it on
 * top. It answers the original's questions about blocks of 1.7.10 the way that world does.
 */
final class SampleGround implements DungeonCanvas {
    private static final String AIR = "minecraft:air:0";
    private final Map<Long, OldPlacement> placed = new HashMap<>();
    private final boolean withCaves;

    SampleGround(boolean withCaves) {
        this.withCaves = withCaves;
    }

    static long key(int x, int y, int z) {
        return ((long) (x + (1 << 20)) << 36) | ((long) (z + (1 << 20)) << 12) | y;
    }

    Map<Long, OldPlacement> placed() {
        return placed;
    }

    /** As the exporter's {@code DungeonWorld.ground}. */
    String ground(int x, int y, int z) {
        if (y < 0 || y >= 256) return AIR;
        if (y == 0) return "minecraft:bedrock:0";
        int chunkX = x >> 4, chunkZ = z >> 4, inX = x & 15, inZ = z & 15;
        if (withCaves && Math.floorMod(chunkX * 5 + chunkZ * 11, 4) == 0 && y >= 6 && y <= 19 && inX >= 3 && inX <= 12 && inZ >= 3 && inZ <= 12) return AIR;
        if (Math.floorMod(chunkX * 7 + chunkZ * 3, 8) == 0 && y >= 24 && y <= 30 && inX >= 2 && inX <= 13 && inZ >= 2 && inZ <= 13) return "minecraft:water:0";
        if (y <= 59) return "minecraft:stone:0";
        if (y <= 62) return "minecraft:dirt:0";
        if (y == 63) return "minecraft:grass:0";
        return AIR;
    }

    private String blockAt(int x, int y, int z) {
        OldPlacement here = placed.get(key(x, y, z));
        if (here == null) return ground(x, y, z);
        if (here instanceof OldPlacement.Block block) return block.name() + ":" + block.meta();
        return "machine";
    }

    @Override
    public void set(int x, int y, int z, OldPlacement placement) {
        if (y < 0 || y >= 256) return;
        placed.put(key(x, y, z), placement);
    }

    @Override
    public boolean isOpaque(int x, int y, int z) {
        String block = blockAt(x, y, z);
        return block.startsWith("minecraft:stone:") || block.startsWith("minecraft:dirt:") || block.startsWith("minecraft:grass:")
                || block.startsWith("minecraft:bedrock:") || block.startsWith("gregtech:gt.stone.") && !block.contains(".slab.")
                || block.startsWith("gregtech:gt.block.concrete:");
    }

    @Override
    public boolean isWeak(int x, int y, int z) {
        return !isOpaque(x, y, z);
    }

    @Override
    public boolean isUnbreakable(int x, int y, int z) {
        return blockAt(x, y, z).startsWith("minecraft:bedrock:");
    }

    @Override
    public boolean isLiquid(int x, int y, int z) {
        String block = blockAt(x, y, z);
        return block.startsWith("minecraft:water:") || block.startsWith("minecraft:flowing_water:");
    }

    @Override
    public boolean canSeeSky(int x, int y, int z) {
        for (int above = 255; above > y; above--) if (!blockAt(x, above, z).equals(AIR)) return false;
        return true;
    }

    @Override
    public boolean isOpenOrWood(int x, int y, int z) {
        return blockAt(x, y, z).equals(AIR) || isLiquid(x, y, z);
    }

    @Override
    public int bottom() {
        return 0;
    }

    @Override
    public int top() {
        return 256;
    }
}
