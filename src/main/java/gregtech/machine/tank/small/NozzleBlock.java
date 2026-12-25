package gregtech.machine.tank.small;

import gregtech.block.Attachment;
import gregtech.fluid.FluidContainers;
import gregtech.machine.MachineDefinition;
import gregtech.machine.tank.FittingBlock;
import gregtech.registry.GTFluids;
import gregtech.tool.ToolProperties;
import gregtech.tool.Turnable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.Map;

/**
 * The tap and the funnel for gas: a nozzle fills what a player holds, and a cap nozzle empties it into the tank.
 *
 * <p>In the original an empty hand gets experience out of it. Only other mods have a fluid of that.
 */
public final class NozzleBlock extends FittingBlock implements Turnable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final Map<Direction, VoxelShape> SHAPES = Attachment.shapes(6, 3, 0, 10, 7, 6);
    private final boolean isCap;

    public NozzleBlock(MachineDefinition definition, boolean isCap) {
        super(definition, FACING, definition.harvestTool().equals("axe"));
        this.isCap = isCap;
    }

    public boolean isCap() {
        return isCap;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    private boolean canBlow(FluidStack fluid) {
        return !fluid.isEmpty() && GTFluids.isGas(fluid) && (isAcidProof() || !GTFluids.is(fluid.getFluid(), "ACID"));
    }

    @Override
    protected void use(Level level, BlockPos pos, IFluidHandler tank, Player player, InteractionHand hand) {
        if (isCap) empty(level, pos, tank, player, hand);
        else fill(level, pos, tank, player, hand);
    }

    private void fill(Level level, BlockPos pos, IFluidHandler tank, Player player, InteractionHand hand) {
        FluidStack gas = tank.drain(Integer.MAX_VALUE, FluidAction.SIMULATE);
        if (!canBlow(gas)) return;
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) return;
        FluidContainers.fill(held, gas).ifPresent(filled -> {
            // Some tanks only give certain amounts.
            FluidStack needed = gas.copyWithAmount(filled.amount());
            if (tank.drain(needed, FluidAction.SIMULATE).getAmount() != filled.amount()) return;
            tank.drain(needed, FluidAction.EXECUTE);
            FluidContainers.replaceHeld(player, hand, filled.container());
            hiss(level, pos);
        });
    }

    /** Containers that are either full or empty have to be emptied all at once. Others give as much as still fits. */
    private void empty(Level level, BlockPos pos, IFluidHandler tank, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        FluidStack gas = FluidContainers.contentsOf(held);
        if (!canBlow(gas)) return;
        int fitting = tank.fill(gas, FluidAction.SIMULATE);
        // Of a whole stack only full ones leave the hand.
        if (fitting < gas.getAmount() && held.getCount() != 1) return;
        FluidContainers.drain(held, fitting).ifPresent(rest -> {
            tank.fill(gas.copyWithAmount(fitting), FluidAction.EXECUTE);
            FluidContainers.replaceHeld(player, hand, rest);
            hiss(level, pos);
        });
    }

    private static void hiss(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1, 2);
    }

    /** Wrenches turn it by themselves. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return 0;
    }
}
