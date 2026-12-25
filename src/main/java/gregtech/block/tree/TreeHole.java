package gregtech.block.tree;

import gregtech.registry.GTFluids;
import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Optional;

/** Holes in trees that something seeps out of, as long as the tree has enough leaves. */
public enum TreeHole {
    /** Made by nature. A tree has 86 leaves around its trunk at most. The original also has liquid resin, but only together with another mod. */
    RUBBER(TreeTypes.RUBBER, 60, 260, 9) {
        @Override
        boolean hasLeaves(int x, int y, int z) {
            return x == 0 && z == 0 ? y == 0 || y == 1 : RubberTreeShape.hasLeaves(x, z, -y);
        }

        @Override
        public ItemStack resin() {
            return GTTrees.RUBBER_RESIN.toStack();
        }
    },
    /** Drilled by hand, like the next one. 306 leaves at most. */
    MAPLE(TreeTypes.MAPLE, 250, 560, 11) {
        @Override
        boolean hasLeaves(int x, int y, int z) {
            return Crowns.maple(x, y, z);
        }

        @Override
        public FluidStack sap() {
            return new FluidStack(GTFluids.get("maplesap"), SAP);
        }
    },
    /** 271 leaves at most. */
    RAINBOWOOD(TreeTypes.RAINBOWOOD, 250, 420, 11) {
        @Override
        boolean hasLeaves(int x, int y, int z) {
            return Crowns.round(x, y, z);
        }

        @Override
        public FluidStack sap() {
            return new FluidStack(GTFluids.get("rainbowsap"), SAP);
        }
    };

    private static final int SAP = 250;

    private final TreeType tree;
    private final int leavesForNothing;
    private final int chance;
    private final int highestLogAbove;

    /**
     * @param leavesForNothing more leaves than these are needed, and every further one helps
     * @param chance           one further leaf has a chance of one in so many
     */
    TreeHole(TreeType tree, int leavesForNothing, int chance, int highestLogAbove) {
        this.tree = tree;
        this.leavesForNothing = leavesForNothing;
        this.chance = chance;
        this.highestLogAbove = highestLogAbove;
    }

    /** Whether a healthy tree has leaves at a place relative to the first block above its trunk. */
    abstract boolean hasLeaves(int x, int y, int z);

    public TreeType tree() {
        return tree;
    }

    /** What anyone can take out with bare hands, or an empty stack. */
    public ItemStack resin() {
        return ItemStack.EMPTY;
    }

    /** What needs a container, or an empty stack. */
    public FluidStack sap() {
        return FluidStack.EMPTY;
    }

    /** The hole in a log of a tree, if drilling one makes sense. */
    static Optional<TreeHole> drilledInto(TreeType tree) {
        return tree == TreeTypes.MAPLE ? Optional.of(MAPLE) : tree == TreeTypes.RAINBOWOOD ? Optional.of(RAINBOWOOD) : Optional.empty();
    }

    boolean fillsUp(Level level, BlockPos hole) {
        int leaves = countLeaves(level, hole);
        return leaves > leavesForNothing && level.random.nextInt(chance) < leaves - leavesForNothing;
    }

    /** Leaves that players have placed do not count, and neither do those of other trees. */
    int countLeaves(Level level, BlockPos hole) {
        TreeBlocks blocks = GTTrees.get(tree);
        BlockPos top = hole.above();
        for (int i = 0; i < highestLogAbove && blocks.isTrunk(level.getBlockState(top)); i++) top = top.above();

        int leaves = 0;
        for (BlockPos pos : BlockPos.betweenClosed(top.offset(-Crown.WIDEST, Crown.LOWEST, -Crown.WIDEST), top.offset(Crown.WIDEST, Crown.HIGHEST, Crown.WIDEST))) {
            int x = pos.getX() - top.getX();
            int y = pos.getY() - top.getY();
            int z = pos.getZ() - top.getZ();
            if (x == 0 && z == 0 && y < 0 || !hasLeaves(x, y, z)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(blocks.leaves().get()) && !state.getValue(TreeLeavesBlock.PERSISTENT)) leaves++;
        }
        return leaves;
    }
}
