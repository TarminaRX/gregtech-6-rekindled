package gregtech.client;

import gregtech.block.mortar.MortarBlock;
import gregtech.material.MaterialCatalog;
import gregtech.material.MatterState;
import gregtech.registry.GTClayware;
import gregtech.registry.GTMortars;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Tints the bowl of a mortar like ceramic and its pestle like the material it is made of. The ceramic bowl on its own is here as well. */
final class MortarRendering {
    private static final int BOWL_LAYER = 0;
    private static final int OPAQUE = 0xFF000000;

    private MortarRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTMortars.all().forEach(block -> {
            int bowl = bowlTint(block.get());
            int pestle = pestleTint(block.get());
            event.register((state, level, pos, layer) -> layer == BOWL_LAYER ? bowl : pestle, block.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTMortars.all().forEach(block -> {
            int bowl = bowlTint(block.get());
            int pestle = pestleTint(block.get());
            event.register((stack, layer) -> layer == BOWL_LAYER ? bowl : pestle, block);
        });
        int ceramic = MaterialCatalog.get().material("Ceramic").colors().opaqueArgb(MatterState.SOLID);
        event.register((stack, layer) -> ceramic, GTClayware.CERAMIC_BOWL);
    }

    private static int bowlTint(MortarBlock block) {
        return OPAQUE | block.type().definition().parameters().getInt("gt.color");
    }

    private static int pestleTint(MortarBlock block) {
        return block.type().pestle().colors().opaqueArgb(MatterState.SOLID);
    }
}
