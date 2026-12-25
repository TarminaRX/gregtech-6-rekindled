package gregtech.machine.tank;

import net.minecraft.world.level.block.AbstractCauldronBlock;
import gregtech.registry.GTStorage;
import gregtech.block.Attachment;
import gregtech.fluid.FluidContainers;
import gregtech.food.sandwich.SandwichBlockEntity;
import gregtech.fluid.MaterialFluids;
import gregtech.machine.MachineDefinition;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTFluids;
import gregtech.tool.ToolProperties;
import gregtech.tool.Turnable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.Map;

/** Fills whatever a player holds, or what stands below if the hand is empty. */
public final class TapBlock extends FittingBlock implements Turnable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final Map<Direction, VoxelShape> SHAPES = Attachment.shapes(6, 3, 0, 10, 7, 6);
    private static final int BUCKET = 1000;
    /** What runs out at once if the fluid is neither lava nor something molten. */
    private static final int GULP = 250;

    public TapBlock(MachineDefinition definition, boolean isPlastic) {
        super(definition, FACING, isPlastic);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected void use(Level level, BlockPos pos, IFluidHandler tank, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        // A garbage bin in the hand throws the whole tank away, whatever is in it.
        if (held.is(GTStorage.GARBAGE_BIN.asItem())) {
            if (!tank.drain(Integer.MAX_VALUE, FluidAction.EXECUTE).isEmpty()) splash(level, pos);
            return;
        }
        FluidStack fluid = tank.drain(Integer.MAX_VALUE, FluidAction.SIMULATE);
        if (!canHandle(fluid)) return;
        if (held.isEmpty()) {
            if (!fillBelow(level, pos, tank, fluid)) TapExperience.pour(level, pos, tank, fluid);
            return;
        }
        FluidContainers.fill(held, fluid).ifPresent(filled -> {
            // Some tanks only give certain amounts.
            FluidStack needed = fluid.copyWithAmount(filled.amount());
            if (tank.drain(needed, FluidAction.SIMULATE).getAmount() != filled.amount()) return;
            tank.drain(needed, FluidAction.EXECUTE);
            FluidContainers.replaceHeld(player, hand, filled.container());
        });
    }

    /** @return whether something stands below that takes from a tap, even if it took nothing this time */
    private static boolean fillBelow(Level level, BlockPos pos, IFluidHandler tank, FluidStack fluid) {
        BlockPos below = pos.below();
        if (level.getBlockEntity(below) instanceof TapFillable container) {
            // Several sandwiches need more than one bottle of sauce at once.
            int most = container instanceof SandwichBlockEntity ? Integer.MAX_VALUE : gulpOf(fluid);
            int poured = container.pourIn(fluid.copyWithAmount(Math.min(fluid.getAmount(), most)));
            if (poured <= 0) return true;
            tank.drain(fluid.copyWithAmount(poured), FluidAction.EXECUTE);
            splash(level, pos);
            return true;
        }
        if (!(level.getBlockState(below).getBlock() instanceof AbstractCauldronBlock)) return false;
        if (GTFluids.is(fluid.getFluid(), "WATER")) {
            int used = CauldronFilling.fill(level, below, fluid.getAmount());
            if (used <= 0) return true;
            tank.drain(fluid.copyWithAmount(used), FluidAction.EXECUTE);
            splash(level, pos);
        }
        return true;
    }

    /** One unit of something molten, a bucket of lava, or a bottle of anything else. */
    private static int gulpOf(FluidStack fluid) {
        if (fluid.is(Fluids.LAVA)) return BUCKET;
        boolean isMaterial = !GTFluids.is(fluid.getFluid(), "WATER") && MaterialFluids.contentsOfBucket(fluid.getFluid()).isPresent();
        return isMaterial ? MaterialFluids.amountHolding(fluid.getFluid(), MaterialUnits.UNIT) : GULP;
    }

    /** Wrenches turn it by themselves. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return 0;
    }
}
