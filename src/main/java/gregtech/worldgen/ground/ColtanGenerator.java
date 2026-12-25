package gregtech.worldgen.ground;

import gregtech.block.OreKind;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.SeededGenerator;
import gregtech.worldgen.bedrock.BedrockOreGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/** There is a single place in the world with much coltan. Small ores show the way from far around, and large ones are right there. */
final class ColtanGenerator implements GroundGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.overworld.WorldgenColtan";
    private static final int SPREAD = 1500;
    private static final int SEED_OFFSET = 5;
    private static final int RANGE_OF_LARGE_ORES = 64;
    /** Three in five are coltan. */
    private static final List<String> MATERIALS = List.of("Columbite", "Tantalite", "Coltan", "Coltan", "Coltan");

    private final OriginalGenerator original;
    private final List<Function<Block, BlockState>> small = ores(OreKind.SMALL);
    private final List<Function<Block, BlockState>> large = ores(OreKind.NORMAL);
    private final BedrockOreGenerator vein = new BedrockOreGenerator("ore.special.coltan", 1, "Coltan", false, null, 0,
            NewChunk.ore("Coltan", OreKind.NORMAL), NewChunk.ore("Coltan", OreKind.SMALL));

    ColtanGenerator(OriginalGenerator original) {
        this.original = original;
    }

    private static List<Function<Block, BlockState>> ores(OreKind kind) {
        return MATERIALS.stream().map(material -> NewChunk.ore(material, kind)).toList();
    }

    /** Where it is, which only depends on the seed of the world. */
    static BlockPos center(long seed) {
        Random random = new Random(seed + SEED_OFFSET);
        int x = (int) (random.nextGaussian() * SPREAD);
        return new BlockPos(x, 0, (int) (random.nextGaussian() * SPREAD));
    }

    @Override
    public void generate(NewChunk chunk) {
        BlockPos center = center(chunk.level().getSeed());
        ChunkPos pos = chunk.chunk().getPos();
        if (pos.equals(new ChunkPos(center))) {
            vein.generateOre(new SeededGenerator.Site(chunk.level(), pos, chunk.dimension(), chunk.random(vein.name()), Set.of()));
        }
        long distance = square(center.getX() - chunk.minX()) + square(center.getZ() - chunk.minZ());
        if (distance > square(original.range())) return;
        Random random = chunk.random(original.name());
        scatter(chunk, small, random);
        if (distance <= square(RANGE_OF_LARGE_ORES)) scatter(chunk, large, random);
    }

    private static long square(long number) {
        return number * number;
    }

    private void scatter(NewChunk chunk, List<Function<Block, BlockState>> ores, Random random) {
        int count = Math.max(1, original.amount() / 2 + random.nextInt(1 + original.amount()) / 2);
        chunk.edit(blocks -> {
            for (int i = 0; i < count; i++) {
                Function<Block, BlockState> ore = ores.get(random.nextInt(ores.size()));
                int x = chunk.minX() + random.nextInt(16);
                int y = original.minY() + random.nextInt(Math.max(1, original.maxY() - original.minY()));
                int z = chunk.minZ() + random.nextInt(16);
                BlockState state = ore.apply(blocks.get(x, y, z).getBlock());
                if (state != null) blocks.set(x, y, z, state);
            }
        });
    }
}
