package gregtech.food.sandwich;

import gregtech.GregTech;
import gregtech.registry.GTFood;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Starts sandwiches: a sneaking player puts down all the toast in their hand, up to 16 slices. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class ToastPlacing {
    private static final int TOAST = 14_002;
    private static final int TOASTED = 14_003;

    private ToastPlacing() {}

    @SubscribeEvent
    static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        boolean isToast = stack.is(GTFood.food(TOAST)) || stack.is(GTFood.food(TOASTED));
        Player player = event.getEntity();
        if (!isToast || !player.isSecondaryUseActive() || event.getHand() != InteractionHand.MAIN_HAND) return;

        Level level = event.getLevel();
        BlockPos clicked = event.getPos();
        BlockPos pos = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(event.getHitVec().getDirection());
        BlockState state = GTFood.SANDWICH_BLOCK.get().defaultBlockState();
        if (!level.isInWorldBounds(pos) || !level.getBlockState(pos).canBeReplaced() || !SandwichBlock.hasGround(level, pos)
                || !level.isUnobstructed(state, pos, CollisionContext.of(player)) || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, event.getHitVec().getDirection(), stack)) return;
        if (!level.isClientSide && !place(level, pos, state, player, stack, event)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    private static boolean place(Level level, BlockPos pos, BlockState state, Player player, ItemStack stack, PlayerInteractEvent.RightClickBlock event) {
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        int used = Math.min(Sandwich.MOST, stack.getCount());
        level.setBlockAndUpdate(pos, state);
        if (level.getBlockEntity(pos) instanceof SandwichBlockEntity sandwich) sandwich.setSandwich(Sandwich.of(stack.copyWithCount(used)));
        if (EventHooks.onBlockPlace(player, snapshot, event.getHitVec().getDirection())) {
            snapshot.restore();
            return false;
        }
        SoundType sound = state.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        stack.consume(used, player);
        return true;
    }
}
