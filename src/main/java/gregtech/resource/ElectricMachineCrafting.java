package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.energy.VoltageTier;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTechnology;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Creates the recipes of electric mixers, looms and sifters, slicers and their blades, and lightning processors. */
final class ElectricMachineCrafting {
    private static final String STAINLESS_STEEL = "StainlessSteel";

    /**
     * What differs between the voltages, apart from the metal of the machine.
     *
     * @param mixerPlate the walls of a mixer, which are always stainless steel
     * @param coil       wire of iron or steel in a lightning processor
     * @param wire       what its other wires are made of
     */
    private record Tier(String mixerPlate, String coil, String wire) {}

    /** From LV to IV. */
    private static final List<Tier> TIERS = List.of(
            new Tier("plate", "wireGt01", "Tin"),
            new Tier("plateDouble", "wireGt02", MaterialGroup.COPPER.originalName()),
            new Tier("plateTriple", "wireGt04", "Gold"),
            new Tier("plateQuadruple", "wireGt08", "Aluminium"),
            new Tier("plateQuadruple", "wireGt16", "Platinum"));

    private static final int BLADE_FRAME = 10900;

    private ElectricMachineCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (int voltage = 1; voltage <= TIERS.size(); voltage++) {
            Tier tier = TIERS.get(voltage - 1);
            addMachine(files, "electric_mixer", voltage, "casingMachine", new ShapedRecipe("PMP", "PRP", "hOw")
                    .with('P', part(tier.mixerPlate, STAINLESS_STEEL)).with('R', part("rotor", STAINLESS_STEEL)).with('O', component("motor", voltage)));
            addMachine(files, "electric_loom", voltage, "casingMachine", new ShapedRecipe("LhL", "OMO", "LwL")
                    .with('L', part("stickLong", metal("electric_loom", voltage))).with('O', component("motor", voltage)));
            addMachine(files, "electric_sifter", voltage, "casingMachineDouble", new ShapedRecipe("NxN", "RMR", "PwP")
                    .with('N', part("wireFine", metal("electric_sifter", voltage))).with('R', part("stick", metal("electric_sifter", voltage)))
                    .with('P', component("piston", voltage)));
            addMachine(files, "slicer", voltage, "casingMachine", new ShapedRecipe("PRw", "VMC")
                    .with('P', component("piston", voltage)).with('V', component("conveyor", voltage))
                    .with('R', part("stick", metal("slicer", voltage))).with('C', ShapedRecipe.tag(CircuitTags.atLeast(voltage))));
            addMachine(files, "lightning_processor", voltage, "casingMachine", new ShapedRecipe("IxI", "WwW", "IMI")
                    .with('I', part(tier.coil, MaterialGroup.IRON_OR_STEEL.originalName())).with('W', part("wireGt04", tier.wire)));
        }
        blades(BLADE_FRAME).ifPresent(frame -> addBlades(files, ShapedRecipe.item(frame)));
    }

    private static void addMachine(Map<ResourceLocation, String> files, String machine, int voltage, String casing, ShapedRecipe recipe) {
        ResourceLocation id = GTMachines.basicMachines(machine).get(voltage - 1).getId();
        ShapedRecipe.add(files, id, recipe.with('M', part(casing, metal(machine, voltage))).makes(id, 1));
    }

    private static void addBlades(Map<ResourceLocation, String> files, JsonObject frame) {
        addBlades(files, 0, new ShapedRecipe(" R ", "RhR", " R ").with('R', part("stick", STAINLESS_STEEL)));
        addBlades(files, 1, sharp(frame, "B f", "BO ", "B s"));
        addBlades(files, 2, sharp(frame, " Bf", "BOB", " Bs"));
        addBlades(files, 3, sharp(frame, "B B", "s f", "BOB"));
        addBlades(files, 4, sharp(frame, "B B", "sRf", "BOB").with('R', part("ring", STAINLESS_STEEL)));
        addBlades(files, 5, sharp(frame, " Of", "BBB", "  s"));
        addBlades(files, 6, sharp(frame, "fB ", "B s", " O "));
        addBlades(files, 7, sharp(frame, "fB ", "BRs", " O ").with('R', part("ring", STAINLESS_STEEL)));
    }

    private static ShapedRecipe sharp(JsonObject frame, String... pattern) {
        return new ShapedRecipe(pattern).with('O', frame).with('B', part("plateTiny", STAINLESS_STEEL));
    }

    private static void addBlades(Map<ResourceLocation, String> files, int number, ShapedRecipe recipe) {
        ResourceLocation id = blades(BLADE_FRAME + number).orElseThrow();
        ShapedRecipe.add(files, id, recipe.makes(id, 1));
    }

    /** By their number in the original. Empty without such an item, because a recipe that names one would be an error. */
    private static Optional<ResourceLocation> blades(int number) {
        return GTTechnology.entries().stream().filter(entry -> entry.id() == number).findFirst().map(entry -> GTTechnology.get(number).getId());
    }

    private static JsonObject component(String kind, int voltage) {
        return ShapedRecipe.item(GregTech.id("component/" + kind + "/" + VoltageTier.nameOf(voltage).toLowerCase(Locale.ROOT)));
    }

    private static String metal(String machine, int voltage) {
        return GTMachines.basicMachines(machine).get(voltage - 1).get().definition().parameters().getString("gt.material");
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
