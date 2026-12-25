package gregtech.machine.extender;

import gregtech.energy.ElectricPort;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.rotation.RotationPort;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;

/** What is behind one side of a universal extender, for energy. */
record RelayedEnergy(ExtenderBlockEntity extender, Direction side) implements EnergyReceiver {
    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        EnergyReceiver receiver = extender.isRemoved() ? null : extender.energyBehind(side);
        return receiver == null ? 0 : receiver.insert(type, packetSize, packets, simulate);
    }

    /** Wires and axles also have to connect if the block behind it only gives energy. */
    @Override
    public boolean takes(EnergyType type) {
        BlockEntity behind = extender.isRemoved() ? null : extender.blockBehind(side);
        if (behind == null) return false;
        Direction sideBehind = extender.targetOf(side).getOpposite();
        if (type == EnergyType.ELECTRICITY && behind.getBlockState().getBlock() instanceof ElectricPort port) return port.hasTerminal(behind.getBlockState(), sideBehind);
        if (type == EnergyType.ROTATION && behind.getBlockState().getBlock() instanceof RotationPort port) return port.hasShaft(behind.getBlockState(), sideBehind);
        EnergyReceiver receiver = extender.energyBehind(side);
        return receiver != null && receiver.takes(type);
    }
}
