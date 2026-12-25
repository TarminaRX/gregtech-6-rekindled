package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.machine.MachineDefinition;
import gregtech.machine.hopper.HopperKind;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialGroup;
import gregtech.pipe.item.ItemPipeType;
import gregtech.registry.GTHoppers;
import gregtech.registry.GTItemPipes;
import gregtech.registry.GTPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;

/** The crafting recipes of item pipes, hoppers, long distance pipelines and pumps, with the patterns of the original. */
final class TransportCrafting {
    /** The original's group of plastics. */
    private static final List<String> PLASTICS = List.of("Teflon", "PVC", "Bakelite", "HardPlastic", "Plastic");
    private static final String STAINLESS_STEEL = "StainlessSteel";
    /** What the five kinds of pipeline are made of. */
    private static final List<String> PIPELINE_MATERIALS =
            List.of("Electrum", STAINLESS_STEEL, MaterialGroup.TUNGSTEN.originalName(), "Adamantium", "Draconium");
    /** The faster a pump is, the wider are its pipes. */
    private static final List<String> PUMP_PIPES = List.of("pipeSmall", "pipeMedium", "pipeLarge", "pipeHuge");

    private TransportCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTItemPipes.pipes().forEach(pipe -> add(files, pipe, recipeFor(pipe.get().type())));
        for (HopperKind kind : HopperKind.values()) {
            GTHoppers.hoppers(kind).forEach(hopper -> {
                String material = materialOf(hopper.get().definition());
                ShapedRecipe recipe = kind == HopperKind.QUEUE ? new ShapedRecipe("PCP", "XCX", "wXh") : new ShapedRecipe("PwP", "XCX", " Xh");
                add(files, hopper, recipe.with('P', part("plate", material)).with('X', part("plateCurved", material)).with('C', chests()));
            });
        }
        for (int kind = 0; kind < PIPELINE_MATERIALS.size(); kind++) {
            add(files, GTPipelines.pipelines().get(kind), new ShapedRecipe("SPS", "PwP", "SPS")
                    .with('P', part("pipeMedium", PIPELINE_MATERIALS.get(kind))).with('S', plasticPlates()));
        }
        for (var end : List.of(GTPipelines.itemEnd(), GTPipelines.fluidEnd())) {
            String material = materialOf(end.get().definition());
            add(files, end, new ShapedRecipe("ZPZ", "PMP", "ZPZ").with('M', part("casingMachine", material))
                    .with('P', part("pipeMedium", material)).with('Z', plasticPlates()));
        }
        for (int tier = 0; tier < PUMP_PIPES.size(); tier++) {
            var pump = GTPipelines.pumps().get(tier);
            String material = materialOf(pump.get().definition());
            add(files, pump, new ShapedRecipe("GwG", "PMP", "RPR").with('M', part("casingMachineDouble", material))
                    .with('G', part("gearGt", material)).with('R', part("rotor", STAINLESS_STEEL))
                    .with('P', part(PUMP_PIPES.get(tier), STAINLESS_STEEL)));
        }
    }

    private static ShapedRecipe recipeFor(ItemPipeType type) {
        String material = type.material().name();
        if (!type.restrictive()) {
            ShapedRecipe recipe = type.size() == ItemPipeType.Size.MEDIUM ? new ShapedRecipe("PPP", "wzh") : new ShapedRecipe("PPP", "wzh", "PPP");
            return recipe.with('P', part(type.size() == ItemPipeType.Size.HUGE ? "plateDouble" : "plateCurved", material));
        }
        ShapedRecipe recipe = switch (type.size()) {
            case MEDIUM -> new ShapedRecipe(" h ", "RPR", " R ");
            case LARGE -> new ShapedRecipe("hR ", "RPR", " R ");
            case HUGE -> new ShapedRecipe(" h ", "RPR", "RRR");
        };
        return recipe.with('R', part("ring", MaterialGroup.STEEL.originalName())).with('P', part(type.size().texture(), material));
    }

    /** Only these two, as in the original. */
    private static JsonArray chests() {
        JsonArray chests = new JsonArray();
        for (Item chest : List.of(Items.CHEST, Items.TRAPPED_CHEST)) chests.add(ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(chest)));
        return chests;
    }

    private static JsonArray plasticPlates() {
        JsonArray plates = new JsonArray();
        PLASTICS.forEach(plastic -> plates.add(part("plate", plastic)));
        return plates;
    }

    private static String materialOf(MachineDefinition definition) {
        return definition.parameters().getString("gt.material");
    }

    private static JsonObject part(String form, String material) {
        MaterialForm shape = MaterialCatalog.get().form(form);
        return ShapedRecipe.tag(MaterialItemTags.tagOf(shape, material));
    }

    private static void add(Map<ResourceLocation, String> files, DeferredBlock<?> block, ShapedRecipe recipe) {
        ShapedRecipe.add(files, block.getId(), recipe.makesExactly(block.getId(), 1));
    }
}
