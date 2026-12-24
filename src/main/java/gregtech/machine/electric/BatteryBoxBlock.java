package gregtech.machine.electric;

import gregtech.energy.ElectricPort;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Charges and empties the batteries in it. Current comes out in front, and goes in on all other sides. */
public final class BatteryBoxBlock extends MachineBlock implements ElectricPort {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Activity> ACTIVITY = ElectricTransformerBlock.ACTIVITY;

    public BatteryBoxBlock(MachineDefinition definition) {
        super(definition);
        var parameters = definition.parameters();
        if (parameters.getLong("gt.input") != parameters.getLong("gt.output")) {
            throw new IllegalStateException(definition.displayName() + " changes the voltage, which only transformers do");
        }
        registerDefaultState(defaultBlockState().setValue(ACTIVITY, Activity.NONE));
    }

    /** An empty one of this kind. */
    public BatteryBoxProcess createProcess() {
        return new BatteryBoxProcess(voltage(), slots());
    }

    long voltage() {
        return definition().parameters().getLong("gt.input");
    }

    public int slots() {
        return definition().parameters().getInt("gt.invsize");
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
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BatteryBoxBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTElectric.BATTERY_BOX_ENTITY.get(),
                (tickLevel, pos, tickState, box) -> box.tick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BatteryBoxBlockEntity box) player.openMenu(box, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        ElectricTooltips.addBatteryBox(voltage(), createProcess(), lines);
    }
}
