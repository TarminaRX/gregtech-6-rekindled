package gregtech.registry;

import gregtech.GregTech;
import gregtech.item.DescribedItem;
import gregtech.material.MaterialUnits;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Tags with a number that stay in a machine and tell it which of several recipes to use. The original calls the item
 * {@code gt.integrated_circuit}, although it is no longer a circuit.
 */
public final class GTSelectorTags {
    public static final String ORIGINAL_ID = "gregapi:gt.integrated_circuit";
    private static final int COUNT = 25;
    /** Four small gears and three rods. */
    public static final long IRON_CONTENTS = MaterialUnits.UNIT / 2 * 11;

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final List<DeferredItem<DescribedItem>> ALL = IntStream.range(0, COUNT)
            .mapToObj(number -> ITEMS.register("selector_tag/" + number, DescribedItem::new)).toList();

    private GTSelectorTags() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(GTSelectorTags::addToCreativeTab);
    }

    /** One item for each number, starting with 0. */
    public static List<DeferredItem<DescribedItem>> all() {
        return ALL;
    }

    /** Like the original, which only shows the one that the others are made from. */
    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("basic_machines"))) event.accept(ALL.getFirst());
    }
}
