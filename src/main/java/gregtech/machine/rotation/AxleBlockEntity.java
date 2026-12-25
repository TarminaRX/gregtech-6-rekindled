package gregtech.machine.rotation;

import gregtech.cover.Gauge;
import gregtech.cover.ProgressSource;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * One piece of an axle.
 *
 * <p>Rotation goes through a whole line of them at once, and only counts as used if something at the other end takes it.
 * How it turns is part of the block state, so clients and saved worlds know it without anything else.
 */
public final class AxleBlockEntity extends RotatingBlockEntity implements ProgressSource {
    /** One end of an axle. */
    private record End(AxleBlockEntity axle, Direction side) implements EnergyReceiver {
        @Override
        public long insert(EnergyType type, long speed, long packets, boolean simulate) {
            if (type != EnergyType.ROTATION || speed == 0 || !axle.isConnected(side)) return 0;
            return simulate ? packets : turn(axle, side, speed, packets);
        }
    }

    private final AxleLoad load;
    private final Map<Direction, End> ends = new EnumMap<>(Direction.class);
    private long lastTick;

    public AxleBlockEntity(BlockPos pos, BlockState state) {
        super(GTRotation.AXLE_ENTITY.get(), pos, state);
        AxleType type = ((AxleBlock) state.getBlock()).type();
        load = new AxleLoad(type.maximumSpeed(), type.maximumPower());
        AxleRotation rotation = state.getValue(AxleBlock.ROTATION);
        load.load(rotation != AxleRotation.NONE, rotation == AxleRotation.COUNTERCLOCKWISE);
        for (Direction side : Direction.values()) ends.put(side, new End(this, side));
    }

    public EnergyReceiver energyReceiver(Direction side) {
        return ends.get(side);
    }

    /** What went through in the last tick, in RU. */
    public long energyLastTick() {
        return load.energyLastTick();
    }

    /** In packets, of all that it can carry. */
    @Override
    public Gauge progress() {
        return new Gauge(load.powerLastTick(), ((AxleBlock) getBlockState().getBlock()).type().maximumPower());
    }

    private boolean isConnected(Direction side) {
        return ConnectorBlock.isConnected(getBlockState(), side);
    }

    /** One that is new, or in a chunk at the edge of the loaded area, does not move. */
    private boolean canTurn() {
        return load.isReady() && level.getGameTime() - lastTick <= 1;
    }

    void tick() {
        lastTick = level.getGameTime();
        load.tick();
        show(getBlockState().setValue(AxleBlock.ROTATION, AxleRotation.of(load)));
    }

    /**
     * Turns a line of axles from one end.
     *
     * @param side the side of the first one that something drives
     * @return how many of the packets were used
     */
    private static long turn(AxleBlockEntity first, Direction side, long speed, long packets) {
        List<AxleBlockEntity> line = new ArrayList<>();
        long used = turnWhatIsAtTheEnd(first, side, speed, packets, line);
        // An axle that breaks uses up everything, which the ones before it have to carry as well.
        for (AxleBlockEntity axle : line.reversed()) {
            if (!axle.load.carry(speed, used)) {
                axle.breakApart();
                used = packets;
            }
        }
        return used;
    }

    /** @param line collects all axles that were turned on the way */
    private static long turnWhatIsAtTheEnd(AxleBlockEntity first, Direction side, long speed, long packets, List<AxleBlockEntity> line) {
        Direction ahead = side.getOpposite();
        boolean fromAbove = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        AxleBlockEntity axle = first;
        while (axle.canTurn()) {
            line.add(axle);
            if (!axle.load.turn(fromAbove, speed)) return packets;
            if (!axle.isConnected(ahead)) return 0;
            EnergyReceiver next = axle.neighbours().get(ahead);
            if (next == null) return 0;
            if (!(next instanceof End(AxleBlockEntity nextAxle, Direction nextSide))) {
                return next.insert(EnergyType.ROTATION, speed, packets, false);
            }
            if (!nextAxle.isConnected(nextSide)) return 0;
            axle = nextAxle;
        }
        return 0;
    }

    /** It turned too fast or had to carry too much. It comes off and can be put back. */
    private void breakApart() {
        if (isRemoved()) return;
        playSound(SoundEvents.ITEM_BREAK);
        Block.popResource(level, worldPosition, getBlockState().getBlock().asItem().getDefaultInstance());
        level.removeBlock(worldPosition, false);
    }
}
