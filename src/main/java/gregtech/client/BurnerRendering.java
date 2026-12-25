package gregtech.client;

import gregtech.registry.GTBurners;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Colours burning boxes for fluids, heat exchangers, diesel engines and automatic tools like their material. */
final class BurnerRendering {
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;

    private BurnerRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTBurners.all().forEach(block -> {
            int color = block.get().color();
            event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTBurners.all().forEach(block -> {
            int color = OPAQUE | block.get().color();
            event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block.get());
        });
    }
}
