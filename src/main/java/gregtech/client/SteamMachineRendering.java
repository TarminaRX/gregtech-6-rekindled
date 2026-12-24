package gregtech.client;

import gregtech.machine.steam.EngineProcess;
import gregtech.machine.steam.SteamEngineBlockEntity;
import gregtech.registry.GTSteamMachines;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Colours steam boilers and steam engines like their material, the needle of the gauge red and engines by temperature. */
final class SteamMachineRendering {
    private static final int MATERIAL_LAYER = 0;
    private static final int MOVING_LAYER = 1;
    private static final int NEEDLE = 0x400000;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;

    private SteamMachineRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTSteamMachines.boilers().forEach(boiler -> {
            int color = boiler.get().color();
            event.register((state, level, pos, layer) -> tint(layer, color, NEEDLE), boiler.get());
        });
        GTSteamMachines.engines().forEach(engine -> {
            int color = engine.get().color();
            event.register((state, level, pos, layer) -> {
                boolean isPlaced = level != null && pos != null;
                int temperature = isPlaced && level.getBlockEntity(pos) instanceof SteamEngineBlockEntity found ? found.displayedTemperature() : 0;
                return tint(layer, color, temperatureColor(temperature));
            }, engine.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTSteamMachines.boilers().forEach(boiler -> {
            int color = boiler.get().color();
            event.register((stack, layer) -> OPAQUE | tint(layer, color, NEEDLE), boiler.get());
        });
        GTSteamMachines.engines().forEach(engine -> {
            int color = engine.get().color();
            event.register((stack, layer) -> OPAQUE | tint(layer, color, temperatureColor(0)), engine.get());
        });
    }

    private static int tint(int layer, int material, int moving) {
        return switch (layer) {
            case MATERIAL_LAYER -> material;
            case MOVING_LAYER -> moving;
            default -> NO_TINT;
        };
    }

    /** From blue over green, which is where an engine runs at its normal power, to red. */
    static int temperatureColor(int temperature) {
        int halfway = EngineProcess.HOTTEST / 2;
        int shade = 0x11;
        if (temperature <= halfway) return shade * temperature << 8 | shade * (halfway - temperature);
        return shade * (temperature - halfway - 1) << 16 | shade * (EngineProcess.HOTTEST - temperature) << 8;
    }
}
