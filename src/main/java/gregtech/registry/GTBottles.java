package gregtech.registry;

import gregtech.GregTech;
import gregtech.drink.BottleItem;
import gregtech.drink.CloudedBottleItem;
import gregtech.drink.Drinks;
import gregtech.drink.Drinks.Container;
import gregtech.drink.HolyWaterItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Registers all glass bottles of the original: juices, smoothies, wines and stronger things, sauces, oils, dyes, and what
 * else fits into one. They come from {@code reference/drink-stats.json}.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTBottles {
    public static final String ORIGINAL_ID = GregTech.MOD_ID + ":gt.multiitem.bottles";
    /** Good enough for wood, brass and bronze. */
    public static final TagKey<Item> EARLY_LUBRICANTS = tag("lubricants/early");
    /** Steel and everything above need the real thing. */
    public static final TagKey<Item> LUBRICANTS = tag("lubricants");

    private static final String LUBRICANT = "lubricant";
    private static final int HOLY_WATER = 1700;
    private static final int CLOUDED = 32_761;
    /** The purple drink. */
    private static final int TAB_ICON = 1600;
    /** Bottles that others have registered: mercury for thermometers, and glue for barrels. */
    static final int MERCURY = 32_765;
    private static final int GLUE = 32_766;
    /** From here on come dyes, in groups of 16. */
    private static final int FIRST_DYE = 32_100;
    private static final int COLORS = 16;
    private static final String[] COLOR_NAMES = {"black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray",
            "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white"};
    /** These were here before all others, and have kept their names. */
    private static final Map<Integer, String> OLDEST = Map.of(1000, "olive_oil_bottle", 1001, "sunflower_oil_bottle", 1002, "nut_oil_bottle",
            1003, "seed_oil_bottle", 1004, "hemp_oil_bottle", 1005, "lin_oil_bottle", 1006, "fish_oil_bottle", 1007, "whale_oil_bottle",
            32_764, "lubricant_bottle");
    /** Players see the same name on these, but not the same colour. */
    private static final Map<Integer, String> NAMESAKES = Map.of(100, "white_grape_juice", 103, "red_grape_juice", 109, "green_grape_juice",
            110, "purple_grape_juice", 105, "white_grape_smoothie", 106, "red_grape_smoothie", 107, "green_grape_smoothie",
            108, "purple_grape_smoothie", 1102, "spoiled_milk");

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final Map<Integer, DeferredItem<Item>> BY_ID = new LinkedHashMap<>();
    /** Those that count as lubricants, by what is in them. */
    private static final Map<String, DeferredItem<Item>> OILS = new LinkedHashMap<>();

    static {
        for (Container bottle : Drinks.bottles()) {
            if (bottle.id() == MERCURY || bottle.id() == GLUE) continue;
            DeferredItem<Item> item = ITEMS.register(pathOf(bottle), () -> switch (bottle.id()) {
                case HOLY_WATER -> new HolyWaterItem(bottle.stackSize());
                case CLOUDED -> new CloudedBottleItem();
                default -> new BottleItem(bottle.stackSize(), bottle.isDrinkable(), !bottle.tooltip().isEmpty());
            });
            BY_ID.put(bottle.id(), item);
            if (OLDEST.containsKey(bottle.id())) OILS.put(bottle.contents().fluid(), item);
        }
        TABS.register("bottles", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.bottles"))
                .icon(() -> BY_ID.get(TAB_ICON).toStack())
                .displayItems((parameters, output) -> {
                    Set<Integer> hidden = Drinks.bottles().stream().filter(Container::isHidden).map(Container::id)
                            .collect(Collectors.toSet());
                    BY_ID.forEach((id, item) -> {
                        if (!hidden.contains(id)) output.accept(item);
                    });
                    output.accept(GTTanks.MERCURY_BOTTLE);
                    output.accept(GTWoods.GLUE_BOTTLE);
                })
                .build());
    }

    private GTBottles() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(GTBottles::addToCreativeTab);
    }

    /** All bottles by their damage value in the original, but for those of mercury and glue, which others have registered. */
    public static Map<Integer, DeferredItem<Item>> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    /** Those with oil, which count as lubricants, by the name of the fluid in them. */
    public static Map<String, DeferredItem<Item>> byFluid() {
        return Collections.unmodifiableMap(OILS);
    }

    public static DeferredItem<Item> lubricant() {
        return OILS.get(LUBRICANT);
    }

    private static String pathOf(Container bottle) {
        int id = bottle.id();
        if (OLDEST.containsKey(id)) return OLDEST.get(id);
        if (NAMESAKES.containsKey(id)) return "bottle/" + NAMESAKES.get(id);
        String name = bottle.displayName().replaceAll(" [Bb]ottle$|^Bottled? (o'|of )?", "").replace("'", "").replace('ñ', 'n')
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        boolean isDye = id >= FIRST_DYE && id < FIRST_DYE + 3 * COLORS;
        return "bottle/" + name + (isDye ? "/" + COLOR_NAMES[(id - FIRST_DYE) % COLORS] : "");
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("fluid_containers"))) OILS.values().forEach(event::accept);
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, GregTech.id(path));
    }
}
