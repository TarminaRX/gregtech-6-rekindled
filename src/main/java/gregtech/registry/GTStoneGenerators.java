package gregtech.registry;

import gregtech.GregTech;
import gregtech.item.DescribedItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Registers the modules that stay in a machine and give it an endless supply of stone. */
public final class GTStoneGenerators {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    /** By their damage values in the original's "gt.multiitem.randomtools". */
    private static final Map<Integer, DeferredItem<DescribedItem>> BY_ID = new LinkedHashMap<>();

    public static final DeferredItem<DescribedItem> STONE = module(6000, "stone");
    public static final DeferredItem<DescribedItem> BASALT = module(6001, "basalt");
    public static final DeferredItem<DescribedItem> BLACKSTONE = module(6002, "blackstone");

    private GTStoneGenerators() {}

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    public static Map<Integer, DeferredItem<DescribedItem>> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    private static DeferredItem<DescribedItem> module(int id, String rock) {
        DeferredItem<DescribedItem> item = ITEMS.register("stone_generator/" + rock, DescribedItem::new);
        BY_ID.put(id, item);
        return item;
    }
}
