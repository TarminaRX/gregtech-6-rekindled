package gregtech.drink;

import gregtech.registry.OldItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** Nobody knows what is in it before it was used on a block. */
public final class CloudedBottleItem extends Item {
    private static final String POTION = "minecraft:potion";
    private static final int SPLASH = 1 << 14;
    private static final int KIND = 15;

    public CloudedBottleItem() {
        super(new Properties());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        context.getItemInHand().consume(1, context.getPlayer());
        level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, draw(level.random)));
        level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1, 1);
        return InteractionResult.CONSUME;
    }

    static ItemStack draw(RandomSource random) {
        List<Drinks.Loot> loot = Drinks.loot();
        int ticket = random.nextInt(loot.stream().mapToInt(Drinks.Loot::weight).sum());
        for (Drinks.Loot entry : loot) {
            ticket -= entry.weight();
            if (ticket < 0) return stackOf(entry.item());
        }
        throw new IllegalStateException("The weights do not add up");
    }

    static ItemStack stackOf(Drinks.Loot.OldItem old) {
        if (old.item().equals(POTION)) {
            return PotionContents.createItemStack((old.meta() & SPLASH) == 0 ? Items.POTION : Items.SPLASH_POTION, potion(old.meta() & KIND));
        }
        return new ItemStack(OldItems.find(old.item(), old.meta()).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("There is no " + old)));
    }

    /** What the lowest bits of a potion's damage value meant. */
    private static Holder<Potion> potion(int kind) {
        return switch (kind) {
            case 1 -> Potions.REGENERATION;
            case 2 -> Potions.SWIFTNESS;
            case 3 -> Potions.FIRE_RESISTANCE;
            case 4 -> Potions.POISON;
            case 5 -> Potions.HEALING;
            case 6 -> Potions.NIGHT_VISION;
            case 8 -> Potions.WEAKNESS;
            case 9 -> Potions.STRENGTH;
            case 10 -> Potions.SLOWNESS;
            case 12 -> Potions.HARMING;
            case 13 -> Potions.WATER_BREATHING;
            case 14 -> Potions.INVISIBILITY;
            default -> throw new IllegalStateException("Unknown potion: " + kind);
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.gregtech.drink.loot").withStyle(ChatFormatting.GRAY));
    }
}
