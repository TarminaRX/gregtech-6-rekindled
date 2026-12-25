package gregtech.tool;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Shears sheep and the like, cuts tripwires without setting them off, and vines in one piece. Blocks take them for a knife. */
public final class ScissorsItem extends MaterialToolItem {
    private static final long SHEARING_WEAR = 20;
    private static final long TRIPWIRE_WEAR = 100;

    public ScissorsItem() {
        super(ToolTypes.SCISSORS);
    }

    @Override
    protected ToolProperties usedAs() {
        return ToolTypes.KNIFE;
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        if (!event.getState().is(Blocks.VINE)) return 0;
        drops.clear();
        drops.add(new ItemStack(Blocks.VINE));
        return 0;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack tool, Player player, LivingEntity target, InteractionHand hand) {
        // Players of creative mode get a copy of the stack here.
        return shear(player.getItemInHand(hand), player, target) ? InteractionResult.sidedSuccess(player.level().isClientSide) : InteractionResult.PASS;
    }

    /** Hitting them does the same as a right click, and does not hurt. */
    @Override
    public boolean onLeftClickEntity(ItemStack tool, Player player, Entity entity) {
        return shear(tool, player, entity);
    }

    private static boolean shear(ItemStack tool, Player player, Entity entity) {
        if (!(entity instanceof IShearable shearable)) return false;
        Level level = entity.level();
        BlockPos pos = entity.blockPosition();
        if (!shearable.isShearable(player, tool, level, pos)) return false;
        if (level.isClientSide) return true;
        for (ItemStack drop : shearable.onSheared(player, tool, level, pos)) {
            if (!player.getInventory().add(drop)) player.drop(drop, false);
        }
        ToolWear.addAndBreak(tool, SHEARING_WEAR, player);
        return true;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.TRIPWIRE) || !(context.getPlayer() instanceof ServerPlayer player)) return super.onItemUseFirst(tool, context);
        level.setBlock(pos, state.setValue(TripWireBlock.DISARMED, true), Block.UPDATE_INVISIBLE);
        level.destroyBlock(pos, true, player);
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1, 1);
        ToolWear.addAndBreak(tool, TRIPWIRE_WEAR, player);
        return InteractionResult.SUCCESS;
    }
}
