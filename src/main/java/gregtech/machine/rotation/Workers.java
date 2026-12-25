package gregtech.machine.rotation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/** Who is still busy with a block, for blocks other than cranks that somebody goes on working at after one click. */
public final class Workers {
    private Workers() {}

    public static List<Player> at(Level level, BlockPos pos) {
        return LastClicks.playersAt(level, pos);
    }
}
