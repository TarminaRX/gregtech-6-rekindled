package gregtech.logistics;

import gregtech.cover.CoverAccess;
import gregtech.logistics.LogisticsNodes.Neighbour;
import gregtech.machine.MachineDefinition;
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

/** Connects everything in a logistics network with its core. What passes through it cannot be seen. */
public final class LogisticsWireBlock extends ConnectorBlock {
    private static final int WIDTH = 6;

    private final MachineDefinition definition;

    public LogisticsWireBlock(MachineDefinition definition) {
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
        return other instanceof LogisticsWireBlock;
    }

    @Override
    protected MaterialToolItem connectingTool() {
        return GTTools.WIRE_CUTTER.get();
    }

    /** This also looks through universal extenders. A wire behind one connects back, as if they touched each other. */
    @Override
    protected boolean canConnectTo(Level level, BlockPos neighbour, Direction side) {
        Neighbour next = LogisticsNodes.enter(level, neighbour, side);
        if (next.block() instanceof LogisticsWireBlockEntity wire) {
            if (!CoverAccess.allowsConnecting(wire, next.side())) return false;
            BlockState state = wire.getBlockState();
            if (!isConnected(state, next.side())) level.setBlock(next.pos(), withConnection(state, next.side(), true), Block.UPDATE_ALL);
            return true;
        }
        if (LogisticsNodes.connects(next.block(), next.side())) return true;
        if (next.pos().equals(neighbour) || !level.isLoaded(next.pos())) return false;
        BlockState behind = level.getBlockState(next.pos());
        return behind.isAir() || behind.getBlock() instanceof LiquidBlock;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LogisticsWireBlockEntity(pos, state);
    }
}
