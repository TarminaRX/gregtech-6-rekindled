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
        GTMachines.basicMachines("sifter").forEach(sifter -> addSprung(files, sifter, "casingMachineDouble",
                new ShapedRecipe("NxN", "RMR", "SwS").with('N', part("wireFine", materialOf(sifter))).with('R', part("stick", materialOf(sifter)))));
        GTMachines.basicMachines("crusher").forEach(crusher -> addSprung(files, crusher, "casingMachineDouble",
                new ShapedRecipe("DMD", "hSw").with('D', part("gem", "AnyDiamond"))));
        GTMachines.basicMachines("squeezer").forEach(squeezer -> addSprung(files, squeezer, "casingMachineDouble",
                platesAndRod(squeezer, "plateTriple", "RS", "PM", "Pw")));
        GTMachines.basicMachines("compressor").forEach(compressor -> addSprung(files, compressor, "casingMachineDouble",
                platesAndRod(compressor, "plateQuintuple", "PPR", "wMS")));
        GTMachines.basicMachines("press").forEach(press -> addSprung(files, press, "casingMachine",
                platesAndRod(press, "plateDouble", "RS", "PM", "Pw")));
        HeatMachineCrafting.addTo(files);
        FormingMachineCrafting.addTo(files);
        SpinningMachineCrafting.addTo(files);
        MagnetismCrafting.addTo(files);
        BathCrafting.addTo(files);
        RubberCrafting.addTo(files);
        CircuitCrafting.addTo(files);
        CanningCrafting.addTo(files);
        ComponentCrafting.addTo(files);
        ElectricMachineCrafting.addTo(files);
        BoxingCrafting.addTo(files);
        FabricatorCrafting.addTo(files);
        ColdCrafting.addTo(files);
        ScannerCrafting.addTo(files);
        MultiblockCrafting.addTo(files);
        CoverCrafting.addTo(files);
    }

    /** Machines that work with strokes have a spring in their casing. */
    private static void addSprung(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> machine,
                                  String casing, ShapedRecipe recipe) {
        ShapedRecipe.add(files, machine.getId(), recipe
                .with('M', part(casing, materialOf(machine)))
                .with('S', part("spring", materialOf(machine)))
                .makes(machine.getId(), 1));
    }

    private static ShapedRecipe platesAndRod(DeferredBlock<? extends MachineBlock> machine, String plate, String... pattern) {
        return new ShapedRecipe(pattern)
                .with('P', part(plate, materialOf(machine)))
                .with('R', part("stick", materialOf(machine)));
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
