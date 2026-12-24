package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.electric.BatteryItem;
import gregtech.machine.electric.ConverterKind;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTElectric;
import gregtech.registry.GTMachines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Creates the recipes of canning machines, injectors, electrolyzers, and of batteries and the boxes for them. */
final class CanningCrafting {
    private static final String COPPER = MaterialGroup.COPPER.originalName();
    private static final String IRON = MaterialGroup.IRON_OR_STEEL.originalName();
    /** What wires consist of, from ULV to LuV. The number of a voltage in this list is also that of its circuits. */
    private static final List<String> WIRES = List.of("Lead", "Tin", COPPER, "Gold", "Aluminium", "Platinum", "Graphene");
    /** There are no cables of graphene, because it needs no insulation. */
    private static final int LAST_WITH_CABLE = 5;
    /** The first of the machines. */
    private static final int LV = 1;
    /** From LV to IV. */
    private static final List<String> PIPES = List.of("pipeTiny", "pipeSmall", "pipeMedium", "pipeLarge", "pipeHuge");
    private static final List<String> VOLTAGES = List.of("ulv", "lv", "mv", "hv", "ev", "iv");

    /** What the original accepts in place of each other in very few recipes. */
    private static final List<String> ANY_PLASTIC = List.of("Teflon", "PVC", "Bakelite", "HardPlastic", "Plastic");
    private static final List<String> ANY_CARBON = List.of("Carbon", "Graphite");

    private CanningCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addMachines(files);
        addBatteryBoxes(files);
        addCells(files);
        GTElectric.batteries().filter(battery -> !battery.get().type().look().isCrystal()).forEach(battery -> addBattery(files, battery));
        ResourceLocation tube = GregTech.id("laser_emitter/empty");
        ShapedRecipe.add(files, tube, new ShapedRecipe("CWM", "WGx", "MTd")
                .with('W', cable("cableGt01", 2)).with('C', circuit(2)).with('M', part("plate", "Silver"))
                .with('T', part("screw", "StainlessSteel")).with('G', ShapedRecipe.tag(Tags.Items.GLASS_BLOCKS_COLORLESS.location()))
                .makes(tube, 1));
    }

    private static void addMachines(Map<ResourceLocation, String> files) {
        for (int number = 0; number < PIPES.size(); number++) {
            int voltage = LV + number;
            JsonObject pipe = part(PIPES.get(number), "StainlessSteel");

            var canningMachine = GTMachines.basicMachines("canning_machine").get(number);
            component("pump", voltage).ifPresent(pump -> addMachine(files, canningMachine, new ShapedRecipe("wPh", "UMU", "CPW")
                    .with('P', pipe).with('U', pump).with('C', circuit(voltage)).with('W', cable("cableGt01", voltage))));

            var injector = GTMachines.basicMachines("injector").get(number);
            component("piston", voltage).ifPresent(piston -> addMachine(files, injector, new ShapedRecipe("UPw", "CMW")
                    .with('P', pipe).with('U', piston).with('C', circuit(voltage)).with('W', cable("cableGt01", voltage))));

            addMachine(files, GTMachines.basicMachines("electrolyzer").get(number), new ShapedRecipe("EME", "WwW")
                    .with('E', part("wireGt01", "Platinum")).with('W', cable("cableGt01", voltage)));
        }
    }

    private static void addMachine(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> machine, ShapedRecipe recipe) {
        ShapedRecipe.add(files, machine.getId(), recipe.with('M', casing(machine)).makes(machine.getId(), 1));
    }

    /** Boxes for more than LuV have no recipe in the original. */
    private static void addBatteryBoxes(Map<ResourceLocation, String> files) {
        List<DeferredBlock<? extends MachineBlock>> boxes = GTElectric.batteryBoxes().<DeferredBlock<? extends MachineBlock>>map(box -> box).toList();
        int sizes = boxes.size() / 2;
        for (int voltage = 0; voltage < WIRES.size(); voltage++) {
            DeferredBlock<? extends MachineBlock> small = boxes.get(voltage);
            addBatteryBox(files, small, voltage, "Gt01", casing(small));
            addBatteryBox(files, boxes.get(sizes + voltage), voltage, "Gt04",
                    ShapedRecipe.item(GTElectric.converters(ConverterKind.TRANSFORMER).get(voltage).getId()));
        }
    }

    private static void addBatteryBox(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> box,
                                      int voltage, String size, JsonObject core) {
        ShapedRecipe.add(files, box.getId(), new ShapedRecipe("WKW", "WKW", "CMC")
                .with('W', part("wire" + size, WIRES.get(voltage))).with('K', cable("cable" + size, voltage))
                .with('C', circuit(voltage)).with('M', core).makes(box.getId(), 1));
    }

    private static void addCells(Map<ResourceLocation, String> files) {
        addCell(files, "lead_acid", new ShapedRecipe(" Fh", "FPF", "xF ").with('F', part("foil", "Lead")));
        addCell(files, "alkaline", potassiumCell()
                .with('M', part("dust", "Pyrolusite")).with('C', anyOf("dust", ANY_CARBON)).with('Z', part("dust", "Zinc")));
        addCell(files, "nickel_cadmium", potassiumCell()
                .with('M', part("plateCurved", "Cadmium")).with('C', part("stick", "Graphite")).with('Z', part("plateCurved", "Nickel")));
        addCell(files, "lithium_cobalt", lithiumCell("Cobalt", 4));
        addCell(files, "lithium_manganese", lithiumCell("Manganese", 6));
    }

    private static ShapedRecipe potassiumCell() {
        return new ShapedRecipe("KSM", "OPF", "CWZ")
                .with('K', part("dust", "PotassiumHydroxide")).with('S', part("plateCurved", "StainlessSteel"))
                .with('O', anyOf("ring", ANY_PLASTIC)).with('F', part("foil", "Aluminium")).with('W', part("wireGt01", IRON));
    }

    private static ShapedRecipe lithiumCell(String metal, int circuit) {
        return new ShapedRecipe("CLF", "XSG", "FLP")
                .with('C', circuit(circuit)).with('L', part("dust", "LithiumPerchlorate")).with('F', anyOf("foil", ANY_PLASTIC))
                .with('X', part("stick", metal)).with('S', part("plateCurved", "Chromium")).with('G', part("stick", "Graphite"));
    }

    private static void addCell(Map<ResourceLocation, String> files, String chemistry, ShapedRecipe recipe) {
        ResourceLocation cell = GregTech.id("battery_cell/" + chemistry + "/empty");
        ShapedRecipe.add(files, cell, recipe.with('P', part("plateCurved", "BatteryAlloy")).makes(cell, 1));
    }

    /** The more electricity a battery is for, the more cells it has. Those with lithium take better circuits. */
    private static void addBattery(Map<ResourceLocation, String> files, DeferredItem<BatteryItem> battery) {
        String chemistry = battery.get().type().chemistry();
        boolean isLithium = chemistry.startsWith("lithium_");
        int voltage = VOLTAGES.indexOf(battery.get().type().tier());
        ShapedRecipe recipe = switch (voltage) {
            case 0 -> new ShapedRecipe("Wx", isLithium ? "ZC" : "Z ", "P ");
            case 1 -> new ShapedRecipe(isLithium ? "CWx" : " Wx", "PZP", " Z ");
            case 2 -> new ShapedRecipe("WxW", "ZCZ", "PZP");
            case 3 -> new ShapedRecipe("WxW", "ZCZ", "ZPZ");
            case 4 -> new ShapedRecipe("WPW", "ZCZ", "ZZZ");
            default -> throw new IllegalStateException("No recipe for " + battery.getId());
        };
        // Below MV, only lithium needs a circuit at all.
        if (voltage >= 2 || isLithium) recipe.with('C', circuit(isLithium ? voltage + 2 : voltage));
        ShapedRecipe.add(files, battery.getId(), recipe.with('W', cable("cableGt01", voltage)).with('P', part("plate", "BatteryAlloy"))
                .with('Z', ShapedRecipe.item(GregTech.id("battery_cell/" + chemistry + "/filled"))).makes(battery.getId(), 1));
    }

    /** Empty as long as there is no such item, because a recipe that names one would be an error. */
    private static Optional<JsonObject> component(String kind, int voltage) {
        ResourceLocation item = GregTech.id("component/" + kind + "/" + VOLTAGES.get(voltage));
        return BuiltInRegistries.ITEM.containsKey(item) ? Optional.of(ShapedRecipe.item(item)) : Optional.empty();
    }

    private static JsonObject circuit(int tier) {
        return ShapedRecipe.tag(CircuitTags.atLeast(tier));
    }

    private static JsonObject cable(String form, int voltage) {
        return part(voltage <= LAST_WITH_CABLE ? form : form.replace("cable", "wire"), WIRES.get(voltage));
    }

    private static JsonObject casing(DeferredBlock<? extends MachineBlock> machine) {
        return part("casingMachine", machine.get().definition().parameters().getString("gt.material"));
    }

    private static JsonArray anyOf(String form, List<String> materials) {
        JsonArray all = new JsonArray();
        materials.forEach(material -> all.add(part(form, material)));
        return all;
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
