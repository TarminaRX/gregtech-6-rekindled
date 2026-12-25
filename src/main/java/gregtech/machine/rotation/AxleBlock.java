package gregtech.machine.rotation;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.ConnectorFoam;
import gregtech.registry.GTRotation;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Carries rotation in a straight line. {@link AxleBlockEntity} does the work. */
public final class AxleBlock extends ConnectorBlock {
    public static final EnumProperty<AxleRotation> ROTATION = EnumProperty.create("rotation", AxleRotation.class);

    private final AxleType type;

    public AxleBlock(AxleType type) {
        super(MachineBlock.propertiesOf(type.definition()), type.size().diameter(), false);
        this.type = type;
        registerDefaultState(defaultBlockState().setValue(ROTATION, AxleRotation.NONE));
    }

    public AxleType type() {
        return type;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROTATION);
    }

    @Override
    protected boolean joins(ConnectorBlock other) {
        return other instanceof AxleBlock;
    }

    @Override
    protected boolean canConnectTo(Level level, BlockPos neighbour, Direction side) {
        BlockState state = level.getBlockState(neighbour);
        if (state.getBlock() instanceof RotationPort port) return port.hasShaft(state, side);
        EnergyReceiver receiver = level.getCapability(GTCapabilities.ENERGY_RECEIVER, neighbour, side);
        return receiver != null && receiver.takes(EnergyType.ROTATION);
    }

    /** It only goes straight on, so it lets go of everything that is not in line. */
    @Override
    protected void beforeConnecting(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        for (Direction other : Direction.values()) {
            if (other.getAxis() != side.getAxis() && isConnected(state, other)) disconnect(level, pos, other);
        }
    }

    @Override
    protected MaterialToolItem connectingTool() {
        return GTTools.WRENCH.get();
    }

    /** An axle is a single box, unlike a pipe with its arms. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getBlockSupportShape(state, level, pos);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AxleBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, GTRotation.AXLE_ENTITY.get(), (tickLevel, pos, tickState, axle) -> axle.tick());
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return ConnectorFoam.at(level, pos) == null ? type.flammability() : 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return ConnectorFoam.at(level, pos) == null ? type.flammability() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        RotationTooltips.addAxle(type, lines);
    }
}
