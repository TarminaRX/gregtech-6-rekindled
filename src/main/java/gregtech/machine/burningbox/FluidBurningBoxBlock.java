package gregtech.machine.burningbox;

import gregtech.machine.MachineDefinition;
import gregtech.machine.fuel.FuelTooltips;
import gregtech.machine.fuel.Fuels;
import gregtech.machine.fuel.TankAccess;
import gregtech.registry.GTBurners;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Burns either liquids or gas. Only a gas flame can be switched off, and it burns without smoke. */
public final class FluidBurningBoxBlock extends BurningBoxBlock implements ToolTarget {
    private static final int PARTICLE_CHANCE = 5;

    private final boolean isForGas;

    public FluidBurningBoxBlock(MachineDefinition definition, boolean isForGas) {
        super(definition);
        this.isForGas = isForGas;
    }

    public boolean isForGas() {
        return isForGas;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return FluidBurningBoxBlockEntity.create(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide && isForGas) return null;
        return createTickerHelper(type, GTBurners.FLUID_BURNING_BOX_ENTITY.get(), level.isClientSide
                ? (tickLevel, pos, tickState, box) -> BurningParticles.spawn(tickLevel, pos, tickState, PARTICLE_CHANCE)
                : (tickLevel, pos, tickState, box) -> box.tick());
    }

    @Override
    protected boolean isHot(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof FluidBurningBoxBlockEntity box && box.process().isHot();
    }

    /** The block state is what the lighter changes, but one that burns already has to know as well. */
    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        BlockState changed = super.getToolModifiedState(state, context, ability, simulate);
        if (changed != null && !simulate && ability == ItemAbilities.FIRESTARTER_LIGHT && !context.getLevel().isClientSide
                && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof FluidBurningBoxBlockEntity box) box.process().light();
        return changed;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof FluidBurningBoxBlockEntity box)) return 0;
        ToolTarget.tell(context, TankAccess.describe(box.process().tank()));
        return LOOKING;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FuelTooltips.addBurningBox(this, Fuels.BURN.map().displayName(), false, lines);
    }
}
