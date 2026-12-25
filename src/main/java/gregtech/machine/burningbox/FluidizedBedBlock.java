package gregtech.machine.burningbox;

import gregtech.machine.MachineDefinition;
import gregtech.machine.fuel.FuelTooltips;
import gregtech.machine.fuel.TankAccess;
import gregtech.recipe.FluidizedBedFuels;
import gregtech.registry.GTBurners;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Burns the dust of coal in molten calcite. Its front is closed while it burns. */
public final class FluidizedBedBlock extends BurningBoxBlock implements ToolTarget {
    private static final int PARTICLE_CHANCE = 4;

    public FluidizedBedBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidizedBedBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, GTBurners.FLUIDIZED_BED_ENTITY.get(), level.isClientSide
                ? (tickLevel, pos, tickState, box) -> BurningParticles.spawn(tickLevel, pos, tickState, PARTICLE_CHANCE)
                : (tickLevel, pos, tickState, box) -> box.tick());
    }

    /** Unlike all others, it is as easy to pick up as ever. */
    @Override
    protected int burningHardness() {
        return 1;
    }

    @Override
    protected ItemInteractionResult useItemOnFront(Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FluidizedBedBlockEntity box) box.useItem(player, hand);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useEmptyHandOnFront(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FluidizedBedBlockEntity box) box.useEmptyHand(player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof FluidizedBedBlockEntity box)) return 0;
        ToolTarget.tell(context, TankAccess.describe(box.tank()));
        return LOOKING;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FuelTooltips.addBurningBox(this, FluidizedBedFuels.FUELS.settings().displayName(), true, lines);
    }
}
