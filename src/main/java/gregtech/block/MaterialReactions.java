package gregtech.block;

import gregtech.GregTech;
import gregtech.machine.Climate;
import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.stream.Stream;

/**
 * What blocks of a material do with fire, heat and water, as the original's {@code PrefixBlock}: flammable ones burn,
 * explosive ones go off, and alkali metals blow up in water.
 */
final class MaterialReactions {
    static final String ALKALI_METAL = "ATOMIC.ALKALI_METAL";
    static final String BURNING = "PROPERTIES.BURNING";
    private static final int FLAMMABILITY = 100;
    private static final int FLAMMABILITY_WHEN_BURNING = 200;
    private static final int FREEZING_POINT = 273;
    static final int BOILING_POINT = FREEZING_POINT + 100;
    private static final int NEXT_TO_FIRE = FREEZING_POINT + 200;
    private static final int NEXT_TO_LAVA = FREEZING_POINT + 500;
    /** How strong an explosion is for each unit of material, by what sets it off. */
    static final float POWER_IN_EXPLOSION = 0.7F;
    static final float POWER_OF_EXPLOSIVES = 0.5F;
    static final float POWER_OF_OTHERS = 0.33F;

    private MaterialReactions() {}

    static int flammability(Material material) {
        if (material.hasTag(MaterialTags.UNBURNABLE)) return 0;
        return (material.hasTag(MaterialTags.FLAMMABLE) ? FLAMMABILITY : 0) + (material.hasTag(BURNING) ? FLAMMABILITY_WHEN_BURNING : 0);
    }

    /** Fire on top of it never goes out if the material feeds it without being used up. */
    static boolean isFireSource(Material material) {
        return material.hasTag(MaterialTags.FLAMMABLE) && material.hasTag(MaterialTags.UNBURNABLE);
    }

    /** The climate, or what fire or lava next to it make of it. */
    static long temperature(Level level, BlockPos pos) {
        long temperature = Climate.temperature(level, pos);
        for (BlockPos near : Stream.concat(Stream.of(pos), Direction.stream().map(pos::relative)).toList()) {
            if (!level.isLoaded(near)) continue;
            BlockState state = level.getBlockState(near);
            if (state.is(Blocks.LAVA)) temperature = Math.max(temperature, NEXT_TO_LAVA);
            else if (state.getBlock() instanceof BaseFireBlock) temperature = Math.max(temperature, NEXT_TO_FIRE);
        }
        return temperature;
    }

    /** Takes away all water that touches it. @return whether there was any */
    static boolean drinksWater(Level level, BlockPos pos) {
        boolean found = false;
        for (Direction side : Direction.values()) {
            BlockPos neighbour = pos.relative(side);
            BlockState state = level.getBlockState(neighbour);
            if (!state.is(Blocks.WATER) || !state.getFluidState().is(FluidTags.WATER)) continue;
            // removeBlock would leave the water.
            level.setBlockAndUpdate(neighbour, Blocks.AIR.defaultBlockState());
            found = true;
        }
        return found;
    }

    /** @param amount how much material the block holds; forms without a fixed amount count as one unit */
    static void explode(Level level, BlockPos pos, float powerPerUnit, long amount) {
        long units = amount > 0 ? amount : MaterialUnits.UNIT;
        try {
            level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, powerPerUnit * units / MaterialUnits.UNIT, true,
                    Level.ExplosionInteraction.BLOCK);
        } catch (StackOverflowError error) {
            // One sets off the next, and there is no limit to how many there are.
            GregTech.LOGGER.warn("Too many explosions at once at {}", pos);
        }
    }

    /** Whether a block of it has to look around when it is placed or something changes next to it. */
    static boolean reacts(Material material) {
        return material.hasTag(MaterialTags.FLAMMABLE) || material.hasTag(MaterialTags.EXPLOSIVE) || material.hasTag(ALKALI_METAL);
    }

    /**
     * What an ore does when it looks around: explosive ores that burn go off above the boiling point of water, and ores
     * of alkali metals take the water next to them and blow up.
     *
     * @return whether it is gone
     */
    static boolean reactAsOre(Level level, BlockPos pos, Material material) {
        boolean explosive = material.hasTag(MaterialTags.EXPLOSIVE);
        boolean ignites = explosive && material.hasTag(MaterialTags.FLAMMABLE) && temperature(level, pos) > BOILING_POINT;
        if (!ignites && !(material.hasTag(ALKALI_METAL) && drinksWater(level, pos))) return false;
        level.removeBlock(pos, false);
        explode(level, pos, explosive ? POWER_OF_EXPLOSIVES : POWER_OF_OTHERS, -1);
        return true;
    }
}
