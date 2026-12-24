package gregtech.block;

import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Keeps the experience of ores when they are mined with silk touch, as in the original mod. */
public final class OreExperience {
    private OreExperience() {}

    /** Enchantments have already changed the amount by now, so this replaces it with the one from the block. */
    public static void ignoreEnchantments(BlockDropsEvent event) {
        BlockState state = event.getState();
        if (!(state.getBlock() instanceof OreBlock) && !(state.getBlock() instanceof FallingOreBlock)) return;
        event.setDroppedExperience(state.getExpDrop(
                event.getLevel(), event.getPos(), event.getBlockEntity(), event.getBreaker(), event.getTool()));
    }
}
