package gregtech.machine.rotation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Remembers which block every player clicked last. That is how the original knows who is still busy with something: a
 * player goes on until they click something else or walk away.
 */
public final class LastClicks {
    private static final double REACH = 6;
    private static final Map<Player, BlockPos> BY_PLAYER = new WeakHashMap<>();

    private LastClicks() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, PlayerInteractEvent.RightClickBlock.class, LastClicks::remember);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, PlayerInteractEvent.LeftClickBlock.class, LastClicks::remember);
        // Using an item in the air counts as a click somewhere else.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, PlayerInteractEvent.RightClickItem.class, LastClicks::remember);
    }

    private static void remember(PlayerInteractEvent event) {
        if (!event.getLevel().isClientSide) BY_PLAYER.put(event.getEntity(), event.getPos().immutable());
    }

    /** Everyone who clicked this block last and is still near it. */
    public static List<Player> playersAt(Level level, BlockPos pos) {
        return BY_PLAYER.entrySet().stream().filter(click -> click.getValue().equals(pos)).map(Map.Entry::getKey)
                .filter(player -> player.isAlive() && player.level() == level)
                .filter(player -> player.isCreative() || player.position().distanceToSqr(Vec3.atCenterOf(pos)) <= REACH * REACH)
                .toList();
    }
}
