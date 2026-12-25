package gregtech.machine.electric;

import gregtech.energy.ElectricPort;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.processing.PacketLimits;
import gregtech.registry.GTPowerItems;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One end of a long distance wire. The first one takes current in front and has the wire behind it. The wire arrives in front of
 * the second one, which gives the current behind it.
 */
public final class LongDistanceTransformerBlock extends MachineBlock implements ToolTarget, ElectricPort {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<LongDistanceActivity> ACTIVITY = EnumProperty.create("activity", LongDistanceActivity.class);

    public LongDistanceTransformerBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(ACTIVITY, LongDistanceActivity.NONE));
    }

    PacketLimits input() {
        return PacketLimits.around(definition().parameters().getLong("gt.input"));
    }

    PacketLimits output() {
        return PacketLimits.around(definition().parameters().getLong("gt.output"));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVITY);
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
    public boolean hasTerminal(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LongDistanceTransformerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTPowerItems.LONG_DISTANCE_TRANSFORMER_ENTITY.get(),
                (tickLevel, pos, tickState, transformer) -> transformer.tick());
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof LongDistanceTransformerBlockEntity transformer)) return 0;
        if (tool == ToolTypes.SOFT_HAMMER) {
            transformer.search();
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        BlockPos sender = transformer.senderPos();
        if (sender != null) {
            ToolTarget.tell(context, "pipeline.is_target");
            ToolTarget.tell(context, "pipeline.sender", sender.getX(), sender.getY(), sender.getZ());
            return LOOKING;
        }
        ToolTarget.tell(context, transformer.target() != null ? "pipeline.has_target" : "pipeline.no_target");
        BlockPos target = transformer.targetPos();
        if (target != null) ToolTarget.tell(context, "pipeline.target", target.getX(), target.getY(), target.getZ());
        return LOOKING;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        ElectricTooltips.addLongDistanceTransformer(input(), output(), lines);
    }
}
