package gregtech.pipe.item;

import gregtech.cover.Covers;
import gregtech.machine.MachineBlock;
import gregtech.machine.multiblock.MultiblockPartBlock;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/** A pipe for items. {@link ItemPipeBlockEntity} holds what is inside, and {@link ItemRouting} knows the way. */
public final class ItemPipeBlock extends ConnectorBlock {
    private static final long SWITCHING_EFFORT = 2500;

    private final ItemPipeType type;

    public ItemPipeBlock(ItemPipeType type) {
        super(MachineBlock.propertiesOf(type.definition()), type.size().diameter(), false);
        this.type = type;
    }

    public ItemPipeType type() {
        return type;
    }

    @Override
    protected boolean joins(ConnectorBlock other) {
        return other instanceof ItemPipeBlock;
    }

    /** Whatever has slots on that side. */
    @Override
    protected boolean canConnectTo(Level level, BlockPos neighbour, Direction side) {
        Block block = level.getBlockState(neighbour).getBlock();
        if (block instanceof ItemGateway || block instanceof MultiblockPartBlock) return true;
        IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, neighbour, side);
        return slots != null && slots.getSlots() > 0;
    }

    @Override
    protected MaterialToolItem connectingTool() {
        return GTTools.WRENCH.get();
    }

    /** It has no ticker, because {@link ItemPipeTicker} only looks at pipes that have something inside. */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ItemPipeBlockEntity(pos, state);
    }

    /** A monkey wrench says which way items may go, and a magnifying glass shows it. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        long effort = super.useTool(tool, context);
        if (effort > 0 || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ItemPipeBlockEntity pipe)) return effort;
        Direction side = WrenchItem.targetSide(context.getClickedFace(),
                context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos())));
        if (tool == ToolTypes.MONKEY_WRENCH) {
            if (context.getLevel().getBlockState(context.getClickedPos().relative(side)).getBlock() instanceof ItemPipeBlock) {
                ToolTarget.tell(context, "item_pipe.between_pipes");
                return 0;
            }
            pipe.setSwitch(side, pipe.switchOf(side).next());
            tell(context, pipe.switchOf(side));
            return SWITCHING_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS || Covers.at(pipe, side) != null) return 0;
        tell(context, pipe.switchOf(side));
        return LOOKING;
    }

    private static void tell(UseOnContext context, SideSwitch side) {
        ToolTarget.tell(context, side.isInputClosed() ? "item_pipe.input_off" : "item_pipe.input_on");
        ToolTarget.tell(context, side.isOutputClosed() ? "item_pipe.output_off" : "item_pipe.output_on");
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return context.isHoldingItem(GTTools.MONKEY_WRENCH.get()) ? Shapes.block() : super.getShape(state, level, pos, context);
    }

    /** Also called when a side was opened or closed, which may be good news for whatever is there. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (oldState.is(this)) for (Direction side : Direction.values()) ItemPipeBlockEntity.tellNeighbour(level, pos, side);
    }

    /** Two of three stacks do not survive an explosion. */
    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ItemPipeBlockEntity pipe) {
            StackLoss.explode(pipe.inventory(), level.random);
        }
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ItemPipeBlockEntity pipe) {
            StackLoss.drop(pipe.inventory(), level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.item_pipe.step_size", String.format("%,d", type.stepSize())).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.item_pipe.bandwidth", Component.literal(
                String.format("%,d/s", type.slots())).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.pipe.wrench").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tooltip.gregtech.item_pipe.input_side").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tooltip.gregtech.item_pipe.output_side").withStyle(ChatFormatting.DARK_GRAY));
    }
}
