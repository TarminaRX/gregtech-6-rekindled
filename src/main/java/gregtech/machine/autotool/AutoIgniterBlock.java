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

/** Lights the machine in front of it, or the air there, as long as it has electricity. */
public final class AutoIgniterBlock extends AutoToolBlock {
    public AutoIgniterBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutoIgniterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTBurners.AUTOMATIC_IGNITER_ENTITY.get(),
                (tickLevel, pos, tickState, igniter) -> igniter.tick());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FuelTooltips.addAutomaticTool("igniter", quality(), EnergyType.ELECTRICITY, input() / 2, input(), Sides.ANY_BUT_FRONT, lines);
    }
}
