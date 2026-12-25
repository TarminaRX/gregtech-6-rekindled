package gregtech.block.building;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A block of construction foam, or one that can be covered with it. All of this is only called on the server. */
public interface Foamable {
    /** Whether a can sprays at the block itself. Otherwise the foam goes next to it, as with any wall. */
    default boolean takesFoam() {
        return true;
    }

    boolean hasFoam(Level level, BlockPos pos, BlockState state);

    /**
     * Covers the block with fresh foam.
     *
     * @param isOwned whether only that player can break it once it is dry
     */
    default boolean applyFoam(Level level, BlockPos pos, BlockState state, Player player, DyeColor color, boolean isOwned) {
        return false;
    }

    /** Hardens fresh foam, and returns whether there was any. */
    boolean dryFoam(Level level, BlockPos pos, BlockState state);

    /** Returns false if the player may not do that. */
    boolean removeFoam(Level level, BlockPos pos, BlockState state, Player player);
}
