package gregtech.worldgen.ground;

import gregtech.worldgen.NewChunk;
import gregtech.worldgen.OldWaters;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A deep pit of clay under the grass of plains and savannas. */
final class PitGenerator implements GroundGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenPit";
    /** The column whose biome counts. */
    private static final int MIDDLE = 7;

    private final String name;
    private final int rarity;
    private final Patch pit;

    PitGenerator(OriginalGenerator original) {
        name = original.name();
        rarity = original.divider();
        pit = new Patch(original.state(), 16, -8, 7, PitGenerator::isDug, state -> Surroundings.isRock(state) || Patch.isGravel(state),
                (ground, above) -> Surroundings.isDirt(ground) && (Surroundings.isPlantStem(above) || above.is(BlockTags.LEAVES)));
    }

    private static boolean isDug(BlockState state) {
        return Surroundings.isDirt(state) || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.CLAY) || Patch.isSandOre(state);
    }

    @Override
    public void generate(NewChunk chunk) {
        if (chunk.random(name).nextInt(rarity) != 0 || !chunk.isIn(MIDDLE, MIDDLE, OldWaters.OPEN_LAND)) return;
        pit.generate(chunk.level(), chunk.minX(), chunk.minZ(), chunk.waterLevel());
    }
}
