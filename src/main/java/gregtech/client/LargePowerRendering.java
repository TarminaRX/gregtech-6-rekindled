package gregtech.client;

import gregtech.GregTech;
import gregtech.registry.LargePowerMachines;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Colours the needle on large boilers. Runs after {@link MultiblockRendering}, which only colours the material, and replaces it. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
final class LargePowerRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int NEEDLE = 0x400000;

    private LargePowerRendering() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        LargePowerMachines.boilers().forEach(boiler -> {
            int color = boiler.get().color();
            event.register((state, level, pos, layer) -> SteamMachineRendering.tint(layer, color, NEEDLE), boiler.get());
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        LargePowerMachines.boilers().forEach(boiler -> {
            int color = boiler.get().color();
            event.register((stack, layer) -> OPAQUE | SteamMachineRendering.tint(layer, color, NEEDLE), boiler.get());
        });
    }
}
