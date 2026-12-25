package gregtech.wire.laser;

import gregtech.cover.CoverAccess;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineDefinition;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.ElectricConverterBlock;
import gregtech.machine.extender.Neighbour;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Carries the light of lasers around corners, as much as there is and without any loss. It never ticks. */
public final class LaserWireBlock extends ConnectorBlock {
    private static final int WIDTH = 6;

    private final MachineDefinition definition;

    public LaserWireBlock(MachineDefinition definition) {
        super(Properties.of().mapColor(MapColor.METAL).sound(SoundType.STONE).requiresCorrectToolForDrops()
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false), WIDTH, false);
        this.definition = definition;
    }

    public MachineDefinition definition() {
        return definition;
    }

    @Override
    protected boolean joins(ConnectorBlock other) {
        return other instanceof LaserWireBlock;
    }

    @Override
    protected MaterialToolItem connectingTool() {
        return GTTools.WIRE_CUTTER.get();
    }

    /** Anything that takes or gives light on that side. A wire behind a universal extender connects back. */
    @Override
    protected boolean canConnectTo(Level level, BlockPos neighbour, Direction side) {
        Neighbour next = Neighbour.enter(level, neighbour, side);
        BlockState state = level.getBlockState(next.pos());
        if (next.block() instanceof LaserWireBlockEntity wire) {
            if (!CoverAccess.allowsConnecting(wire, next.side())) return false;
            if (!isConnected(state, next.side())) level.setBlock(next.pos(), withConnection(state, next.side(), true), Block.UPDATE_ALL);
            return true;
        }
        if (next.block() != null && givesLight(state, next.side())) return true;
        EnergyReceiver receiver = level.getCapability(GTCapabilities.ENERGY_RECEIVER, neighbour, side);
        if (receiver != null && receiver.takes(EnergyType.LIGHT)) return true;
        return !next.pos().equals(neighbour) && next.block() == null && level.isLoaded(next.pos()) && (state.isAir() || state.getBlock() instanceof LiquidBlock);
    }

    /** Whether a laser shines out of this side. */
    private static boolean givesLight(BlockState state, Direction side) {
        return state.getBlock() instanceof ElectricConverterBlock machine && machine.kind() == ConverterKind.LASER
                && state.getValue(ElectricConverterBlock.FACING) == side;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LaserWireBlockEntity(pos, state);
    }
}
