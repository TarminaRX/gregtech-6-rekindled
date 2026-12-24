package gregtech.block.tree;

import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.util.RandomSource;

/** Puts a grown tree into the world. */
@FunctionalInterface
public interface TreeShape {
    /** @return false if there is no room for it. Nothing has changed then */
    boolean grow(GrowingSpace space, TreeBlocks blocks, RandomSource random);
}
