package gregtech.block.misc.portal;

import gregtech.energy.ElectricPort;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.rotation.RotationPort;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** What takes energy behind the other end of a portal. */
record PortalEnergy(MiniPortalBlockEntity portal, Direction side) implements EnergyReceiver {
    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        return portal.isRemoved() ? 0 : portal.withEnergyBehind(side, 0L, receiver -> receiver.insert(type, packetSize, packets, simulate));
    }

    /** Wires and axles also have to connect if the block at the other end only gives energy. */
    @Override
    public boolean takes(EnergyType type) {
        BlockState behind = portal.isRemoved() ? null : portal.stateBehind(side);
        if (behind == null) return false;
        if (type == EnergyType.ELECTRICITY && behind.getBlock() instanceof ElectricPort port) return port.hasTerminal(behind, side);
        if (type == EnergyType.ROTATION && behind.getBlock() instanceof RotationPort port) return port.hasShaft(behind, side);
        return portal.withEnergyBehind(side, false, receiver -> receiver.takes(type));
    }
}
