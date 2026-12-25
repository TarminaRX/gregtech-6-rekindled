package gregtech.tool;

import gregtech.GregTech;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Map;
import java.util.PriorityQueue;
import java.util.WeakHashMap;

/**
 * Leaves near a log that a player harvested decay within five seconds instead of whenever the game gets round to them. Each
 * one is looked at once, at a random moment; those that still hang on a trunk stay.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class LeafDecay {
    /** Setting: FastLeafDecay */
    static final boolean FAST_LEAF_DECAY = true;
    private static final int REACH = 7;
    private static final int LATEST = 100;
    /** How far a felled tree takes the caps of huge mushrooms along. */
    private static final int MUSHROOM_REACH = 4;

    private record Pending(BlockPos pos, long time) {}

    private static final Map<ServerLevel, PriorityQueue<Pending>> PENDING = new WeakHashMap<>();

    private LeafDecay() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onHarvest(BlockDropsEvent event) {
        if (event.getBreaker() instanceof Player && event.getState().is(BlockTags.LOGS)) hurry(event.getLevel(), event.getPos(), false);
    }

    /**
     * @param felled whether a tree was felled there. Then only what is above counts, and huge mushrooms and nether wart around
     *               the trunk fall with it
     */
    public static void hurry(ServerLevel level, BlockPos center, boolean felled) {
        if (!FAST_LEAF_DECAY) return;
        PriorityQueue<Pending> pending = PENDING.computeIfAbsent(level, key -> new PriorityQueue<>((a, b) -> Long.compare(a.time, b.time)));
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-REACH, felled ? 0 : -REACH, -REACH), center.offset(REACH, REACH, REACH))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            boolean near = Math.abs(pos.getX() - center.getX()) <= MUSHROOM_REACH && Math.abs(pos.getZ() - center.getZ()) <= MUSHROOM_REACH;
            if (state.getBlock() instanceof HugeMushroomBlock) {
                if (felled && near && pos.getY() == center.getY()) level.destroyBlock(pos, true);
            } else if (state.is(Blocks.NETHER_WART_BLOCK) || state.is(Blocks.SHROOMLIGHT)) {
                if (felled && near) level.destroyBlock(pos, true);
            } else if (state.getBlock() instanceof LeavesBlock) {
                pending.add(new Pending(pos.immutable(), level.getGameTime() + 1 + level.random.nextInt(LATEST)));
            }
        }
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        PriorityQueue<Pending> pending = PENDING.get(level);
        if (pending == null) return;
        while (!pending.isEmpty() && pending.peek().time <= level.getGameTime()) {
            BlockPos pos = pending.poll().pos;
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            // Leaves decide themselves whether they are cut off: they decay only then.
            if (state.getBlock() instanceof LeavesBlock) state.randomTick(level, pos, level.random);
        }
    }
}
