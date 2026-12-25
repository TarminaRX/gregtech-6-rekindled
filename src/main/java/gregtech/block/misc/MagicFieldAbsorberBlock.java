package gregtech.block.misc;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTMiscBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** Draws energy out of a dragon egg or a head on top of it. The trophies of Twilight Forest do not exist without that mod. */
public final class MagicFieldAbsorberBlock extends MachineBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING_HOPPER;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public MagicFieldAbsorberBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(ACTIVE, false));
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
        Direction front = facingTowardsPlayer(context);
        return defaultBlockState().setValue(FACING, front == Direction.UP ? Direction.DOWN : front);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MagicFieldAbsorberBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTMiscBlocks.MAGIC_FIELD_ABSORBER_ENTITY.get(), (tickLevel, pos, tickState, absorber) -> absorber.tick());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, movedByPiston);
        if (level.getBlockEntity(pos) instanceof MagicFieldAbsorberBlockEntity absorber) absorber.lookUp();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.magic_field_absorber").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.magic_field_absorber.output", MagicFieldAbsorberBlockEntity.STRONGEST).withStyle(ChatFormatting.RED));
    }
}
