package gregtech.worldgen;

import gregtech.block.OreKind;

import java.util.Random;

/** Scatters single small ores over a range of heights. */
final class SmallOreGenerator implements OreGenerator {
    private final int minY;
    private final int maxY;
    private final int amount;
    private final OreHosts.Ore ore;

    SmallOreGenerator(WorldgenData.Generator data, OreHosts hosts) {
        minY = data.minY();
        maxY = data.maxY();
        amount = data.amount();
        ore = hosts.ore(data.material(), OreKind.SMALL);
    }

    @Override
    public void generate(ChunkBlocks blocks, LayerNoise noise, Random random) {
        int count = Math.max(1, amount / 2 + random.nextInt(1 + amount) / 2);
        for (int i = 0; i < count; i++) {
            int x = blocks.minX() + random.nextInt(16);
            int y = minY + random.nextInt(Math.max(1, maxY - minY));
            int z = blocks.minZ() + random.nextInt(16);
            ore.place(blocks, x, y, z);
        }
    }
}
