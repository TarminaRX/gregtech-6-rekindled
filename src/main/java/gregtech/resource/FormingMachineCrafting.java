package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTMachines;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Creates the recipes of the machines that turn, cut, roll and bend. They are little more than gears in a casing. */
final class FormingMachineCrafting {
    private static final String ANY_DIAMOND = MaterialGroup.DIAMOND.originalName();
    private static final String DOUBLE_CASING = "casingMachineDouble";

    private final Map<ResourceLocation, String> files;

    private FormingMachineCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        new FormingMachineCrafting(files).addAll();
    }

    private void addAll() {
        addTiers("lathe", DOUBLE_CASING, List.of("TDS", "dMG"), recipe -> recipe.with('D', part("plateGemTiny", ANY_DIAMOND)));
        addTiers("rolling_mill", DOUBLE_CASING, List.of("Gh", "M ", "Gw"), UnaryOperator.identity());
        addTiers("roll_bender", DOUBLE_CASING, List.of("wS ", "GMG", " Sh"), UnaryOperator.identity());
        addTiers("roll_former", DOUBLE_CASING, List.of("wG ", "GMG", " Gh"), UnaryOperator.identity());
        addTiers("cluster_mill", "casingMachineQuadruple", List.of("SSS", "wGh", "SMS"), UnaryOperator.identity());
        addTiers("wiremill", "casingMachine", List.of("SGS", "wMh"), UnaryOperator.identity());
        // Without the red ones, which are newer than the original.
        addTiers("sanding_machine", DOUBLE_CASING, List.of("SGS", "XXX", "wMh"),
                recipe -> recipe.with('X', ShapedRecipe.tag(Tags.Items.SANDSTONE_UNCOLORED_BLOCKS.location())));

        List<DeferredBlock<BasicMachineBlock>> buzzsaws = GTMachines.basicMachines("buzzsaw");
        for (DeferredBlock<BasicMachineBlock> buzzsaw : buzzsaws) {
            String blade = buzzsaw == buzzsaws.getFirst() ? MaterialGroup.STEEL.originalName() : "CobaltBrass";
            add(buzzsaw, DOUBLE_CASING, List.of("DBS", "wMS"), recipe -> recipe
                    .with('D', part("dust", ANY_DIAMOND)).with('B', part("toolHeadBuzzSaw", blade)));
        }
    }

    private void addTiers(String machine, String casing, List<String> pattern, UnaryOperator<ShapedRecipe> others) {
        GTMachines.basicMachines(machine).forEach(tier -> add(tier, casing, pattern, others));
    }

    /** @param others adds the ingredients that are not a gear, a screw or the casing of the machine's own metal */
    private void add(DeferredBlock<BasicMachineBlock> machine, String casing, List<String> pattern, UnaryOperator<ShapedRecipe> others) {
        String metal = machine.get().definition().parameters().getString("gt.material");
        ShapedRecipe recipe = others.apply(new ShapedRecipe(pattern));
        Map.of('M', casing, 'G', "gearGt", 'S', "gearGtSmall", 'T', "screw").forEach((letter, form) -> {
            if (pattern.stream().anyMatch(row -> row.indexOf(letter) >= 0)) recipe.with(letter, part(form, metal));
        });
        ShapedRecipe.add(files, machine.getId(), recipe.makes(machine.getId(), 1));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
