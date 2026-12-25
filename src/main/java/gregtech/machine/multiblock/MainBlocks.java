package gregtech.machine.multiblock;

import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** What all main blocks do. They share no base class, because large machines with recipes are basic machines as well. */
final class MainBlocks {
    private MainBlocks() {}

    /** Has to run before the block entity is gone. */
    static void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MultiblockMain main) {
            main.formation().release();
        }
    }

    /** What the magnifying glass tells. */
    static void tellFormation(UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof MultiblockMain main)) return;
        String result = main.formation().isFormed() ? "formed" : main.formation().check() ? "formed_now" : "not_formed";
        ToolTarget.tell(context, "multiblock." + result);
    }

    static boolean helpToBuild(ItemStack held, Level level, BlockPos pos, Player player) {
        return !level.isClientSide && level.getBlockEntity(pos) instanceof MultiblockMain main
                && MultiblockPartBlock.helpToBuild(main, held, player, pos);
    }
}
