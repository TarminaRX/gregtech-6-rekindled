package gregtech.client;

import gregtech.registry.GTMachines;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Colours machines like their material and connects them to their screens. */
final class MachineRendering {
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;

    private MachineRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTMachines.all().forEach(block -> {
            int color = block.get().color();
            event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTMachines.all().forEach(block -> {
            int color = OPAQUE | block.get().color();
            event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block.get());
        });
    }

    static void addScreens(RegisterMenuScreensEvent event) {
        event.register(GTMachines.BASIC_MACHINE_MENU.get(), BasicMachineScreen::new);
    }
}
