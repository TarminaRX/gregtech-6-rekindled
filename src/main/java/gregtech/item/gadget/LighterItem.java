package gregtech.item.gadget;

import gregtech.registry.GTGadgets;
import gregtech.tool.Sparks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.List;
import java.util.function.Supplier;

/**
 * Matches, boxes of them, lighters and fire starters.
 *
 * <p>A full lighter and one that has been used are two items in the original. Here a full one just has no number on it.
 */
public final class LighterItem extends Item {
    private static final int CERTAIN = 10_000;

    /**
     * @param uses   1 for everything that is gone after one use, so that stacks of it work
     * @param chance of a flame, out of 10,000
     * @param empty  what is left when all uses are used up
     * @param full   what is left if a recipe uses one that nobody lit yet
     * @param used   the same for one that somebody did
     */
    public record Type(int uses, int chance, Supplier<ItemStack> empty, Supplier<ItemStack> full, Supplier<ItemStack> used) {
        private static final Supplier<ItemStack> NOTHING = () -> ItemStack.EMPTY;

        public static Type once(int chance) {
            return new Type(1, chance, NOTHING, NOTHING, NOTHING);
        }

        public static Type box(int uses, int chance) {
            return new Type(uses, chance, NOTHING, NOTHING, NOTHING);
        }
    }

    private final Type type;

    public LighterItem(Type type, Properties properties) {
        super(properties);
        this.type = type;
    }

    private boolean isUsable(ItemStack lighter) {
        return type.uses == 1 || lighter.getCount() == 1;
    }

    private int usesLeft(ItemStack lighter) {
        return lighter.getOrDefault(GTGadgets.USES_LEFT, type.uses);
    }

    @Override
    public boolean canPerformAction(ItemStack lighter, ItemAbility ability) {
        return ability == ItemAbilities.FIRESTARTER_LIGHT && isUsable(lighter);
    }

    /** Goes before the block's own reaction, as it is up to the lighter whether there is a flame. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack lighter, UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel().isClientSide || player == null || !isUsable(lighter)) return InteractionResult.PASS;
        Sparks.playIgniting(context.getLevel(), context.getClickedPos());
        boolean hasFlame = context.getLevel().random.nextInt(CERTAIN) < type.chance;
        if (hasFlame && !Sparks.light(context)) return InteractionResult.PASS;
        if (!player.hasInfiniteMaterials()) player.setItemInHand(context.getHand(), afterUse(lighter));
        return InteractionResult.SUCCESS;
    }

    /** Creepers are lit by hitting them. Single matches are too weak for that, and get lost. */
    @Override
    public boolean onLeftClickEntity(ItemStack lighter, Player player, Entity target) {
        if (player.level().isClientSide || !isUsable(lighter) || !(target instanceof Creeper)) return false;
        boolean isLit = type.uses > 1 && Sparks.lightCreeper(target);
        if (!player.hasInfiniteMaterials() || !isLit) player.setItemInHand(player.getUsedItemHand(), afterUse(lighter));
        return isLit;
    }

    private ItemStack afterUse(ItemStack lighter) {
        if (type.uses == 1) return lighter.copyWithCount(lighter.getCount() - 1);
        int left = usesLeft(lighter) - 1;
        if (left <= 0) return type.empty.get();
        ItemStack used = lighter.copy();
        used.set(GTGadgets.USES_LEFT, left);
        // Two that are used up differently must not become one.
        used.set(DataComponents.MAX_STACK_SIZE, 1);
        return used;
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack lighter) {
        return !getCraftingRemainingItem(lighter).isEmpty();
    }

    /** Recipes burn all of its fuel. */
    @Override
    public ItemStack getCraftingRemainingItem(ItemStack lighter) {
        return lighter.has(GTGadgets.USES_LEFT) ? type.used.get() : type.full.get();
    }

    @Override
    public void appendHoverText(ItemStack lighter, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GTGadgets.addDescription(this, lines);
        lines.add(line("lights"));
        lines.add(type.uses > 1 ? line("uses", usesLeft(lighter)) : line("single_use"));
        if (type.chance < CERTAIN) lines.add(line("chance", type.chance / 100));
        if (!isUsable(lighter)) lines.add(Component.translatable("tooltip.gregtech.gadget.unstackable").withStyle(ChatFormatting.RED));
    }

    private static Component line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.lighter." + key, values).withStyle(ChatFormatting.GRAY);
    }
}
