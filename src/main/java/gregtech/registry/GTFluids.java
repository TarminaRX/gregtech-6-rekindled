package gregtech.registry;

import gregtech.GregTech;
import gregtech.item.FluidDisplayItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything about fluids. So far that is only the item that shows them. */
public final class GTFluids {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);

    public static final DeferredItem<FluidDisplayItem> FLUID_DISPLAY = ITEMS.register("fluid_display", FluidDisplayItem::new);

    private GTFluids() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
