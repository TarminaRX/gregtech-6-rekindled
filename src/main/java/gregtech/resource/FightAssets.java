package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.tool.OriginalToolStats;
import gregtech.tool.fight.DeathMessages;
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
        names.addProperty("tooltip.gregtech.tool.durability_line", "Durability: %s");
        names.addProperty("tooltip.gregtech.tool.melee_line", "Melee Damage: %s");
        names.addProperty("tooltip.gregtech.tool.melee_base_line", "Melee Damage: +%s");
        names.addProperty("tooltip.gregtech.tool.hearts", " (= %s Hearts)");
        names.addProperty("tooltip.gregtech.tool.durability_multiplier", "Durability: x%s");
        names.addProperty("tooltip.gregtech.tool.base_level", "Level: +%s");
        names.addProperty("tooltip.gregtech.tool.speed_multiplier", "Mining Speed: x%s");
        names.addProperty("tooltip.gregtech.tool.unburnable", "Unburnable!");
        // The original's own words, with the victim first and the killer second.
        for (OriginalToolStats.Stats tool : OriginalToolStats.all().values()) {
            if (tool.deathMessage == null) continue;
            String message = tool.deathMessage.replace("%", "%%").replace("[VICTIM]", "%1$s").replace("[KILLER]", "%2$s");
            names.addProperty(DeathMessages.key(tool.id), message);
        }
        GeneratedPack.addEnglishNames(files, names);
    }
}
