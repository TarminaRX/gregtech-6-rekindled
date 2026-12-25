package gregtech.machine.autotool;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import gregtech.machine.electric.Sides;
import gregtech.machine.fuel.FuelTooltips;
import gregtech.registry.GTBurners;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Hammers on an anvil or smashes blocks, driven by an engine behind it. It explodes if the engine is too strong. */
public final class AutoHammerBlock extends AutoToolBlock {
    public AutoHammerBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutoHammerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTBurners.AUTOMATIC_HAMMER_ENTITY.get(),
                (tickLevel, pos, tickState, hammer) -> hammer.tick());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FuelTooltips.addAutomaticTool("hammer", quality(), EnergyType.PISTON, new AutoHammerProcess(input()).minimum(), input(), Sides.BACK, lines);
    }
}
