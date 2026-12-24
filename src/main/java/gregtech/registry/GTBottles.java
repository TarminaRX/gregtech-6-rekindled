package gregtech.registry;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Glass bottles of oil, which gearboxes are greased with. The original has a few hundred kinds of bottles. These are the
 * ones that count as lubricants.
 */
public final class GTBottles {
    /** How much a bottle holds, in thousandths of a bucket. */
    public static final int CAPACITY = 250;
    private record Oil(String fluid, String source) {}

    /** Good enough for wood, brass and bronze. */
    public static final TagKey<Item> EARLY_LUBRICANTS = tag("lubricants/early");
    /** Steel and everything above need the real thing. */
    public static final TagKey<Item> LUBRICANTS = tag("lubricants");

    private static final String LUBRICANT = "lubricant";
    /** Cooking oils. The fluid of the first one is named after another mod. */
    private static final List<Oil> OILS = List.of(new Oil("binnie.juiceolive", "olive"), new Oil("sunfloweroil", "sunflower"),
            new Oil("nutoil", "nut"), new Oil("seedoil", "seed"), new Oil("hempoil", "hemp"), new Oil("linoil", "lin"),
            new Oil("fishoil", "fish"), new Oil("whaleoil", "whale"));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<String, DeferredItem<Item>> BY_FLUID = registerBottles();

    private GTBottles() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(GTBottles::addToCreativeTab);
    }

    /** All of them by the name of the fluid in them. */
    public static Map<String, DeferredItem<Item>> byFluid() {
        return BY_FLUID;
    }

    public static DeferredItem<Item> lubricant() {
        return BY_FLUID.get(LUBRICANT);
    }

    private static Map<String, DeferredItem<Item>> registerBottles() {
        Map<String, DeferredItem<Item>> bottles = new LinkedHashMap<>();
        OILS.forEach(oil -> bottles.put(oil.fluid, registerBottle(oil.source + "_oil")));
        bottles.put(LUBRICANT, registerBottle(LUBRICANT));
        return Collections.unmodifiableMap(bottles);
    }

    private static DeferredItem<Item> registerBottle(String name) {
        return ITEMS.registerSimpleItem(name + "_bottle", new Item.Properties().craftRemainder(Items.GLASS_BOTTLE));
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("fluid_containers"))) BY_FLUID.values().forEach(event::accept);
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, GregTech.id(path));
    }
}
