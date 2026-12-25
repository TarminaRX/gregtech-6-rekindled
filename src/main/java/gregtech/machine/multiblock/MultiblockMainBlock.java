package gregtech.machine.multiblock;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The main block of a large machine without recipes, such as a tank or a turbine. Its block entity has to be a
 * {@link MultiblockMainBlockEntity}. Those with recipes are a {@link LargeMachineBlock}.
 */
public abstract class MultiblockMainBlock extends MachineBlock implements ToolTarget {
    protected MultiblockMainBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public abstract MultiblockMainBlockEntity newBlockEntity(BlockPos pos, BlockState state);

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (tickLevel, pos, tickState, machine) -> ((MultiblockMainBlockEntity) machine).tick();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        MainBlocks.onRemove(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** The magnifying glass. Call it for all tools that do nothing else. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        MainBlocks.tellFormation(context);
        return LOOKING;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return MainBlocks.helpToBuild(held, level, pos, player) ? ItemInteractionResult.SUCCESS
                : super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    /** How to build it, and then what the machine does. */
    @Override
    public final void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        MultiblockTooltips.addStructure(definition(), lines);
        addDetails(stack, lines);
        MultiblockTooltips.addTools(lines);
        lines.add(MultiblockTooltips.line("facing", ChatFormatting.DARK_GRAY));
    }

    protected void addDetails(ItemStack stack, List<Component> lines) {}
}
