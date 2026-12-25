package gregtech.machine.pipeline;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.RotationConverterBlock;
import gregtech.registry.GTPipelines;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Empties lakes in front of it. It is driven from behind, and gives away on the four other sides. */
public final class PumpBlock extends MachineBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty ACTIVE = RotationConverterBlock.ACTIVE;

    private final long input;

    public PumpBlock(MachineDefinition definition) {
        super(definition);
        input = definition.parameters().getLong("gt.input");
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    /** The size of the packets of rotation that it is made for. */
    public long input() {
        return input;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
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
        return new PumpBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTPipelines.PUMP_ENTITY.get(), (tickLevel, pos, tickState, pump) -> pump.tick());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(line("clears", ChatFormatting.AQUA));
        lines.add(line("input", ChatFormatting.GREEN, number(input), number(input / 2), number(input * 2)));
        lines.add(line("not_infinite", ChatFormatting.GOLD));
        lines.add(line("use_drain", ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.gregtech.hopper.wrench").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.pump." + key, values).withStyle(color);
    }

    private static String number(long number) {
        return String.format("%,d", number);
    }
}
