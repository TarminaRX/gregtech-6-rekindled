package gregtech.food;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** What items of food have in common, whatever their class is. */
final class Portion {
    private static final int TICKS_PER_HUNGER = 8;
    private static final int FASTEST = 16;
    private static final float TICKS_PER_SECOND = 20;
    /** Uses of an item that its tooltip mentions, by their names in the original. */
    private static final List<String> USES = List.of("FeedCat", "FeedDog", "FeedPig", "FeedChocolate", "CureZombie");

    private final FoodType type;
    private final Optional<FoodStat> stat;

    Portion(FoodType type) {
        this.type = type;
        this.stat = type.stat();
    }

    Item.Properties properties() {
        Item.Properties properties = new Item.Properties().stacksTo(type.stackSize());
        stat.ifPresent(food -> properties.food(foodProperties(food)));
        return properties;
    }

    FoodProperties foodProperties() {
        return foodProperties(stat.orElseThrow());
    }

    /** For everybody who asks how good food is, such as animals and other mods. Players get more than that, see {@link #finish}. */
    static FoodProperties foodProperties(FoodStat food) {
        return new FoodProperties(food.hunger(), food.hunger() * food.saturation() * 2, food.isAlwaysEdible(),
                ticksToEat(food) / TICKS_PER_SECOND, Optional.empty(), List.of());
    }

    static int ticksToEat(FoodStat food) {
        return Math.max(food.hunger() * TICKS_PER_HUNGER, FASTEST);
    }

    boolean isDrink() {
        return stat.map(FoodStat::isDrink).orElse(false);
    }

    int burnTime() {
        return type.burnTime();
    }

    /** What stays when a machine or a crafting grid uses this up. */
    ItemStack container() {
        return type.leaves() == null ? ItemStack.EMPTY : type.leaves().create();
    }

    ItemStack finish(ItemStack stack, LivingEntity eater) {
        if (stat.isEmpty()) return stack;
        ItemStack remains = remains();
        if (eater instanceof ServerPlayer player) {
            CriteriaTriggers.CONSUME_ITEM.trigger(player, stack);
            player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
            Eating.swallow(player, stat.get());
        }
        boolean isFree = eater.hasInfiniteMaterials();
        stack.consume(1, eater);
        if (isFree || remains.isEmpty() || eater.level().isClientSide) return stack;
        if (stack.isEmpty()) return remains;
        if (eater instanceof Player player) {
            if (!player.getInventory().add(remains)) player.drop(remains, false);
        } else {
            eater.spawnAtLocation(remains);
        }
        return stack;
    }

    /** The core of an apple, a stick or an empty can. */
    private ItemStack remains() {
        ItemStack special = FoodStats.remainsOf(type.oldName(), type.meta());
        return special.isEmpty() ? container() : special;
    }

    void describe(ItemStack stack, List<Component> lines) {
        if (!type.tooltip().isEmpty()) lines.add(Component.translatable(stack.getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        stat.ifPresent(food -> FoodTooltips.add(food, lines));
        for (String use : USES) {
            if (type.does(use)) lines.add(Component.translatable("tooltip.gregtech.food." + use.toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        }
    }
}
