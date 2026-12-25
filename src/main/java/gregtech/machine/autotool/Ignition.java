package gregtech.machine.autotool;

import gregtech.machine.burningbox.BurningBoxBlock;
import gregtech.machine.burningbox.Flames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;

/** A spark that nobody holds. */
final class Ignition {
    private Ignition() {}

    /**
     * Lights a block, or the place itself if there is nothing in the way.
     *
     * @param side the side of the block that the spark is at
     * @return whether something burns now
     */
    static boolean light(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TntBlock tnt) {
            tnt.onCaughtFire(state, level, pos, side, null);
            level.removeBlock(pos, false);
            return true;
        }
        // A burning box can be lit from everywhere this way.
        Direction face = state.getBlock() instanceof BurningBoxBlock ? state.getValue(BurningBoxBlock.FACING) : side;
        UseOnContext spark = new UseOnContext(level, null, InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL),
                new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
        BlockState lit = state.getToolModifiedState(spark, ItemAbilities.FIRESTARTER_LIGHT, false);
        if (lit == null) return Flames.light(level, pos, false);
        level.setBlock(pos, lit, Block.UPDATE_ALL_IMMEDIATE);
        return true;
    }
}
