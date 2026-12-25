package gregtech.food;

import com.google.gson.reflect.TypeToken;
import gregtech.food.FoodStat.Chance;
import gregtech.food.FoodStat.Doses;
import gregtech.material.ReferenceDataLoader;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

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

    /** One line of either file. Bottles whose fluid says what they do have no {@code effects}. */
    private record Record(String item, int meta, String fluid, int food, float saturation, float hydration, float temperature,
                          int alcohol, int caffeine, int dehydration, int sugar, int fat, int radiation, boolean isDrink, boolean alwaysEdible,
                          boolean rotten, boolean explosive, boolean milk, boolean extinguish, int rebreathe, List<Effect> effects) {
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

    /** Read when it is needed for the first time. */
    private static final class Loaded {
        static final Map<String, Map<Integer, FoodStat>> OF_ITEMS = new HashMap<>();
        static final Map<String, FoodStat> OF_DRINKS = new HashMap<>();

        static {
            for (Record food : read(ITEMS)) {
                if (food.effects != null) OF_ITEMS.computeIfAbsent(food.item, item -> new HashMap<>()).put(food.meta, food.stat());
            }
            for (Record drink : read(DRINKS)) OF_DRINKS.put(drink.fluid, drink.stat());
        }

        private static List<Record> read(String file) {
            return ReferenceDataLoader.read(file, new TypeToken<>() {});
        }
    }

    private FoodStats() {}

    /**
     * What eating an item does, or empty if one cannot eat it. A bottle that does whatever its fluid does is empty as well.
     *
     * @param oldName name in the original
     * @param meta    damage value in the original
     */
    public static Optional<FoodStat> ofItem(String oldName, int meta) {
        return Optional.ofNullable(Loaded.OF_ITEMS.getOrDefault(oldName, Map.of()).get(meta));
    }

    /** What drinking a fluid does, by its name in the original. Everything that is not in here cannot be drunk. */
    public static Map<String, FoodStat> ofFluids() {
        return Map.copyOf(Loaded.OF_DRINKS);
    }
}
