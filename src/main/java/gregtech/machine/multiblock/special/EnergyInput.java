package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Takes a single kind of energy. Wires and axles stay connected to it when it is full. */
record EnergyInput(EnergyType type, Taker taker) implements EnergyReceiver {
    interface Taker {
        /** @return how many packets were used */
        long insert(long size, long packets, boolean simulate);
    }

    /** One that explodes if a packet is too strong, unless it is full and does not take any. */
    static EnergyInput exploding(BlockEntity machine, EnergyType type, long strongest, float explosion, Taker taker) {
        return new EnergyInput(type, (size, packets, simulate) -> {
            long used = taker.insert(size, packets, simulate);
            if (!simulate && used > 0 && Math.abs(size) > strongest) explode(machine, explosion);
            return used;
        });
    }

    private static void explode(BlockEntity machine, float strength) {
        Level level = machine.getLevel();
        BlockPos pos = machine.getBlockPos();
        level.removeBlock(pos, false);
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, strength, Level.ExplosionInteraction.BLOCK);
    }

    @Override
    public long insert(EnergyType offered, long packetSize, long packets, boolean simulate) {
        return offered == type ? taker.insert(packetSize, packets, simulate) : 0;
    }

    @Override
    public boolean takes(EnergyType offered) {
        return offered == type;
    }
}
