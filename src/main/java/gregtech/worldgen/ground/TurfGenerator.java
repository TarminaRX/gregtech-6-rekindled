package gregtech.worldgen.ground;

import gregtech.registry.GTGround;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.OldWaters;

/** Two layers of turf under some swamps. */
final class TurfGenerator implements GroundGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenTurf";
    private static final int RARITY = 32;

    private final String name;
    private final Patch turf = new Patch(GTGround.TURF.block().get().defaultBlockState(), 1, -11, 2,
            Surroundings::isDirt, Surroundings::isRock, (ground, above) -> Surroundings.isPlantStem(above));

    TurfGenerator(OriginalGenerator original) {
        name = original.name();
    }

    @Override
    public void generate(NewChunk chunk) {
        if (chunk.random(name).nextInt(RARITY) != 0 || !chunk.touches(OldWaters.SWAMP)) return;
        turf.generate(chunk.level(), chunk.minX(), chunk.minZ(), chunk.waterLevel());
    }
}
