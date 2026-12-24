package gregtech.integration;

import gregtech.integration.polymorph.PolymorphClient;
import gregtech.integration.polymorph.PolymorphIntegration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

/** Switches on support for optional mods. Their classes must not be touched unless the mod is there. */
public final class Integrations {
    private static final String POLYMORPH = "polymorph";

    private Integrations() {}

    public static void register(IEventBus modBus) {
        if (isLoaded(POLYMORPH)) PolymorphIntegration.register(modBus);
    }

    /** Only for the client. */
    public static void registerClient(IEventBus modBus) {
        if (isLoaded(POLYMORPH)) PolymorphClient.register(modBus);
    }

    private static boolean isLoaded(String mod) {
        return ModList.get().isLoaded(mod);
    }
}
