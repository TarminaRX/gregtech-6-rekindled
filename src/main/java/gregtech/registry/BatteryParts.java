package gregtech.registry;

import gregtech.GregTech;
import gregtech.machine.electric.BatteryCellTank;
import gregtech.registry.GTTechnology.Entry;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import java.util.List;

/**
 * The cells that batteries are made of. They are filled in a canning machine, or by hand at anything that holds the fluid.
 * The numbers start at 20000, and the filled one follows the empty one.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class BatteryParts {
    private static final String TO_FILL = "Battery Part (doesn't require Canning Machine!)";
    private static final String TO_USE = "Battery Part";

    static final List<Entry> ENTRIES = List.of(
            item(20000, "battery_cell/lead_acid/empty", "Lead-Acid Cell (Empty)", TO_FILL),
            item(20001, "battery_cell/lead_acid/filled", "Lead-Acid Cell (Filled)", TO_USE),
            item(20002, "battery_cell/alkaline/empty", "Alkaline Button Cell (Empty)", TO_FILL),
            item(20003, "battery_cell/alkaline/filled", "Alkaline Button Cell (Filled)", TO_USE),
            item(20004, "battery_cell/nickel_cadmium/empty", "Nickel-Cadmium Cell (Empty)", TO_FILL),
            item(20005, "battery_cell/nickel_cadmium/filled", "Nickel-Cadmium Cell (Filled)", TO_USE),
            item(20006, "battery_cell/lithium_cobalt/empty", "Lithium-Cobalt Cell (Empty)", TO_FILL),
            item(20007, "battery_cell/lithium_cobalt/filled", "Lithium-Cobalt Cell (Filled)", TO_USE),
            item(20008, "battery_cell/lithium_manganese/empty", "Lithium-Manganese Cell (Empty)", TO_FILL),
            item(20009, "battery_cell/lithium_manganese/filled", "Lithium-Manganese Cell (Filled)", TO_USE));

    /**
     * What a kind of cell is filled with.
     *
     * @param id    number of the empty one in the original
     * @param fluid name in the original
     */
    private record Filling(int id, String fluid, int amount) {}

    private static final List<Filling> FILLINGS = List.of(
            new Filling(20000, "sulfuricacid", 2000),
            new Filling(20002, "ic2distilledwater", 1000),
            new Filling(20004, "ic2distilledwater", 1000),
            new Filling(20006, "hydrochloricacid", 2000),
            new Filling(20008, "hydrogenfluoride", 2000));

    private BatteryParts() {}

    @SubscribeEvent
    static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (Filling filling : FILLINGS) {
            var empty = GTTechnology.get(filling.id);
            var filled = GTTechnology.get(filling.id + 1);
            event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) ->
                    new BatteryCellTank(stack, filled.get(), GTFluids.get(filling.fluid), filling.amount), empty, filled);
        }
    }

    private static Entry item(int id, String path, String name, String tooltip) {
        return new Entry(id, path, name, tooltip, false);
    }
}
