package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMachines;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;

/** Creates the recipes of machines. The one of the brick burning box is a file, because it is the only one of its kind. */
final class MachineCrafting {
    private static final JsonObject BRICKS = ShapedRecipe.item(ResourceLocation.withDefaultNamespace("bricks"));
    private static final String COPPER = "AnyCopper";

    private MachineCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTMachines.solidBurningBoxes().stream()
                .filter(box -> box.get().definition().originalClass().endsWith("GeneratorMetal"))
                .forEach(box -> addBurningBox(files, box));
        GTMachines.basicMachines("oven").forEach(oven -> ShapedRecipe.add(files, oven.getId(), new ShapedRecipe("wMh", "BCB")
                .with('M', part("casingMachine", materialOf(oven)))
                .with('C', part("plateDouble", COPPER))
                .with('B', BRICKS)
                .makes(oven.getId(), 1)));
        HeatMachineCrafting.addTo(files);
    }

    private static void addBurningBox(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> box) {
        boolean dense = box.get().definition().displayName().startsWith("Dense");
        ShapedRecipe.add(files, box.getId(), new ShapedRecipe("PCP", "PwP", "BBB")
                .with('P', part(dense ? "plateQuintuple" : "plate", materialOf(box)))
                .with('C', part(dense ? "plateDense" : "plateDouble", COPPER))
                .with('B', BRICKS)
                .makes(box.getId(), 1));
    }

    private static String materialOf(DeferredBlock<? extends MachineBlock> machine) {
        MachineDefinition definition = machine.get().definition();
        return definition.parameters().getString("gt.material");
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
