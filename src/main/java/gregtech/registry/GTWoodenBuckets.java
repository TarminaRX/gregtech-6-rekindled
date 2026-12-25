package gregtech.registry;

import gregtech.GregTech;
import gregtech.drink.Drinks;
import gregtech.drink.Drinks.Container;
import gregtech.drink.WoodenBucketItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registers wooden buckets, which hold one of 18 things each, in nine kinds that only differ in their hoops.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTWoodenBuckets {
    /** So many numbers belong to one metal. The first is the empty bucket. */
    public static final int VARIANTS = 100;
    public static final int WATER = 1;
    public static final int SEA_WATER = 5;
    public static final int DIRTY_WATER = 9;
    private static final int SPOILED_MILK = 11;
    private static final int FIRST = 2000;
    /** By their names in the port. The original's material of the first is any copper. */
    public static final List<String> METALS = List.of("copper", "tin", "zinc", "lead", "bismuth", "brass", "bronze", "bismuth_bronze", "gold");

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<Integer, DeferredItem<WoodenBucketItem>> BY_ID = new LinkedHashMap<>();

    static {
        for (Container bucket : Drinks.buckets()) {
            String metal = METALS.get((bucket.id() - FIRST) / VARIANTS);
            BY_ID.put(bucket.id(), ITEMS.register("wooden_bucket/" + metal + "/" + contentName(bucket), () -> new WoodenBucketItem(bucket)));
        }
    }

    private GTWoodenBuckets() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(GTWoodenBuckets::addToCreativeTab);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(
                () -> BY_ID.values().forEach(bucket -> bucket.get().registerDispensing())));
    }

    /** All of them by their damage value among the original's small things. */
    public static Map<Integer, DeferredItem<WoodenBucketItem>> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    /** What is in it, such as {@code sea_water}, or {@code empty}. */
    public static String contentName(Container bucket) {
        if (bucket.id() % VARIANTS == SPOILED_MILK) return "spoiled_milk";
        return bucket.tooltip().replaceAll(" \\(.*", "").toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("fluid_containers"))) BY_ID.values().forEach(event::accept);
    }
}
