package gregtech.food;

import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * An item from the original's food or cans, with everything the export says about it. Not all of them can be eaten.
 *
 * @param oldName  name in the original
 * @param meta     damage value in the original
 * @param key      what the original's code calls it, which is unique, such as {@code Food_Apple_Green}
 * @param name     in English
 * @param tooltip  what the original says about it, or empty
 * @param burnTime in ticks, or 0
 * @param isHidden whether the creative tab leaves it out
 * @param oreNames its groups
 * @param contents what it is made of, or null
 * @param leaves   what always remains of it, or null
 */
public record FoodType(@SerializedName("item") String oldName, int meta, String key, String name, String tooltip, int stackSize, int burnTime,
                       @SerializedName("hidden") boolean isHidden, List<String> behaviors, List<String> oreNames,
                       @Nullable List<MaterialAmount> contents, @Nullable Remains leaves) {

    public static final String FOOD = GregTech.MOD_ID + ":gt.multiitem.food";
    public static final String CANS = GregTech.MOD_ID + ":gt.multiitem.cans";

    private static final Pattern FOOD_PREFIX = Pattern.compile("^Food_(Can_)?");
    private static final Pattern WORD_BORDER = Pattern.compile("(?<=[a-z])(?=[A-Z])");

    /** An item with a prefix is found by its material as well. */
    public record Remains(String item, int meta, int count, String prefix, String material) {
        /** Empty if the port does not have that item yet. */
        public ItemStack create() {
            Optional<Item> found = OldItems.find(item, meta).stream().findFirst();
            if (found.isEmpty() && prefix != null) {
                found = MaterialItemLookup.find(MaterialCatalog.get().form(prefix), MaterialCatalog.get().material(material));
            }
            return found.map(item -> new ItemStack(item, count)).orElse(ItemStack.EMPTY);
        }
    }

    /** All that belong here. Others count as food in the original, but are wood, clay, grass, plant remains or honeycombs. */
    public static List<FoodType> readAll() {
        return read().filter(type -> type.oldName.equals(CANS) || type.oldName.equals(FOOD) && !type.isElsewhere()).toList();
    }

    /** One of the others, for whoever registers it. */
    public static FoodType readFood(int meta) {
        return read().filter(type -> type.oldName.equals(FOOD) && type.meta == meta).findFirst().orElseThrow();
    }

    private static Stream<FoodType> read() {
        return ReferenceDataLoader.read("food-items.json", new TypeToken<List<FoodType>>() {}).stream();
    }

    private boolean isElsewhere() {
        boolean isFromTrees = Set.of(260, 280, 290, 12_050, 12_201).contains(meta);
        boolean isGrassOrGrain = meta >= 12_000 && meta <= 12_007;
        boolean isRemains = meta >= 12_100 && meta <= 12_103;
        boolean isClay = meta >= 12_300 && meta <= 12_314;
        boolean isComb = meta >= 30_000 && meta <= 30_203;
        return isFromTrees || isGrassOrGrain || isRemains || isClay || isComb;
    }

    public boolean isCan() {
        return oldName.equals(CANS);
    }

    /** Path of the identifier, such as {@code food/apple_green} or {@code can/meat_1}. */
    public String path() {
        Matcher prefix = FOOD_PREFIX.matcher(key);
        String rest = WORD_BORDER.matcher(prefix.replaceFirst("")).replaceAll("_").toLowerCase(Locale.ROOT);
        return (isCan() ? "can/" : "food/") + rest;
    }

    public Optional<FoodStat> stat() {
        return FoodStats.ofItem(oldName, meta);
    }

    /** The material that this is an ingot of. */
    public Optional<String> barOf() {
        return isCan() ? Optional.empty() : Bars.materialOf(meta);
    }

    /** Whether the original gives it a certain use, such as {@code FeedDog}. */
    public boolean does(String behavior) {
        return behaviors.contains("Behavior_" + behavior);
    }

    /** By their damage values in the original. */
    private static final class Bars {
        private static final List<String> MATERIALS = List.of("Tofu", "SoylentGreen", "MeatRaw", "MeatCooked", "Chocolate", "Cheese", "FishRaw", "FishCooked", "Butter", "SaltedButter");
        private static final int FIRST = 32_101;

        /** Only every second number is used. */
        static Optional<String> materialOf(int meta) {
            int distance = meta - FIRST;
            boolean isBar = distance >= 0 && distance % 2 == 0 && distance / 2 < MATERIALS.size();
            return isBar ? Optional.of(MATERIALS.get(distance / 2)) : Optional.empty();
        }
    }
}
