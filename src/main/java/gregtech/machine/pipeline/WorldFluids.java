package gregtech.machine.pipeline;

import gregtech.fluid.world.WorldFluidBlock;
import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.Set;

/** What a pump finds in the world. All natural waters count as one, whatever they turn into in a tank. */
final class WorldFluids {
    private static final Set<String> NATURAL_WATERS = Set.of("water", "riverwater", "seawater", "waterdirty");
    /** Fluid next to a hole must not notice, or it would flow back before the pump is done. */
    private static final int WITHOUT_TELLING_NEIGHBOURS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private WorldFluids() {}

    static boolean areSame(FluidState first, FluidState second) {
        if (first.isEmpty() || second.isEmpty()) return false;
        return first.getFluidType() == second.getFluidType() || isNaturalWater(first) && isNaturalWater(second);
    }

    private static boolean isNaturalWater(FluidState fluid) {
        return fluid.is(FluidTags.WATER) && fluid.getFluidType() == Fluids.WATER.getFluidType()
                || GTFluids.definitionOf(fluid.getType()).filter(definition -> NATURAL_WATERS.contains(definition.name())).isPresent();
    }

    /** 1 for fluids that sink, and -1 for those that rise. */
    static int direction(FluidState fluid) {
        FluidType type = fluid.getFluidType();
        return type.isLighterThanAir() ? -1 : 1;
    }

    /**
     * Takes the fluid of one block out of the world. Plants that only live in water go with it, and other blocks that stand in
     * it stay dry.
     *
     * @return what it was, empty if it only flowed there, or null if it is impossible
     */
    static FluidStack take(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        BlockState dry = state.hasProperty(BlockStateProperties.WATERLOGGED)
                ? state.setValue(BlockStateProperties.WATERLOGGED, false) : Blocks.AIR.defaultBlockState();
        if (!level.setBlock(pos, dry, WITHOUT_TELLING_NEIGHBOURS)) return null;
        if (state.getBlock() instanceof WorldFluidBlock block) return block.contents(state);
        return fluid.isSource() ? new FluidStack(inTank(fluid), FluidType.BUCKET_VOLUME) : FluidStack.EMPTY;
    }

    /** Rivers are only a special kind of water as long as they flow. */
    private static Fluid inTank(FluidState fluid) {
        boolean isRiver = GTFluids.definitionOf(fluid.getType()).filter(definition -> definition.name().equals("riverwater")).isPresent();
        return isRiver ? Fluids.WATER : fluid.getType();
    }
}
