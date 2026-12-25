package gregtech.block.plant;

import gregtech.machine.Climate;
import gregtech.worldgen.OldBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Set;

/** What the weather does to grass that lies around outside. */
public final class BaleWeather {
    /** What can happen to a bale. */
    public enum Change {DRY, MOLD, ROT}

    private static final float DAMP = 0.8F;
    /** In Kelvin. */
    private static final int COLD = 283;
    /** Two blocks above it may be something that keeps the rain off, and the original does not notice. */
    private static final int UNNOTICED = 2;
    /** Of the original's {@code BIOMES_INFINITE_WATER}, those that Minecraft has. Rivers and seas of other mods are in here as well. */
    private static final Set<String> AT_THE_WATER = Set.of("ocean", "frozenocean", "deep ocean", "beach", "cold beach", "stone beach",
            "mushroomislandshore", "river", "frozenriver", "coral reef", "kelp forest", "mangrove", "tropical ocean", "tropical beach",
            "lush river", "estuary", "tropical river", "riparian zone", "sandstone canyon", "sandstone canyon 2", "creek bed", "ice river",
            "cold river", "temperate river", "hot river", "wet river", "river oasis", "tropical lake", "lake", "oasis", "woodland lake",
            "woodland lake edge", "twilight stream", "twilight lake");

    private BaleWeather() {}

    static boolean isCold(Level level, BlockPos pos) {
        return Climate.temperature(level, pos) < COLD;
    }

    static boolean isInTheSun(Level level, BlockPos pos) {
        return level.isDay() && !level.isRaining() && level.canSeeSky(pos.above(UNNOTICED));
    }

    static boolean isWet(Level level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        if (downfall(biome) > DAMP || biome.unwrapKey().stream().flatMap(key -> OldBiomes.namesOf(key).stream()).anyMatch(AT_THE_WATER::contains)) return true;
        for (Direction side : Direction.values()) if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER)) return true;
        return isRainedOn(level, pos, biome);
    }

    /** What the tooltip says. It neither looks for water nor knows about coasts. */
    public static boolean wouldRot(Level level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        return !level.dimensionType().ultraWarm() && (downfall(biome) > DAMP || isRainedOn(level, pos, biome));
    }

    private static boolean isRainedOn(Level level, BlockPos pos, Holder<Biome> biome) {
        return level.isRaining() && downfall(biome) > 0
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() + UNNOTICED;
    }

    private static float downfall(Holder<Biome> biome) {
        return biome.value().getModifiedClimateSettings().downfall();
    }
}
