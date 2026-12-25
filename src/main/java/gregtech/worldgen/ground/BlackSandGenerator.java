package gregtech.worldgen.ground;

import gregtech.registry.GTGround;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.OldWaters;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Two layers of black sand on the ground of some rivers. Which of the three kinds it is depends on the area. */
final class BlackSandGenerator implements GroundGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenBlackSand";
    private static final int RARITY = 64;
    private static final int NOISE_HEIGHT = 360;
    private static final int NOISE_SCALE = 4;

    private final String name;
    private final List<Patch> sands;

    BlackSandGenerator(OriginalGenerator original) {
        name = original.name();
        sands = GTGround.BLACK_SANDS.stream().map(sand -> new Patch(sand.block().get().defaultBlockState(), 1, -12, 2,
                BlackSandGenerator::isWashedAway, Surroundings::isRock, (ground, above) -> Surroundings.isPlantStem(above))).toList();
    }

    private static boolean isWashedAway(BlockState state) {
        return state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)
                || state.is(Blocks.CLAY) || Patch.isGravel(state) || Patch.isSandOre(state);
    }

    @Override
    public void generate(NewChunk chunk) {
        if (chunk.random(name).nextInt(RARITY) != 0 || !chunk.touches(OldWaters.RIVER)
                || chunk.touches(OldWaters.SEA_AND_BEACH) || chunk.touches(OldWaters.SWAMP)) return;
        int kind = chunk.noise(chunk.minX() / NOISE_SCALE, NOISE_HEIGHT, chunk.minZ() / NOISE_SCALE, sands.size());
        sands.get(kind).generate(chunk.level(), chunk.minX(), chunk.minZ(), chunk.waterLevel());
    }
}
