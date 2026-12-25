package gregtech.tool;

import gregtech.GregTech;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;

/** What everything that makes fire has in common: lighters, matches, and flint and tinder. */
public final class Sparks {
    private Sparks() {}

    /**
     * Lights a block, or the air next to it. The item in the hand has to be able to do {@code FIRESTARTER_LIGHT}.
     *
     * @return false if nothing there burns
     */
    public static boolean light(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TntBlock tnt) {
            tnt.onCaughtFire(state, level, pos, context.getClickedFace(), player);
            level.removeBlock(pos, false);
            return true;
        }
        BlockState lit = state.getToolModifiedState(context, ItemAbilities.FIRESTARTER_LIGHT, false);
        if (lit != null) {
            level.setBlock(pos, lit, Block.UPDATE_ALL_IMMEDIATE);
            return true;
        }
        // Our own machines answer for themselves, so nobody sets the kitchen on fire by missing the front of an oven.
        if (state.getBlock() instanceof EntityBlock && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(GregTech.MOD_ID)) return false;
        BlockPos next = pos.relative(context.getClickedFace());
        if (!level.getBlockState(next).isAir() || player != null && !player.mayUseItemAt(next, context.getClickedFace(), context.getItemInHand())) return false;
        level.setBlock(next, BaseFireBlock.getState(level, next), Block.UPDATE_ALL_IMMEDIATE);
        return true;
    }

    /** Whether something in front of the clicked side keeps a hand from getting there. */
    public static boolean isObstructed(UseOnContext context) {
        BlockPos next = context.getClickedPos().relative(context.getClickedFace());
        BlockState state = context.getLevel().getBlockState(next);
        if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof LadderBlock) return false;
        return state.isFaceSturdy(context.getLevel(), next, context.getClickedFace().getOpposite());
    }

    /** @return whether it is one */
    public static boolean lightCreeper(Entity entity) {
        if (!(entity instanceof Creeper creeper)) return false;
        playIgniting(entity.level(), entity.blockPosition());
        creeper.ignite();
        return true;
    }

    public static void playIgniting(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, 1);
    }
}
