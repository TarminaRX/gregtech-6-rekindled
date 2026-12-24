package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTMachines;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;

/**
 * Creates the recipes of the machines that run on heat. All of them have a plate of copper that takes up the heat.
 */
final class HeatMachineCrafting {
    private static final JsonObject BRICKS = ShapedRecipe.item(ResourceLocation.withDefaultNamespace("bricks"));
    private static final String COPPER = "AnyCopper";
    private static final JsonObject GLASS = ShapedRecipe.tag(ResourceLocation.fromNamespaceAndPath("c", "glass_blocks/colorless"));
    /** Pipes and hot wires of distilleries. The better ones have thicker ones, whatever they are made of themselves. */
    private static final List<String> DISTILLERY_PIPES = List.of("pipeTiny", "pipeSmall", "pipeMedium", "pipeLarge");
    private static final List<String> DISTILLERY_WIRES = List.of("wireGt02", "wireGt04", "wireGt08", "wireGt16");
    private static final List<String> DISTILLERY_WIRE_METALS = List.of("Constantan", "Kanthal", "Nichrome", "Carborundum");
    /** Plates for the better tiers have more layers. */
    private static final List<String> THICKER_PLATES = List.of("plateDouble", "plateTriple", "plateQuadruple", "plateQuintuple");

    private final Map<ResourceLocation, String> files;

    private HeatMachineCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        new HeatMachineCrafting(files).addAll();
    }

    private void addAll() {
        addTiers("roaster", tier -> piped(tier, "wPh", "PMP", "BCB"));
        addTiers("dryer", tier -> piped(tier, "wPh", "BMB", "BCB"));
        addTiers("smelter", tier -> piped(tier, "wUh", "PMP", "BCB")
                .with('U', crucible(List.of("tungsten", "carbon", "carbon", "tantalum_hafnium_carbide").get(tier.number))));
        addTiers("crystallisation_crucible", tier -> new ShapedRecipe("wUh", "PMP", "BCB")
                .with('P', tier.part("pipeMedium")).with('M', tier.part("casingMachineDouble"))
                .with('B', BRICKS).with('C', part("plateDouble", COPPER))
                .with('U', crucible(tier.number == 0 ? "quartz" : "iridium")));
        addTiers("laminator", tier -> new ShapedRecipe("SwS", "GMG", "SCS")
                .with('S', tier.part("stick")).with('G', tier.part("gearGtSmall")).with('M', tier.part("casingMachine"))
                .with('C', part("plateDouble", COPPER)));
        addTiers("extruder", tier -> new ShapedRecipe("GPw", "PMS", "GPD")
                .with('G', tier.part("gearGt")).with('M', tier.part("casingMachineDouble"))
                .with('P', tier.number == 0 ? tier.part("plate") : part(THICKER_PLATES.get(tier.number - 1), "TungstenCarbide"))
                .with('S', part("toolHeadBuzzSaw", tier.number == 0 ? tier.material() : "TungstenCarbide"))
                .with('D', part("dust", "AnyDiamond")));
        addTiers("steam_cracker", tier -> new ShapedRecipe("IwI", "PMP", "ICI")
                .with('P', tier.part("pipeMedium")).with('M', tier.part("casingMachineDouble"))
                .with('I', part(THICKER_PLATES.get(tier.number), "Invar")).with('C', part(THICKER_PLATES.get(tier.number), COPPER)));
        addTiers("catalytic_cracker", tier -> new ShapedRecipe("IPI", "ZMZ", "ICI")
                .with('P', tier.part("pipeQuadruple")).with('M', tier.part("casingMachineDouble")).with('Z', part("dust", "Zeolite"))
                .with('I', part(THICKER_PLATES.get(tier.number), "Invar")).with('C', part(THICKER_PLATES.get(tier.number), COPPER)));
        addTiers("distillery", tier -> new ShapedRecipe("GPG", "WMW", "hCw")
                .with('G', GLASS).with('P', part(DISTILLERY_PIPES.get(tier.number), "StainlessSteel"))
                .with('W', part(DISTILLERY_WIRES.get(tier.number), DISTILLERY_WIRE_METALS.get(tier.number)))
                .with('M', tier.part("casingMachine")).with('C', part("plateDouble", COPPER)));
        addTiers("melter", tier -> piped(tier, "wUh", "PMP", "BCB").with('U', crucible("ceramic")));
        addTiers("fermenter", tier -> new ShapedRecipe("wMh", "PPP", "BCB")
                .with('P', tier.part("pipeLarge")).with('M', tier.part("casingMachine"))
                .with('B', BRICKS).with('C', part("plateDouble", COPPER)));
    }

    /** @param number from 0 to 3 */
    private record Tier(int number, DeferredBlock<BasicMachineBlock> block) {
        String material() {
            return block.get().definition().parameters().getString("gt.material");
        }

        JsonObject part(String form) {
            return HeatMachineCrafting.part(form, material());
        }
    }

    private interface Recipe {
        ShapedRecipe of(Tier tier);
    }

    private void addTiers(String machine, Recipe recipe) {
        List<DeferredBlock<BasicMachineBlock>> tiers = GTMachines.basicMachines(machine);
        for (int number = 0; number < tiers.size(); number++) {
            ResourceLocation id = tiers.get(number).getId();
            ShapedRecipe.add(files, id, recipe.of(new Tier(number, tiers.get(number))).makes(id, 1));
        }
    }

    /** What most of them share. */
    private static ShapedRecipe piped(Tier tier, String... pattern) {
        return new ShapedRecipe(pattern).with('P', tier.part("pipeMedium")).with('M', tier.part("casingMachine"))
                .with('B', BRICKS).with('C', part("plateDouble", COPPER));
    }

    private static JsonObject crucible(String material) {
        ResourceLocation id = GregTech.id("crucible/" + material);
        if (GTCrucibles.crucibles().stream().noneMatch(crucible -> crucible.getId().equals(id))) {
            throw new IllegalArgumentException("There is no crucible of " + material);
        }
        return ShapedRecipe.item(id);
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
