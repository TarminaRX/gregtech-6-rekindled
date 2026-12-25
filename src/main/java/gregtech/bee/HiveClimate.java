package gregtech.bee;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What bees feel of the world around them. Unlike {@link gregtech.machine.Climate} this also works while a chunk is generated.
 *
 * @param temperature in Kelvin
 * @param humidity    the rainfall of the biome
 */
public record HiveClimate(long temperature, float humidity) {
    private static final int FREEZING_POINT = 273;
    private static final int LOWLAND = 64;
    private static final float LOSS_PER_BLOCK = 0.05F / 30;
    private static final int DARKEST = 11;
    private static final int DUSK = 4;

    public static HiveClimate at(LevelReader level, BlockPos pos) {
        Biome.ClimateSettings settings = level.getBiome(pos).value().getModifiedClimateSettings();
        float warmth = settings.temperature() - Math.max(0, pos.getY() - LOWLAND) * LOSS_PER_BLOCK;
        return new HiveClimate(Math.max(1, (long) (FREEZING_POINT - 3 + warmth * 20)), settings.downfall());
    }

    /** Whether rain would fall there. Where there is no sky, there is no rain. */
    public static boolean seesSky(LevelReader level, BlockPos pos) {
        return level.dimensionType().hasSkyLight() && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY();
    }

    /** In dimensions without a day, the position of the sun counts. It is always noon in the End and midnight in the Nether, as in the original. */
    public static boolean isDay(Level level) {
        return level.dimensionType().hasFixedTime() ? isAlwaysDay(level.dimensionType()) : level.isDay();
    }

    static boolean isAlwaysDay(DimensionType dimension) {
        double darkness = 1 - (Math.cos(dimension.timeOfDay(0) * 2 * Math.PI) * 2 + 0.5);
        return (int) (Math.clamp(darkness, 0, 1) * DARKEST) < DUSK;
    }
}
