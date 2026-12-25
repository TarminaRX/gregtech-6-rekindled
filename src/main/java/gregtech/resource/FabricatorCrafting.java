package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.machine.MachineBlock;
import gregtech.machine.electric.ConverterKind;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTElectric;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTechnology;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;

/** Creates the recipes of machines that make matter, and of quantum energizers. */
final class FabricatorCrafting {
    /** The numbers of laser emitters in the original. */
    private static final int ARGON = 11003;
    private static final int KRYPTON = 11004;
    private static final int XENON = 11005;
    /** The numbers of components are these plus a tier from 1. */
    private static final int FIELD_GENERATOR = 12100;
    private static final int EMITTER = 12120;
    private static final int SENSOR = 12140;
    /** Crystal processors. */
    private static final int DIAMOND = 30501;
    private static final int RUBY = 30502;
    private static final int EMERALD = 30503;
    private static final int SAPPHIRE = 30504;
    private static final int SCANNER_TIER = 3;

    private FabricatorCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addTiers(files, GTMachines.basicMachines("nanoscale_fabricator"), tier -> new ShapedRecipe("KAX", "SME", "CPC")
                .with('K', item(KRYPTON)).with('A', item(ARGON)).with('X', item(XENON))
                .with('S', item(SENSOR + tier)).with('E', item(EMITTER + tier))
                .with('C', ShapedRecipe.tag(CircuitTags.atLeast(CircuitTags.BEST_TIER))).with('P', item(SAPPHIRE)));
        addTiers(files, GTElectric.converters(ConverterKind.QUANTUM_ENERGIZER), tier -> new ShapedRecipe("CFC", "SME", "CFC")
                .with('C', item(SAPPHIRE)).with('F', item(FIELD_GENERATOR + tier)).with('S', item(SENSOR + tier)).with('E', item(EMITTER + tier)));
        addTiers(files, GTMachines.basicMachines("matter_fabricator"), tier -> new ShapedRecipe("RFS", "FMF", "RFS")
                .with('R', item(RUBY)).with('F', item(FIELD_GENERATOR + tier)).with('S', item(SAPPHIRE)));
        addTiers(files, GTMachines.basicMachines("matter_replicator"), tier -> new ShapedRecipe("EXE", "FMF", "SXS")
                .with('E', item(EMERALD)).with('X', item(EMITTER + tier)).with('F', item(FIELD_GENERATOR + tier)).with('S', item(SAPPHIRE)));
        // There is only one, and it is of the third tier.
        add(files, GTMachines.basicMachines("molecular_scanner").getFirst(), new ShapedRecipe("DXE", "FMF", "RYS")
                .with('D', item(DIAMOND)).with('X', item(EMITTER + SCANNER_TIER)).with('E', item(EMERALD))
                .with('F', item(FIELD_GENERATOR + SCANNER_TIER)).with('R', item(RUBY)).with('Y', item(SENSOR + SCANNER_TIER)).with('S', item(SAPPHIRE)));
    }

    private interface TierRecipe {
        /** @param tier from 1, like components. The casing in the middle has the letter M and is added later */
        ShapedRecipe create(int tier);
    }

    private static void addTiers(Map<ResourceLocation, String> files, List<? extends DeferredBlock<? extends MachineBlock>> tiers, TierRecipe recipe) {
        for (int tier = 1; tier <= tiers.size(); tier++) add(files, tiers.get(tier - 1), recipe.create(tier));
    }

    private static void add(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> machine, ShapedRecipe recipe) {
        String metal = machine.get().definition().parameters().getString("gt.material");
        JsonObject casing = ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("casingMachine"), metal));
        ShapedRecipe.add(files, machine.getId(), recipe.with('M', casing).makes(machine.getId(), 1));
    }

    /** By its number in the original. */
    private static JsonObject item(int number) {
        return ShapedRecipe.item(GTTechnology.get(number).getId());
    }
}
