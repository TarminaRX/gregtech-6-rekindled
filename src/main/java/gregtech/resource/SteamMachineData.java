package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTSteamMachines;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;

/** Creates the drops and recipes of steam boilers and steam engines, and adds them to the tags of the wrench. */
final class SteamMachineData {
    private SteamMachineData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTSteamMachines.all().forEach(block -> {
            GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), MachineData.dropsItself(block));
            addToTag(files, "machines/mined_with_wrench", block);
            addToTag(files, "machine_harvest_level/" + block.get().definition().harvestLevel(), block);
        });
        GTSteamMachines.boilers().forEach(boiler -> ShapedRecipe.add(files, boiler.getId(),
                new ShapedRecipe(" P ", "PwP", "PhP")
                        .with('P', part(plateOf(boiler), boiler))
                        .makes(boiler.getId(), 1)));
        GTSteamMachines.engines().forEach(engine -> ShapedRecipe.add(files, engine.getId(),
                new ShapedRecipe("PhP", "SIS", "PwP")
                        .with('P', part(plateOf(engine), engine))
                        .with('S', part("stick", engine))
                        .with('I', part(isStrong(engine) ? "spring" : "springSmall", engine))
                        .makes(engine.getId(), 1)));
    }

    private static void addToTag(Map<ResourceLocation, String> files, String tag, DeferredBlock<?> block) {
        JsonArray entry = new JsonArray();
        entry.add(block.getId().toString());
        GeneratedPack.addToTag(files, GregTech.id("tags/block/" + tag), entry);
    }

    private static String plateOf(DeferredBlock<? extends MachineBlock> block) {
        return isStrong(block) ? "plateDense" : "plateDouble";
    }

    private static boolean isStrong(DeferredBlock<? extends MachineBlock> block) {
        return GTSteamMachines.isStrong(block.get().definition());
    }

    private static JsonObject part(String form, DeferredBlock<? extends MachineBlock> block) {
        MachineDefinition definition = block.get().definition();
        String material = definition.parameters().getString("gt.material");
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
