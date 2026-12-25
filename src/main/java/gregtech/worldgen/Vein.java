package gregtech.worldgen;

import gregtech.block.OreKind;

import java.util.Random;

/**
 * A large vein: three layers of the bottom ore, three of the top ore, one other ore between them, and one all over.
 *
 * <p>It is several chunks wide. Each chunk only fills its own part, so the edges do not quite match, as in the original.
 */
final class Vein {
    private final WorldgenData.Generator data;
    private final OreHosts.Ore top;
    private final OreHosts.Ore bottom;
    private final OreHosts.Ore between;
    private final OreHosts.Ore spread;

    Vein(WorldgenData.Generator data, OreHosts hosts) {
        this.data = data;
        top = hosts.ore(data.top(), OreKind.NORMAL);
        bottom = hosts.ore(data.bottom(), OreKind.NORMAL);
        between = hosts.ore(data.between(), OreKind.NORMAL);
        spread = hosts.ore(data.spread(), OreKind.NORMAL);
        // The height is chosen by a random number below this one.
        if (data.maxY() - data.minY() <= 5) throw new IllegalStateException("The vein is too flat: " + data.name());
    }

    WorldgenData.Generator data() {
        return data;
    }

    String name() {
        return data.name();
    }

    int weight() {
        return data.weight();
    }

    /**
     * Fills the part of the vein that lies in a chunk.
     *
     * @param originX     where the chunk in the middle of the vein begins
     * @param heightRandom the random numbers of that chunk, which are the same for every part of the vein
     */
    void generate(ChunkBlocks blocks, int originX, int originZ, Random heightRandom, Random random) {
        int minX = blocks.minX();
        int minZ = blocks.minZ();
        if (data.distance() > 0 && Math.abs(minX) <= data.distance() && Math.abs(minZ) <= data.distance()) return;

        int y = data.minY() + heightRandom.nextInt(data.maxY() - data.minY() - 5);
        int west = originX - random.nextInt(data.size());
        int east = originX + 16 + random.nextInt(data.size());
        for (int x = Math.max(minX, west); x <= Math.min(minX + 15, east); x++) {
            // New for every x, so the other two edges are ragged.
            int north = originZ - random.nextInt(data.size());
            int south = originZ + 16 + random.nextInt(data.size());
            for (int z = Math.max(minZ, north); z <= Math.min(minZ + 15, south); z++) {
                int rarityZ = rarity(z, north, south);
                int rarityX = rarity(x, west, east);
                for (int layer = y - 1; layer < y + 2; layer++) {
                    if (isOre(random, rarityZ, rarityX)) bottom.place(blocks, x, layer, z);
                }
                for (int layer = y + 3; layer < y + 6; layer++) {
                    if (isOre(random, rarityZ, rarityX)) top.place(blocks, x, layer, z);
                }
                if (isOre(random, rarityZ, rarityX)) between.place(blocks, x, y + 2 + random.nextInt(2), z);
                if (isOre(random, rarityZ, rarityX)) spread.place(blocks, x, y - 1 + random.nextInt(7), z);
            }
        }
    }

    /** One in how many blocks is ore. Grows with the distance to the farther edge. */
    private int rarity(int position, int start, int end) {
        return Math.max(1, Math.max(Math.abs(start - position), Math.abs(end - position)) / data.density());
    }

    private static boolean isOre(Random random, int rarityZ, int rarityX) {
        return random.nextInt(rarityZ) == 0 || random.nextInt(rarityX) == 0;
    }
}
