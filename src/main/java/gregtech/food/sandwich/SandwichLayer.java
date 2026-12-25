package gregtech.food.sandwich;

import com.google.common.base.Suppliers;
import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * What an ingredient looks like on a sandwich. There are far more ingredients than looks.
 *
 * @param number    in the original
 * @param shape     how it covers the layer below
 * @param thickness in sixteenths of a block
 * @param texture   start of the names of its two pictures
 * @param color     for pictures that are grey
 */
public record SandwichLayer(int number, Shape shape, int thickness, String texture, int color) {
    public enum Shape {
        /** One pixel away from the edge of the block, two, or three. */
        LARGE(1), MEDIUM(2), SMALL(3),
        TOAST(0.5F),
        FOUR_SLICES(1),
        /** Sauce and spice run down around whatever is below. */
        SPREAD(1);

        private final float margin;

        Shape(float margin) {
            this.margin = margin;
        }

        /** Distance from the edge of the block, in sixteenths of it. */
        public float margin() {
            return margin;
        }
    }

    private static final int WHITE = 0xFFFFFF;
    private static final int FIRST_SPICE = 200;
    private static final int FIRST_PICTURE = 16;
    /** In the order of the original's dyes. */
    private static final int[] DYES = {0x202020, 0xFF0000, 0x00FF00, 0x604000, 0x0000FF, 0x800080, 0x00FFFF, 0xC0C0C0,
            0x808080, 0xFFC0C0, 0x80FF80, 0xFFFF00, 0x8080FF, 0xFF00FF, 0xFF8000, 0xFFFFFF};
    /** Pictures of the numbers from {@link #FIRST_PICTURE} on. One is called ripeye in the original as well. */
    private static final List<String> PICTURES = List.of("ananas", "banana", "carrot", "cheese", "chili", "chocolate", "comb", "cucumber",
            "fish_raw", "fish", "ham_raw", "ham", "lemon", "meat_raw", "meat", "onion", "ripeye_raw", "ripeye", "soylent", "tofu", "tomato",
            "bacon_raw", "bacon", "chum", "rainbow", "pickle", "pill", "egg_fried", "egg_sliced");
    private static final int TOASTED = 253;
    private static final int TOAST = 254;

    private static final String FILE = "sandwich-ingredients.json";

    /** @param meta damage value in the original, or "any" */
    private record Ingredient(String item, JsonPrimitive meta, int kind) {
        boolean isForAnyMeta() {
            return meta.getAsString().equals("any");
        }
    }

    private record Kind(int kind, int model, int thickness) {
        SandwichLayer layer() {
            Shape shape = switch (model) {
                case 1 -> Shape.LARGE;
                case 2 -> Shape.MEDIUM;
                case 3 -> Shape.SMALL;
                case 14 -> Shape.FOUR_SLICES;
                case 252 -> Shape.SPREAD;
                case TOASTED, TOAST -> Shape.TOAST;
                default -> throw new IllegalStateException("Unknown shape " + model);
            };
            if (kind == TOAST) return new SandwichLayer(kind, shape, thickness, "toast", WHITE);
            if (kind == TOASTED) return new SandwichLayer(kind, shape, thickness, "toasted", WHITE);
            if (kind >= FIRST_SPICE) return new SandwichLayer(kind, shape, thickness, "spice", DYES[kind - FIRST_SPICE]);
            if (kind < FIRST_PICTURE) return new SandwichLayer(kind, shape, thickness, "condiment", DYES[kind]);
            return new SandwichLayer(kind, shape, thickness, PICTURES.get(kind - FIRST_PICTURE), WHITE);
        }
    }

    private record Data(List<Ingredient> ingredients, List<Kind> kinds) {}

    private static final Supplier<Data> DATA = Suppliers.memoize(() -> ReferenceDataLoader.read(FILE, new TypeToken<>() {}));
    private static final Supplier<Map<Integer, SandwichLayer>> BY_NUMBER = Suppliers.memoize(() -> {
        Map<Integer, SandwichLayer> layers = new LinkedHashMap<>();
        DATA.get().kinds.forEach(kind -> layers.put(kind.kind, kind.layer()));
        return layers;
    });
    /** Needs all items to be registered. */
    private static final Supplier<Map<Item, SandwichLayer>> BY_ITEM = Suppliers.memoize(SandwichLayer::findIngredients);

    /** Everything that something on a sandwich can look like. */
    public static Iterable<SandwichLayer> all() {
        return BY_NUMBER.get().values();
    }

    /** What an ingredient looks like, or null if it does not belong on a sandwich. */
    public static @Nullable SandwichLayer of(ItemStack ingredient) {
        return BY_ITEM.get().get(ingredient.getItem());
    }

    /** All ingredients that exist. */
    static Map<Item, SandwichLayer> ingredients() {
        return BY_ITEM.get();
    }

    private static Map<Item, SandwichLayer> findIngredients() {
        Map<Item, SandwichLayer> layers = new HashMap<>();
        for (boolean forAnyMeta : new boolean[] {false, true}) {
            for (Ingredient ingredient : DATA.get().ingredients) {
                if (ingredient.isForAnyMeta() != forAnyMeta) continue;
                int meta = forAnyMeta ? OldItems.ANY_META : ingredient.meta.getAsInt();
                OldItems.find(ingredient.item, meta).forEach(item -> layers.putIfAbsent(item, BY_NUMBER.get().get(ingredient.kind)));
            }
        }
        // Newer than the original, which treats all meat of other mods like this.
        SandwichLayer raw = layers.get(Items.BEEF);
        SandwichLayer cooked = layers.get(Items.COOKED_BEEF);
        layers.put(Items.MUTTON, raw);
        layers.put(Items.RABBIT, raw);
        layers.put(Items.COOKED_MUTTON, cooked);
        layers.put(Items.COOKED_RABBIT, cooked);
        return layers;
    }
}
