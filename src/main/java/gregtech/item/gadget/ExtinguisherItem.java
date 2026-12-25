package gregtech.item.gadget;

import gregtech.block.building.FoamCanItem;
import gregtech.machine.GTItemAbilities;
import gregtech.tool.Sparks;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.ItemAbility;

/** Puts out machines, fires and everybody who burns. Blazes do not like it at all. */
public final class ExtinguisherItem extends FoamCanItem {
    /** For each fire, in tenths of a use. */
    private static final int COST = 10;
    private static final float DAMAGE_TO_BLAZES = 10;

    public ExtinguisherItem() {
        super(null);
    }

    @Override
    public boolean canPerformAction(ItemStack can, ItemAbility ability) {
        return ability == GTItemAbilities.EXTINGUISH;
    }

    @Override
    protected int spray(ItemStack can, UseOnContext context, Player player, int left) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        int used = !Sparks.isObstructed(context) && putOut(context, player) ? COST : putOutAround(level, pos.relative(context.getClickedFace()), player, left);
        if (used > 0) {
            level.playSound(null, pos, SoundEvents.POWDER_SNOW_BREAK, SoundSource.BLOCKS, 1, 2);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1, 1.5F);
        }
        return used;
    }

    /** The block itself, such as a burning box. */
    private static boolean putOut(UseOnContext context, Player player) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (CampfireBlock.isLitCampfire(state)) {
            CampfireBlock.dowse(player, level, pos, state);
            return level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, false));
        }
        if (state.getBlock() instanceof AbstractCandleBlock && AbstractCandleBlock.isLit(state)) {
            AbstractCandleBlock.extinguish(player, state, level, pos);
            return true;
        }
        BlockState result = state.getToolModifiedState(context, GTItemAbilities.EXTINGUISH, false);
        return result != null && result != state && level.setBlock(pos, result, Block.UPDATE_ALL_IMMEDIATE);
    }

    private static int putOutAround(Level level, BlockPos center, Player player, int left) {
        int used = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (used + COST > left) return used;
            if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock && level.removeBlock(pos, false)) used += COST;
        }
        for (Entity entity : level.getEntities((Entity) null, new AABB(center).inflate(2), found -> found instanceof Blaze || found.isOnFire())) {
            if (used + COST > left) return used;
            if (entity instanceof Blaze) entity.hurt(level.damageSources().playerAttack(player), DAMAGE_TO_BLAZES);
            else entity.clearFire();
            used += COST;
        }
        return used;
    }
}
