package gregtech.machine.pipeline;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.pipe.item.ItemGateway;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

import java.util.List;

/**
 * One end of a long distance pipeline. At the start the pipeline goes on behind it, and at the other end it arrives in front.
 * The block behind that end gets whatever is put into the first one.
 */
public final class PipelineEndBlock extends MachineBlock implements ToolTarget, ItemGateway {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    private final boolean isForItems;

    public PipelineEndBlock(MachineDefinition definition, boolean isForItems) {
        super(definition);
        this.isForItems = isForItems;
    }

    public boolean isForItems() {
        return isForItems;
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, facingTowardsPlayer(context));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isForItems ? new ItemPipelineEndBlockEntity(pos, state) : new FluidPipelineEndBlockEntity(pos, state);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof PipelineEndBlockEntity<?> end)) return 0;
        if (tool == ToolTypes.SOFT_HAMMER) {
            end.search();
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        BlockPos sender = end.senderPos();
        if (sender != null) {
            ToolTarget.tell(context, "pipeline.is_target");
            ToolTarget.tell(context, "pipeline.sender", sender.getX(), sender.getY(), sender.getZ());
            return LOOKING;
        }
        ToolTarget.tell(context, end.target() != null ? "pipeline.has_target" : "pipeline.no_target");
        BlockPos target = end.targetPos();
        if (target != null) ToolTarget.tell(context, "pipeline.target", target.getX(), target.getY(), target.getZ());
        return LOOKING;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (String key : List.of("wrench", "soft_hammer", "magnifying_glass")) {
            lines.add(Component.translatable("tooltip.gregtech.hopper." + key).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
