package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.machine.storage.DungeonLoot;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Names of the original's own kinds of treasure, as chests that still hold it show them. */
public final class LootAssets {
    private LootAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        DungeonLoot.OWN.forEach(kind -> names.addProperty(kind.translationKey(), kind.englishName()));
        GeneratedPack.addEnglishNames(files, names);
    }
}
