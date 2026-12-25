package gregtech.resource;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Names of the enchantments that materials give, and the texts of fights with tools. */
final class FightAssets {
    private FightAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        names.addProperty("enchantment.gregtech.werebane", "Werebane");
        names.addProperty("enchantment.gregtech.disjunction", "Disjunction");
        names.addProperty("enchantment.gregtech.dissolving", "Dissolving");
        names.addProperty("enchantment.gregtech.radioactivity", "Radioactivity");
        GeneratedPack.addEnglishNames(files, names);
    }
}
