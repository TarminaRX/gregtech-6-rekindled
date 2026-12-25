package gregtech.machine.storage;

import gregtech.registry.GTStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Fits into the locks that have the same number. A blank one gets a number of its own from a new lock, or becomes a copy
 * at a lock that is open.
 */
public final class KeyItem extends Item {
    public KeyItem() {
        super(new Properties());
    }

    static long numberOf(ItemStack key) {
        return key.getOrDefault(GTStorage.KEY_NUMBER.get(), SafeBlockEntity.NO_KEY);
    }

    /** Also works on the sides, and for those who sneak. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide || !(level.getBlockEntity(context.getClickedPos()) instanceof SafeBlockEntity safe)) return InteractionResult.PASS;
        return use(stack, safe, level) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private static boolean use(ItemStack stack, SafeBlockEntity safe, Level level) {
        if (numberOf(stack) != SafeBlockEntity.NO_KEY) return safe.turnKey(numberOf(stack));
        if (safe.key() == SafeBlockEntity.NO_KEY) {
            long number = 1 + (level.random.nextLong() >>> 2);
            if (!safe.turnKey(number)) return false;
            stack.set(GTStorage.KEY_NUMBER.get(), number);
            return true;
        }
        if (!safe.canCopyKey()) return false;
        stack.set(GTStorage.KEY_NUMBER.get(), safe.key());
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(ContainerBlock.tooltip("key").withStyle(ChatFormatting.GRAY));
        long number = numberOf(stack);
        lines.add((number == SafeBlockEntity.NO_KEY ? ContainerBlock.tooltip("key.blank") : ContainerBlock.tooltip("key.number", Long.toString(number)))
                .withStyle(ChatFormatting.GRAY));
    }
}
