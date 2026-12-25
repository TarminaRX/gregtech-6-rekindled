package gregtech.drink;

import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import gregtech.config.GTConfig;
import gregtech.food.FoodStat;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTFluids;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Every fluid that can be drunk, and the bottles and buckets of the original, from {@code reference/drink-stats.json}. */
public final class Drinks {
    private static final String FILE = "drink-stats.json";

    /** Names as in the file. */
    private record Entry(String fluid, String tooltip, int food, float saturation, float hydration, float temperature,
                         int alcohol, int caffeine, int dehydration, int sugar, int fat, int radiation,
                         boolean drink, boolean alwaysEdible, boolean rotten, boolean explosive, boolean milk, boolean extinguishes,
                         int air, List<Effect> effects) {
        private record Effect(String potion, int ticks, int level, int percent) {}

        Drink toDrink() {
            FoodStat stat = new FoodStat(food, saturation, hydration, temperature,
                    new FoodStat.Doses(alcohol, caffeine, dehydration, sugar, fat, radiation),
                    effects.stream().map(effect -> new FoodStat.Chance(effectNamed(effect.potion), effect.ticks, effect.level, effect.percent)).toList(),
                    drink, isAlwaysEdible(alwaysEdible), rotten, explosive, milk, extinguishes, air);
            return new Drink(fluid, tooltip, stat);
        }
    }

    /**
     * A bottle or wooden bucket of the original.
     *
     * @param id          its damage value
     * @param contents    what comes out of it. Null if it is empty, or if the fluid belongs to another mod
     * @param filledFrom  what fits into an empty one, and how much of it. Some fluids are all the same to it
     * @param isHidden    whether creative mode does not show it
     */
    public record Container(int id, String displayName, String tooltip, int stackSize, @SerializedName("hidden") boolean isHidden,
                            @SerializedName("drinkable") boolean isDrinkable, Contents contents, Map<String, Integer> filledFrom) {
        public record Contents(String fluid, int amount) {}
    }

    /** @param weight how likely it is, compared to the others */
    public record Loot(int weight, OldItem item) {
        public record OldItem(String item, int meta) {}
    }

    /** The setting drinks_always_drinkable makes every drink one that needs no thirst. */
    static boolean isAlwaysEdible(boolean inExport) {
        return inExport || GTConfig.Startup.DRINKS_ALWAYS_DRINKABLE.get();
    }

    private static final Map<String, Drink> BY_FLUID = load();
    private static final List<Container> BOTTLES = read("bottles", Container.class);
    private static final List<Container> BUCKETS = read("buckets", Container.class);

    private Drinks() {}

    /** What drinking a fluid does, or empty if nobody would. */
    public static Optional<Drink> of(Fluid fluid) {
        return GTFluids.definitionOf(fluid).map(definition -> BY_FLUID.get(definition.name()));
    }

    /** What is ready to be drunk from something that holds this. */
    public static Optional<Drink> gulpOf(FluidStack fluid) {
        return fluid.getAmount() < Drink.AMOUNT ? Optional.empty() : of(fluid.getFluid());
    }

    /** By their name in the original. Some belong to other mods and do not exist here. */
    public static Collection<Drink> all() {
        return BY_FLUID.values();
    }

    public static Optional<Drink> named(String fluid) {
        return Optional.ofNullable(BY_FLUID.get(fluid));
    }

    public static List<Container> bottles() {
        return BOTTLES;
    }

    public static List<Container> buckets() {
        return BUCKETS;
    }

    /** What a clouded bottle may turn out to be. */
    static List<Loot> loot() {
        return read("loot", Loot.class);
    }

    private static Map<String, Drink> load() {
        Map<String, Drink> drinks = new LinkedHashMap<>();
        ReferenceDataLoader.readEach(FILE, "drinks", Entry.class, entry -> drinks.put(entry.fluid, entry.toDrink()));
        return Collections.unmodifiableMap(drinks);
    }

    private static <T> List<T> read(String part, Class<T> type) {
        List<T> entries = new ArrayList<>();
        ReferenceDataLoader.readEach(FILE, part, type, entries::add);
        return List.copyOf(entries);
    }

    /** @param name what 1.7.10 called it */
    private static Holder<MobEffect> effectNamed(String name) {
        return switch (name) {
            case "potion.moveSpeed" -> MobEffects.MOVEMENT_SPEED;
            case "potion.moveSlowdown" -> MobEffects.MOVEMENT_SLOWDOWN;
            case "potion.digSpeed" -> MobEffects.DIG_SPEED;
            case "potion.digSlowDown" -> MobEffects.DIG_SLOWDOWN;
            case "potion.damageBoost" -> MobEffects.DAMAGE_BOOST;
            case "potion.heal" -> MobEffects.HEAL;
            case "potion.harm" -> MobEffects.HARM;
            case "potion.jump" -> MobEffects.JUMP;
            case "potion.confusion" -> MobEffects.CONFUSION;
            case "potion.regeneration" -> MobEffects.REGENERATION;
            case "potion.resistance" -> MobEffects.DAMAGE_RESISTANCE;
            case "potion.fireResistance" -> MobEffects.FIRE_RESISTANCE;
            case "potion.waterBreathing" -> MobEffects.WATER_BREATHING;
            case "potion.invisibility" -> MobEffects.INVISIBILITY;
            case "potion.blindness" -> MobEffects.BLINDNESS;
            case "potion.nightVision" -> MobEffects.NIGHT_VISION;
            case "potion.hunger" -> MobEffects.HUNGER;
            case "potion.weakness" -> MobEffects.WEAKNESS;
            case "potion.poison" -> MobEffects.POISON;
            case "potion.absorption" -> MobEffects.ABSORPTION;
            default -> throw new IllegalStateException("Unknown effect: " + name);
        };
    }
}
