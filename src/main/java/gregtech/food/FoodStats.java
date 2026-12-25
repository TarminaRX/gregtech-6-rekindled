package gregtech.food;

import com.google.gson.reflect.TypeToken;
import gregtech.food.FoodStat.Chance;
import gregtech.food.FoodStat.Doses;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.OldItems;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What the original's food and drinks do, from the exported data. */
public final class FoodStats {
    private static final String ITEMS = "food-stats.json";
    private static final String DRINKS = "drink-stats.json";

    /** By their names in the original. Its slowness of digging is spelled in a way of its own. */
    private static final Map<String, Holder<MobEffect>> EFFECTS = Map.ofEntries(
            Map.entry("potion.absorption", MobEffects.ABSORPTION),
            Map.entry("potion.blindness", MobEffects.BLINDNESS),
            Map.entry("potion.confusion", MobEffects.CONFUSION),
            Map.entry("potion.damageBoost", MobEffects.DAMAGE_BOOST),
            Map.entry("potion.digSlowDown", MobEffects.DIG_SLOWDOWN),
            Map.entry("potion.digSpeed", MobEffects.DIG_SPEED),
            Map.entry("potion.fireResistance", MobEffects.FIRE_RESISTANCE),
            Map.entry("potion.harm", MobEffects.HARM),
            Map.entry("potion.heal", MobEffects.HEAL),
            Map.entry("potion.healthBoost", MobEffects.HEALTH_BOOST),
            Map.entry("potion.hunger", MobEffects.HUNGER),
            Map.entry("potion.invisibility", MobEffects.INVISIBILITY),
            Map.entry("potion.jump", MobEffects.JUMP),
            Map.entry("potion.moveSlowdown", MobEffects.MOVEMENT_SLOWDOWN),
            Map.entry("potion.moveSpeed", MobEffects.MOVEMENT_SPEED),
            Map.entry("potion.nightVision", MobEffects.NIGHT_VISION),
            Map.entry("potion.poison", MobEffects.POISON),
            Map.entry("potion.regeneration", MobEffects.REGENERATION),
            Map.entry("potion.resistance", MobEffects.DAMAGE_RESISTANCE),
            Map.entry("potion.saturation", MobEffects.SATURATION),
            Map.entry("potion.waterBreathing", MobEffects.WATER_BREATHING),
            Map.entry("potion.weakness", MobEffects.WEAKNESS),
            Map.entry("potion.wither", MobEffects.WITHER));

    /** @param foreign whether it belongs to another mod, without which it does nothing */
    private record Effect(String effect, boolean foreign, int ticks, int amplifier, int percent) {}

    /** What a bottle holds. */
    private record Contained(String fluid) {}

    /** One line of either file. Bottles whose fluid says what they do have no {@code effects}. */
    private record Record(String item, int meta, String fluid, int food, float saturation, float hydration, float temperature,
                          int alcohol, int caffeine, int dehydration, int sugar, int fat, int radiation, boolean isDrink, boolean alwaysEdible,
                          boolean rotten, boolean explosive, boolean milk, boolean extinguish, int rebreathe, List<Effect> effects,
                          FoodType.Remains emptyContainer, Contained contains) {
        FoodStat stat() {
            return new FoodStat(food, saturation, hydration, temperature, new Doses(alcohol, caffeine, dehydration, sugar, fat, radiation),
                    effects.stream().filter(Record::happens).map(Record::chance).toList(), isDrink, alwaysEdible, rotten, explosive, milk, extinguish, rebreathe);
        }

        /** Pills try to end effects with a negative time, but the original does nothing at all if the time is not positive. */
        private static boolean happens(Effect effect) {
            return !effect.foreign && effect.ticks > 0;
        }

        private static Chance chance(Effect effect) {
            Holder<MobEffect> found = EFFECTS.get(effect.effect);
            if (found == null) throw new IllegalStateException("Unknown effect " + effect.effect);
            return new Chance(found, effect.ticks, effect.amplifier, effect.percent);
        }
    }

    /** Needs all items to be registered. */
    private static final class ByItem {
        static final Map<Item, FoodStat> ALL = new HashMap<>();

        static {
            Loaded.OF_ITEMS.forEach((oldName, stats) -> stats.forEach((meta, stat) -> OldItems.find(oldName, meta).forEach(item -> ALL.put(item, stat))));
        }
    }

    /** Read when it is needed for the first time. */
    private static final class Loaded {
        static final Map<String, Map<Integer, FoodStat>> OF_ITEMS = new HashMap<>();
        static final Map<String, FoodStat> OF_DRINKS = new HashMap<>();
        static final Map<String, FoodType.Remains> REMAINS = new HashMap<>();

        static {
            for (Record drink : read(DRINKS)) OF_DRINKS.put(drink.fluid, drink.stat());
            for (Record food : read(ITEMS)) {
                FoodStat stat = food.effects != null ? food.stat() : food.contains == null ? null : OF_DRINKS.get(food.contains.fluid);
                if (stat != null) OF_ITEMS.computeIfAbsent(food.item, item -> new HashMap<>()).put(food.meta, stat);
                if (food.emptyContainer != null) REMAINS.put(food.item + ":" + food.meta, food.emptyContainer);
            }
        }

        private static List<Record> read(String file) {
            return ReferenceDataLoader.read(file, new TypeToken<>() {});
        }
    }

    private FoodStats() {}

    /**
     * What eating an item does, or empty if one cannot eat it. A bottle does whatever its fluid does.
     *
     * @param oldName name in the original
     * @param meta    damage value in the original
     */
    public static Optional<FoodStat> ofItem(String oldName, int meta) {
        return Optional.ofNullable(Loaded.OF_ITEMS.getOrDefault(oldName, Map.of()).get(meta));
    }

    /** What eating one of the original's items does. Empty for everything of vanilla. */
    public static Optional<FoodStat> of(ItemStack stack) {
        return Optional.ofNullable(ByItem.ALL.get(stack.getItem()));
    }

    /** What is left for whoever eats this item, such as the core of an apple. Empty if there is nothing special. */
    static ItemStack remainsOf(String oldName, int meta) {
        FoodType.Remains remains = Loaded.REMAINS.get(oldName + ":" + meta);
        return remains == null ? ItemStack.EMPTY : remains.create();
    }

    /** What drinking a fluid does, by its name in the original. Everything that is not in here cannot be drunk. */
    public static Map<String, FoodStat> ofFluids() {
        return Map.copyOf(Loaded.OF_DRINKS);
    }
}
