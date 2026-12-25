package gregtech.tool;

import gregtech.block.tree.TreeLeavesBlock;
import gregtech.registry.GTTrees;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What branch cutters do: leaves give a sapling every time, but nothing else. */
public final class LeafTrimming {
    /** Oak leaves hold an apple instead of a sapling once in so many times. */
    private static final int LEAVES_PER_APPLE = 9;
    /** Leaves whose sapling has a name of its own. */
    private static final Map<Block, Item> SAPLINGS = Map.of(
            Blocks.MANGROVE_LEAVES, Items.MANGROVE_PROPAGULE,
            Blocks.AZALEA_LEAVES, Items.AZALEA,
            Blocks.FLOWERING_AZALEA_LEAVES, Items.FLOWERING_AZALEA);

    private LeafTrimming() {}

    public static void trim(BlockState state, RandomSource random, List<ItemStack> drops) {
        if (state.is(Blocks.VINE)) {
            replace(drops, Items.VINE);
        } else if (state.is(Blocks.OAK_LEAVES) && random.nextInt(LEAVES_PER_APPLE) == 0) {
            replace(drops, Items.APPLE);
        } else {
            saplingOf(state.getBlock()).ifPresent(sapling -> replace(drops, sapling));
        }
    }

    private static Optional<Item> saplingOf(Block leaves) {
        if (leaves instanceof TreeLeavesBlock) {
            return GTTrees.all().stream().filter(tree -> tree.leaves().get() == leaves).findFirst().map(tree -> tree.sapling().asItem());
        }
        if (SAPLINGS.containsKey(leaves)) return Optional.of(SAPLINGS.get(leaves));
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(leaves);
        if (!id.getPath().endsWith("_leaves")) return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(id.withPath(path -> path.replace("_leaves", "_sapling")));
    }

    private static void replace(List<ItemStack> drops, Item item) {
        drops.clear();
        drops.add(new ItemStack(item));
    }
}
