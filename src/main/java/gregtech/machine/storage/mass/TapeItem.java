package gregtech.machine.storage.mass;

import gregtech.registry.GTMassStorage;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Supplier;

/** A roll of tape. The first use turns a full roll into a used one, which counts what is left. */
public final class TapeItem extends Item {
    private final long uses;
    private final boolean isFull;
    private final Supplier<? extends Item> usedRoll;

    /**
     * @param uses     what a full roll is good for. Mass storage takes one for each item in it
     * @param usedRoll what it turns into, which is itself if it is one
     */
    public TapeItem(long uses, boolean isFull, Supplier<? extends Item> usedRoll) {
        super(new Properties());
        this.uses = uses;
        this.isFull = isFull;
        this.usedRoll = usedRoll;
    }

    private long usesLeft(ItemStack stack) {
        return isFull ? uses : stack.getOrDefault(GTMassStorage.TAPE_LEFT, 0L);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (level.isClientSide || player == null || stack.getCount() != 1
                || !player.mayUseItemAt(context.getClickedPos(), context.getClickedFace(), stack)
                || !(level.getBlockEntity(context.getClickedPos()) instanceof MassStorageBlockEntity storage)) {
            return InteractionResult.PASS;
        }
        long used = storage.tape(player.hasInfiniteMaterials() ? uses : usesLeft(stack), context);
        if (used <= 0) return InteractionResult.PASS;
        level.playSound(null, context.getClickedPos(), SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1, 1);
        if (!player.hasInfiniteMaterials()) player.setItemInHand(context.getHand(), withUsesLeft(usesLeft(stack) - used));
        return InteractionResult.SUCCESS;
    }

    private ItemStack withUsesLeft(long left) {
        if (left <= 0) return ItemStack.EMPTY;
        ItemStack roll = new ItemStack(usedRoll.get());
        roll.set(GTMassStorage.TAPE_LEFT, left);
        return roll;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.tape." + (isFull ? "full" : "used")));
        lines.add(Component.translatable("tooltip.gregtech.tape.fixes"));
        lines.add(Component.translatable("tooltip.gregtech.tape.uses", String.format("%,d", usesLeft(stack))));
        lines.add(Component.translatable("tooltip.gregtech.tape.unstackable"));
    }
}
