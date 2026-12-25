package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockMainBlock;
import gregtech.machine.multiblock.MultiblockTooltips;
import gregtech.machine.multiblock.process.LogisticsCoreProcess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** The main block of a logistics core, in the middle of any of its sides. A click tells what the core can do. */
public final class LogisticsCoreBlock extends MultiblockMainBlock {
    public LogisticsCoreBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public DirectionProperty facingProperty() {
        return BlockStateProperties.FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(facingProperty(), facingTowardsPlayer(context));
    }

    @Override
    public LogisticsCoreBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LogisticsCoreBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LogisticsCoreBlockEntity core && core.formation().isFormed()) {
            core.describe().forEach(line -> player.displayClientMessage(line, false));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        var input = LogisticsCoreProcess.INPUT;
        lines.add(MultiblockTooltips.line("input", ChatFormatting.GREEN,
                input.recommended(), EnergyType.ELECTRICITY.unit(), input.minimum(), input.maximum()));
        lines.add(MultiblockTooltips.line("facing", ChatFormatting.DARK_GRAY));
    }
}
