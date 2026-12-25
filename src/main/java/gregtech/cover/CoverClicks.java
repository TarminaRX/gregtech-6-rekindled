package gregtech.cover;

import gregtech.registry.GTCovers;
import gregtech.registry.GTTools;
import gregtech.tool.GeigerCounterItem;
import gregtech.tool.Hammerable;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ThermometerItem;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import gregtech.tool.ToolUse;
import gregtech.tool.WrenchItem;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent.UsePhase;
import org.jetbrains.annotations.Nullable;

/** Puts covers on, takes them off, and lets them react to clicks before the block does. */
@EventBusSubscriber(modid = "gregtech")
final class CoverClicks {
    private CoverClicks() {}

    /** A click on a block that takes covers. */
    private record Click(BlockEntity block, @Nullable Covers covers, Direction face, Direction edge, Player player, ItemStack held) {
        static @Nullable Click of(UseOnContext context) {
            BlockEntity block = context.getLevel().getBlockEntity(context.getClickedPos());
            if (context.getPlayer() == null || !CoverHosts.isHost(block)) return null;
            Direction face = context.getClickedFace();
            Vec3 where = context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos()));
            Direction edge = CoverHosts.isConnector(block) ? WrenchItem.targetSide(face, where) : face;
            return new Click(block, Covers.of(block), face, edge, context.getPlayer(), context.getItemInHand());
        }

        /** The cover on the side that was clicked, otherwise the one that its edge stands for. */
        @Nullable CoverSide cover() {
            if (covers == null) return null;
            CoverSide clicked = covers.at(face);
            return clicked == null ? covers.at(edge) : clicked;
        }

        boolean isOnServer() {
            return !player.level().isClientSide;
        }

        boolean install() {
            if (!Covers.canInstall(block, edge, held)) return false;
            if (!isOnServer()) return true;
            Covers.install(block, edge, held);
            play(GTCovers.find(held).placingSound(), 1);
            held.consume(1, player);
            return true;
        }

        void remove(CoverSide cover) {
            if (!isOnServer()) return;
            ItemStack stack = covers.remove(cover.side());
            // Somebody else may have been faster.
            if (stack.isEmpty()) return;
            if (!player.getInventory().add(stack)) Block.popResource(player.level(), block.getBlockPos().relative(face), stack);
            ToolUse.wear(held, Hammerable.NORMAL_EFFORT, player);
            play(cover.cover().removingSound(), 0.9F + player.getRandom().nextFloat() * 0.2F);
        }

        private void play(SoundEvent sound, float pitch) {
            player.level().playSound(null, block.getBlockPos(), sound, SoundSource.BLOCKS, 1, pitch);
        }
    }

    @SubscribeEvent
    static void onClick(RightClickBlock event) {
        if (event.getEntity().isSpectator()) return;
        UseOnContext context = new UseOnContext(event.getEntity(), event.getHand(), event.getHitVec());
        Click click = Click.of(context);
        if (click == null) return;
        CoverSide cover = click.cover();
        boolean isMainHand = event.getHand() == InteractionHand.MAIN_HAND;
        if (cover != null && isMainHand && useTool(event, context, click, cover)) return;
        if (ignoresBlock(click.player)) return;
        if (cover != null) {
            if (isMainHand && cover.cover().click(cover, click.player, context)) {
                finish(event, InteractionResult.sidedSuccess(event.getLevel().isClientSide));
                return;
            }
            if (cover.cover().blocksClicks()) {
                event.setUseBlock(TriState.FALSE);
                return;
            }
        }
        if (isMainHand && !CoverHosts.reactsBeforeCovers(click.block, click.face) && click.install()) {
            finish(event, InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }

    /** Whether nothing else may happen after this. */
    private static boolean useTool(RightClickBlock event, UseOnContext context, Click click, CoverSide cover) {
        if (click.held.is(GTTools.usableAs("crowbar"))) {
            click.remove(cover);
            finish(event, InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            return true;
        }
        ToolProperties tool = toolIn(click.held);
        if (tool == null) return false;
        // Only the server can tell what tools do.
        if (click.isOnServer()) {
            if (cover.side() != click.face) {
                InteractionResult result = click.held.onItemUseFirst(context);
                if (result != InteractionResult.PASS) {
                    finish(event, result);
                    return true;
                }
            }
            long effort = cover.cover().useTool(cover, tool, context);
            if (effort == Cover.LEAVE_TO_BLOCK) return true;
            if (effort > 0) {
                ToolUse.wear(click.held, effort, click.player);
                click.play(tool.useSound().get(), 1);
                finish(event, InteractionResult.SUCCESS);
                return true;
            }
        }
        event.setUseItem(TriState.FALSE);
        return false;
    }

    private static @Nullable ToolProperties toolIn(ItemStack held) {
        if (held.getItem() instanceof MaterialToolItem tool) return tool.isUsable(held) ? tool.usedAs() : null;
        if (held.getItem() instanceof GeigerCounterItem) return GeigerCounterItem.TOOL;
        return held.getItem() instanceof ThermometerItem ? ToolTypes.THERMOMETER : null;
    }

    /** Whoever sneaks with something in the hands places blocks and does not use them. */
    private static boolean ignoresBlock(Player player) {
        return player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty());
    }

    private static void finish(RightClickBlock event, InteractionResult result) {
        event.setCanceled(true);
        event.setCancellationResult(result);
    }

    /** For blocks that do something with the item first, such as burning boxes. */
    @SubscribeEvent
    static void onItemAfterBlock(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UsePhase.ITEM_AFTER_BLOCK || event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getPlayer();
        if (player == null || ignoresBlock(player)) return;
        Click click = Click.of(event.getUseOnContext());
        if (click != null && CoverHosts.reactsBeforeCovers(click.block, click.face) && click.install()) {
            event.cancelWithResult(ItemInteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }
}
