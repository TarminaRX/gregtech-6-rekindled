package gregtech.registry;

import gregtech.GregTech;
import gregtech.item.DescribedItem;
import gregtech.recipe.ExtruderShape;
import gregtech.recipe.ExtruderShape.Heat;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** The shapes that extruders press material through. */
public final class GTExtruderShapes {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<Heat, Map<ExtruderShape, DeferredItem<DescribedItem>>> ALL = createAll();

    private GTExtruderShapes() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(GTExtruderShapes::addToCreativeTab);
    }

    public static Map<Heat, Map<ExtruderShape, DeferredItem<DescribedItem>>> all() {
        return ALL;
    }

    private static Map<Heat, Map<ExtruderShape, DeferredItem<DescribedItem>>> createAll() {
        Map<Heat, Map<ExtruderShape, DeferredItem<DescribedItem>>> all = new EnumMap<>(Heat.class);
        for (Heat heat : Heat.values()) {
            Map<ExtruderShape, DeferredItem<DescribedItem>> shapes = new EnumMap<>(ExtruderShape.class);
            for (ExtruderShape shape : ExtruderShape.values()) {
                shapes.put(shape, ITEMS.register(shape.path(heat), DescribedItem::new));
            }
            all.put(heat, Collections.unmodifiableMap(shapes));
        }
        return Collections.unmodifiableMap(all);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("basic_machines"))) return;
        ALL.values().forEach(shapes -> shapes.values().forEach(event::accept));
    }
}
