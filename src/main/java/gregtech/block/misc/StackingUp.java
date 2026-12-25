package gregtech.block.misc;

import gregtech.block.litter.LayingDown;
import gregtech.registry.GTMiscBlocks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

/** Puts whole stacks of ingots, plates and scrap on the ground: when a sneaking player clicks, and when they would vanish. */
@EventBusSubscriber(modid = "gregtech")
public final class StackingUp {
    private StackingUp() {}

    static Optional<LaidKind> kindOf(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack).flatMap(content -> LaidKind.ofForm(content.form().name()));
    }

    @SubscribeEvent
    static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!player.isSecondaryUseActive() || stack.isEmpty() || event.getHand() != InteractionHand.MAIN_HAND || event.isCanceled()) return;
        Optional<LaidKind> kind = kindOf(stack);
        if (kind.isEmpty()) return;
        Level level = event.getLevel();
        BlockPos clicked = event.getPos();
        BlockPos pos = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(event.getHitVec().getDirection());
        if (!level.isInWorldBounds(pos) || !level.getBlockState(pos).canBeReplaced() || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, event.getHitVec().getDirection(), stack)) return;
        if (!level.isClientSide) {
            BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
            lay(level, pos, kind.get(), stack.copy());
            if (EventHooks.onBlockPlace(player, before, event.getHitVec().getDirection())) {
                before.restore();
                return;
            }
            BlockState state = level.getBlockState(pos);
            SoundType sound = state.getSoundType(level, pos, player);
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
            stack.consume(stack.getCount(), player);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    /** @param stack must not be changed any more */
    private static void lay(Level level, BlockPos pos, LaidKind kind, ItemStack stack) {
        level.setBlockAndUpdate(pos, GTMiscBlocks.laidItems(kind).get().defaultBlockState());
        if (level.getBlockEntity(pos) instanceof LaidItemsBlockEntity laid) laid.setStack(stack);
    }

    @SubscribeEvent
    static void onExpire(ItemExpireEvent event) {
        ItemEntity entity = event.getEntity();
        Level level = entity.level();
        ItemStack stack = entity.getItem();
        if (level.isClientSide || entity.isRemoved() || stack.isEmpty()) return;
        kindOf(stack).ifPresent(kind -> BlockPos.withinManhattanStream(entity.blockPosition(), 1, 1, 1).map(BlockPos::immutable)
                .filter(pos -> level.isInWorldBounds(pos) && LayingDown.isInsignificant(level.getBlockState(pos))).findFirst().ifPresent(pos -> {
                    lay(level, pos, kind, stack.copy());
                    entity.discard();
                }));
    }
}
