package gregtech.machine.crucible;

import gregtech.material.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** A block that catches molten metal from a faucet above it. */
public interface MetalReceiver {
    /** @return how much of it was taken, see {@link MetalTaker} */
    long catchMetal(Level level, BlockPos pos, Material material, long available, long temperature);
}
