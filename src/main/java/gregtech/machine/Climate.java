package gregtech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** The weather as machines feel it. */
public final class Climate {
    private static final int FREEZING_POINT = 273;
    /** From here up it gets colder. Minecraft today starts higher, but these are the numbers of 1.7.10. */
    private static final int LOWLAND = 64;
    private static final float LOSS_PER_BLOCK = 0.05F / 30;
    private static final float COLDEST_RAIN = 0.2F;

    private Climate() {}

    /** The temperature outside in Kelvin. */
    public static long temperature(Level level, BlockPos pos) {
        float warmth = settings(level, pos).temperature() - Math.max(0, pos.getY() - LOWLAND) * LOSS_PER_BLOCK;
        return Math.max(1, (long) (FREEZING_POINT - 3 + warmth * 20));
    }

    /** How much rain falls onto the block above. A jungle has about 90, and thunderstorms double it. */
    public static int rainOnto(Level level, BlockPos pos) {
        Biome.ClimateSettings settings = settings(level, pos);
        if (!level.isRainingAt(pos.above()) || settings.downfall() <= 0 || settings.temperature() < COLDEST_RAIN) return 0;
        return (int) Math.max(1, settings.downfall() * 100) * (level.isThundering() ? 2 : 1);
    }

    private static Biome.ClimateSettings settings(Level level, BlockPos pos) {
        return level.getBiome(pos).value().getModifiedClimateSettings();
    }
}
