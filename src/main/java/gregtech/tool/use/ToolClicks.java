package gregtech.tool.use;

import gregtech.GregTech;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.tool.Hammerable;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolWear;
import gregtech.tool.Turnable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

import java.util.Optional;

/**
 * Lets this mod's tools work on blocks that do not know them, before those blocks react themselves. The client only
 * finds out whether something would happen, so that it swings the arm and does not open a chest.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class ToolClicks {
    private ToolClicks() {}

    @SubscribeEvent
    static void onUse(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK) return;
        UseOnContext context = event.getUseOnContext();
        if (use(context)) event.cancelWithResult(ItemInteractionResult.sidedSuccess(context.getLevel().isClientSide));
    }

    /** @return whether the tool did something */
    static boolean use(UseOnContext context) {
        if (context.getPlayer() == null) return false;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Block block = level.getBlockState(pos).getBlock();
        if (block instanceof ToolTarget || block instanceof Turnable) return false;
        ItemStack held = context.getItemInHand();
        Optional<OldTool> tool = OldTool.of(held);
        if (tool.isEmpty() || !context.getPlayer().mayUseItemAt(pos, context.getClickedFace(), held)) return false;
        Optional<VanillaTools.Reaction> reaction = VanillaTools.find(tool.get(), context);
        if (reaction.isEmpty()) return false;
        if (level.isClientSide) return true;

        reaction.get().change().run();
        MaterialToolItem item = (MaterialToolItem) held.getItem();
        long wear = MaterialUnits.convert(reaction.get().effort(), Hammerable.NORMAL_EFFORT,
                tool.get().wearAtNormalEffort(item.properties().wear()), Rounding.UP);
        var sound = item.properties().useSound().get();
        ToolWear.addAndBreak(held, wear, context.getPlayer());
        if (sound != SoundEvents.EMPTY) level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 0.9F + level.random.nextFloat() * 0.2F);
        return true;
    }
}
