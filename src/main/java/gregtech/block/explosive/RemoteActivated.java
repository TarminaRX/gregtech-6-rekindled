package gregtech.block.explosive;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** A block that a remote activator can be linked to. */
public interface RemoteActivated {
    /** @return whether the remote should remember it any longer */
    boolean activateRemotely(Level level, BlockPos pos);
}
