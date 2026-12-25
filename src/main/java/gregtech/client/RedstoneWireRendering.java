package gregtech.client;

import gregtech.GregTech;
import gregtech.registry.GTRedstoneWires;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Colours wires for redstone like their material. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
final class RedstoneWireRendering {
    private static final int INSULATION_TINT = 1;
    private static final int INSULATION_COLOR = 0x604040;
    private static final int OPAQUE = 0xFF000000;

    private RedstoneWireRendering() {}

    @SubscribeEvent
    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTRedstoneWires.wires().forEach(wire -> {
            int color = wire.get().type().color();
            event.register((state, level, pos, layer) -> layer == INSULATION_TINT ? INSULATION_COLOR : color, wire.get());
        });
    }

    @SubscribeEvent
    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTRedstoneWires.wires().forEach(wire -> {
            int color = wire.get().type().color();
            event.register((stack, layer) -> OPAQUE | (layer == INSULATION_TINT ? INSULATION_COLOR : color), wire.get());
        });
    }
}
