package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTechnology;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Creates the recipes of printers, scanners and analyzers. */
final class ScannerCrafting {
    private static final int DIAMOND_PROCESSOR = 30501;
    /** Canisters of different metals that are full of honey. */
    private static final int FIRST_HONEY_CANISTER = 2008;
    private static final int LAST_HONEY_CANISTER = 2808;
    private static final int NEXT_METAL = 100;
    private static final List<String> VOLTAGES = List.of("lv", "mv", "hv", "ev", "iv");
    private static final List<String> CABLES = List.of("Tin", MaterialGroup.COPPER.originalName(), "Gold", "Aluminium", "Platinum");

    private ScannerCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (int number = 0; number < VOLTAGES.size(); number++) {
            addDesk(files, "printer", number, part("pipeTiny", "StainlessSteel"));
            addDesk(files, "visual_scanner", number, part("plate", "Lumium"));
            addAnalyzer(files, "plantalyzer", number, ShapedRecipe.tag(ItemTags.SAPLINGS.location()));
            JsonArray honey = honey();
            if (!honey.isEmpty()) addAnalyzer(files, "bumblelyzer", number, honey);
        }
    }

    private static void addDesk(Map<ResourceLocation, String> files, String machine, int number, JsonObject tool) {
        component("conveyor", number).ifPresent(conveyor -> add(files, machine, number, new ShapedRecipe("CXC", "wVh", "WMW")
                .with('X', tool).with('V', conveyor)));
    }

    private static void addAnalyzer(Map<ResourceLocation, String> files, String machine, int number, JsonElement sample) {
        component("sensor", number).ifPresent(sensor -> component("emitter", number).ifPresent(emitter ->
                add(files, machine, number, new ShapedRecipe("WEW", "XMP", "CSC").with('X', sample).with('E', emitter).with('S', sensor)
                        .with('P', ShapedRecipe.item(GTTechnology.get(DIAMOND_PROCESSOR).getId())))));
    }

    private static void add(Map<ResourceLocation, String> files, String machine, int number, ShapedRecipe recipe) {
        DeferredBlock<? extends MachineBlock> block = GTMachines.basicMachines(machine).get(number);
        ShapedRecipe.add(files, block.getId(), recipe.with('C', ShapedRecipe.tag(CircuitTags.atLeast(number + 1)))
                .with('W', part("cableGt01", CABLES.get(number)))
                .with('M', part("casingMachine", block.get().definition().parameters().getString("gt.material"))).makes(block.getId(), 1));
    }

    /** Empty as long as there is no such item, because a recipe that names one would be an error. */
    private static Optional<JsonObject> component(String kind, int number) {
        ResourceLocation item = GregTech.id("component/" + kind + "/" + VOLTAGES.get(number));
        return BuiltInRegistries.ITEM.containsKey(item) ? Optional.of(ShapedRecipe.item(item)) : Optional.empty();
    }

    /** Those that exist. */
    private static JsonArray honey() {
        JsonArray canisters = new JsonArray();
        for (int id = FIRST_HONEY_CANISTER; id <= LAST_HONEY_CANISTER; id += NEXT_METAL) {
            OldItems.find(OldItems.SMALL_THINGS, id).forEach(item -> canisters.add(ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item))));
        }
        return canisters;
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
