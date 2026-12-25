package gregtech.tool;

import gregtech.tool.ToolProperties.Effect;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Fells the whole trunk above the block that is chopped, unless the player sneaks. That takes longer for higher trees. */
public final class Felling {
    private Felling() {}

    /** @return how much work it was, in units of {@link ToolProperties.Wear#perConversion} */
    public static int fell(BlockDropsEvent event, ItemStack tool, ToolProperties properties) {
        BlockState trunk = event.getState();
        if (!(event.getBreaker() instanceof Player player) || !fellsTree(player, trunk)) return 0;

        Level level = event.getLevel();
        long durability = ToolWear.maximum(tool) - ToolWear.current(tool);
        int wear = 0;
        // Every further block costs a little more than the one before.
        int wearOfNext = (int) Math.ceil(trunk.getDestroySpeed(level, event.getPos()) * properties.wear().perBlock());
        int height = trunkHeight(level, event.getPos(), trunk);
        int felled = 0;
        while (felled < height && wear < durability) {
            wear += ++wearOfNext;
            felled++;
        }
        // From the top, so what the tool cannot manage any more stays standing as a stump.
        for (int i = 0; i < felled; i++) level.destroyBlock(event.getPos().above(height - i), true);
        return wear;
    }

    /** Slows down chopping by the height of the tree. The tool itself does not know which block it is used on. */
    public static void slowDownByHeight(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (!(player.getMainHandItem().getItem() instanceof MaterialToolItem tool) || !tool.properties().has(Effect.FELLS_TREES)
                || !fellsTree(player, event.getState())) return;
        event.getPosition().ifPresent(pos -> {
            float work = 1;
            float workOfNext = 1;
            for (int i = trunkHeight(player.level(), pos, event.getState()); i > 0; i--) {
                workOfNext += 0.1F;
                work += workOfNext;
            }
            // Huge mushrooms are soft, but far wider than a tree.
            if (work > 2 && event.getState().getBlock() instanceof HugeMushroomBlock) work *= 8;
            event.setNewSpeed(event.getNewSpeed() / work);
        });
    }

    private static boolean fellsTree(Player player, BlockState state) {
        return !player.isShiftKeyDown() && state.is(ToolTypes.TREE_TRUNKS);
    }

    /** How many blocks of the same kind stand on top of a block. */
    private static int trunkHeight(Level level, BlockPos pos, BlockState trunk) {
        BlockPos.MutableBlockPos next = pos.mutable();
        int height = 0;
        while (level.getBlockState(next.move(0, 1, 0)).is(trunk.getBlock())) height++;
        return height;
    }
}
