package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMachines;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Creates the recipes of freezers and cryo mixers. */
final class ColdCrafting {
    private static final String STEEL = "StainlessSteel";
    /** For each tier. The last one takes no more steel than the one before, but more silicon. */
    private static final List<String> STEEL_PLATES = List.of("plate", "plateDouble", "plateTriple", "plateQuadruple", "plateQuadruple");
    private static final List<String> SILICON_PLATES = List.of("plate", "plateDouble", "plateTriple", "plateQuadruple", "plateQuintuple");

    private ColdCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addTiers(files, "freezer", () -> new ShapedRecipe("hPw", "PMP", "PSP"));
        addTiers(files, "cryo_mixer", () -> new ShapedRecipe("PMP", "PRP", "hSw").with('R', part("rotor", STEEL)));
    }

    private static void addTiers(Map<ResourceLocation, String> files, String machine, Supplier<ShapedRecipe> recipe) {
        List<DeferredBlock<BasicMachineBlock>> tiers = GTMachines.basicMachines(machine);
        for (int number = 0; number < tiers.size(); number++) {
            DeferredBlock<BasicMachineBlock> tier = tiers.get(number);
            ShapedRecipe.add(files, tier.getId(), recipe.get()
                    .with('P', part(STEEL_PLATES.get(number), STEEL)).with('S', part(SILICON_PLATES.get(number), "Silicon"))
                    .with('M', part("casingMachine", tier.get().definition().parameters().getString("gt.material")))
                    .makes(tier.getId(), 1));
        }
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
