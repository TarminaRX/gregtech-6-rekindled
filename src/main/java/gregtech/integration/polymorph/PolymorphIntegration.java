package gregtech.integration.polymorph;

import com.illusivesoulworks.polymorph.api.PolymorphApi;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.BasicMachineMenu;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Lets players choose with Polymorph between recipes of a basic machine that use the same inputs. */
public final class PolymorphIntegration {
    private static final String NETWORK_VERSION = "1";

    private PolymorphIntegration() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(PolymorphIntegration::setUp);
        modBus.addListener(PolymorphIntegration::registerPayloads);
    }

    private static void setUp(FMLCommonSetupEvent event) {
        PolymorphApi polymorph = PolymorphApi.getInstance();
        // Polymorph asks this for every kind of block entity.
        polymorph.registerBlockEntity(BasicMachineBlockEntity.class, blockEntity ->
                blockEntity instanceof BasicMachineBlockEntity machine ? new MachineRecipeChoice(machine) : null);
        polymorph.registerMenu(menu -> menu instanceof BasicMachineMenu machineMenu ? machineMenu.machine() : null);
        BasicMachineBlockEntity.useRecipeSelector((machine, inputs) -> MachineRecipeChoice.of(machine).select(inputs));
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(NETWORK_VERSION).playToServer(ChooseRecipePayload.TYPE, ChooseRecipePayload.STREAM_CODEC,
                (payload, context) -> payload.apply(context.player()));
    }
}
