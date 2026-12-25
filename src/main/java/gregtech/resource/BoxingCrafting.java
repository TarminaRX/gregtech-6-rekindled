package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTMachines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the recipes of boxinators, unboxinators and autocrafters. */
final class BoxingCrafting {
    /** From LV to IV. The first takes circuits of tier 1. */
    private static final List<String> VOLTAGES = List.of("lv", "mv", "hv", "ev", "iv");
    private static final List<String> CABLES = List.of("Tin", MaterialGroup.COPPER.originalName(), "Gold", "Aluminium", "Platinum");

    private BoxingCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (int tier = 0; tier < VOLTAGES.size(); tier++) {
            ResourceLocation conveyor = component("conveyor", tier);
            ResourceLocation piston = component("piston", tier);
            ResourceLocation arm = component("robot_arm", tier);
            // A recipe that names an item that does not exist would be an error.
            if (!Stream.of(conveyor, piston, arm).allMatch(BuiltInRegistries.ITEM::containsKey)) continue;
            JsonObject circuit = ShapedRecipe.tag(CircuitTags.atLeast(tier + 1));
            add(files, "boxinator", tier, "casingMachine", new ShapedRecipe("wP", "CV", "CM")
                    .with('P', ShapedRecipe.item(piston)).with('V', ShapedRecipe.item(conveyor)).with('C', circuit));
            add(files, "unboxinator", tier, "casingMachine", new ShapedRecipe("Pw", "VC", "MC")
                    .with('P', ShapedRecipe.item(piston)).with('V', ShapedRecipe.item(conveyor)).with('C', circuit));
            add(files, "autocrafter", tier, "casingMachineDouble", new ShapedRecipe("WAW", "AwA", "CMC")
                    .with('A', ShapedRecipe.item(arm)).with('W', part("cableGt01", CABLES.get(tier))).with('C', circuit));
        }
    }

    private static void add(Map<ResourceLocation, String> files, String type, int tier, String casing, ShapedRecipe recipe) {
        DeferredBlock<? extends MachineBlock> machine = GTMachines.basicMachines(type).get(tier);
        String metal = machine.get().definition().parameters().getString("gt.material");
        // An unboxinator is a boxinator in the mirror.
        ShapedRecipe.add(files, machine.getId(), recipe.with('M', part(casing, metal)).makesExactly(machine.getId(), 1));
    }

    private static ResourceLocation component(String kind, int tier) {
        return GregTech.id("component/" + kind + "/" + VOLTAGES.get(tier));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
