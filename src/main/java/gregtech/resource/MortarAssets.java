package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTMortars;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Connects all mortars to their shared model, {@code models/block/mortar.json}. Only the tint of the pestle differs. */
final class MortarAssets {
    private static final ResourceLocation MODEL = GregTech.id("block/mortar");

    private MortarAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject blockState = JsonParser.parseString("""
                {"variants": {"": {"model": "%s"}}}""".formatted(MODEL)).getAsJsonObject();
        JsonObject itemModel = JsonParser.parseString("""
                {"parent": "%s"}""".formatted(MODEL)).getAsJsonObject();
        GTMortars.all().forEach(block -> {
            GeneratedPack.addJson(files, block.getId().withPrefix("blockstates/"), blockState);
            GeneratedPack.addJson(files, block.getId().withPrefix("models/item/"), itemModel);
        });
    }
}
