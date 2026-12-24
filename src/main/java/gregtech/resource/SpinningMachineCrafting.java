package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMachines;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Creates the recipes of the machines that shred, wash, mix and weave with rotation. */
final class SpinningMachineCrafting {
    /** Plates for the better tiers have more layers, and their pipes are wider. */
    private static final List<String> PLATES = List.of("plate", "plateDouble", "plateTriple", "plateQuadruple");
    private static final List<String> PIPES = List.of("pipeSmall", "pipeMedium", "pipeLarge", "pipeHuge");

    private SpinningMachineCrafting() {}

    /** @param number from 0 to 3 */
    private record Tier(int number, DeferredBlock<BasicMachineBlock> block) {
        JsonObject part(String form) {
            return SpinningMachineCrafting.part(form, block.get().definition().parameters().getString("gt.material"));
        }
    }

    static void addTo(Map<ResourceLocation, String> files) {
        addTiers(files, "shredder", tier -> new ShapedRecipe("GDG", "hMw")
                .with('G', tier.part("gearGt")).with('D', part("plateGem", "AnyDiamond")).with('M', tier.part("casingMachineDouble")));
        addTiers(files, "centrifuge", tier -> new ShapedRecipe("Gw", "SM", "Gh")
                .with('G', tier.part("gearGt")).with('S', tier.part("stickLong")).with('M', tier.part("casingMachineDouble")));
        addTiers(files, "mixer", tier -> mixer(tier, "StainlessSteel"));
        addTiers(files, "burner_mixer", tier -> mixer(tier, "Invar"));
        addTiers(files, "pressure_washer", tier -> new ShapedRecipe("RPG", "wMG")
                .with('R', part("rotor", "StainlessSteel")).with('P', part(PIPES.get(tier.number), "StainlessSteel"))
                .with('G', tier.part("gearGtSmall")).with('M', tier.part("casingMachine")));
        addTiers(files, "sluice", tier -> new ShapedRecipe("PPP", "RGR", "GMG")
                .with('P', tier.part("plateDouble")).with('R', tier.part("rotor"))
                .with('G', tier.part("gearGt")).with('M', tier.part("casingMachineDouble")));
        addTiers(files, "loom", tier -> new ShapedRecipe("ShS", "GMG", "SwS")
                .with('S', tier.part("stickLong")).with('G', tier.part("gearGt")).with('M', tier.part("casingMachine")));
    }

    private static ShapedRecipe mixer(Tier tier, String metal) {
        return new ShapedRecipe("PMP", "PRP", "hSw").with('P', part(PLATES.get(tier.number), metal)).with('R', part("rotor", metal))
                .with('M', tier.part("casingMachine")).with('S', tier.part("stick"));
    }

    private static void addTiers(Map<ResourceLocation, String> files, String machine, Function<Tier, ShapedRecipe> recipe) {
        List<DeferredBlock<BasicMachineBlock>> tiers = GTMachines.basicMachines(machine);
        for (int number = 0; number < tiers.size(); number++) {
            ResourceLocation id = tiers.get(number).getId();
            ShapedRecipe.add(files, id, recipe.apply(new Tier(number, tiers.get(number))).makes(id, 1));
        }
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
