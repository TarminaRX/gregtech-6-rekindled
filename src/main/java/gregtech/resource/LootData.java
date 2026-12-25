package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import gregtech.GregTech;
import gregtech.loot.LootRegistration;
import gregtech.loot.OldChests;
import gregtech.loot.OldStacks;
import gregtech.machine.storage.DungeonLoot;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Optional;

/**
 * Creates the loot tables of every kind of chest of the original from {@code reference/loot.json}: its own, such as
 * {@code gregtech:chests/gems}, and vanilla's ten as they were after the original had added to them. Vanilla's own files
 * lie above this pack, so {@link gregtech.loot.VanillaChests} puts those in their place. Items that do not exist yet are
 * left out and appear when they do.
 */
public final class LootData {
    private LootData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        int[] missing = {0};
        DungeonLoot.OWN.forEach(kind -> OldChests.named(kind.oldName()).ifPresent(old ->
                GeneratedPack.addJson(files, kind.table().location().withPrefix("loot_table/"), table(old, missing))));
        if (missing[0] > 0) GregTech.LOGGER.info("Loot: {} entries of the original's own chests wait for their items", missing[0]);
        addModifier(files);
    }

    /** One pool that rolls as often as the original, from entries with its weights. */
    public static JsonObject table(OldChests.Kind kind, int[] missing) {
        JsonArray entries = new JsonArray();
        for (OldChests.Entry entry : kind.entries()) {
            Optional<OldStacks.Found> found = OldStacks.find(entry);
            if (found.isEmpty()) missing[0]++;
            found.ifPresent(item -> entries.add(entry(entry, item)));
        }
        JsonObject pool = new JsonObject();
        pool.add("rolls", uniform(kind.fewestRolls(), kind.mostRolls()));
        pool.add("entries", entries);
        JsonArray pools = new JsonArray();
        pools.add(pool);
        JsonObject table = new JsonObject();
        table.addProperty("type", "minecraft:chest");
        table.add("pools", pools);
        return table;
    }

    private static JsonObject entry(OldChests.Entry entry, OldStacks.Found found) {
        JsonArray functions = new JsonArray();
        if (!found.components().isEmpty()) {
            JsonObject components = new JsonObject();
            components.addProperty("function", "minecraft:set_components");
            components.add("components", DataComponentPatch.CODEC.encodeStart(JsonOps.INSTANCE, found.components()).getOrThrow());
            functions.add(components);
        }
        if (!found.enchantments().isEmpty()) {
            JsonObject levels = new JsonObject();
            found.enchantments().forEach((enchantment, level) -> levels.addProperty(enchantment.location().toString(), level));
            JsonObject enchant = new JsonObject();
            enchant.addProperty("function", "minecraft:set_enchantments");
            enchant.add("enchantments", levels);
            functions.add(enchant);
        }
        if (found.randomEnchantment()) {
            // Any enchantment at any of its levels, as 1.7.10 picked them for books.
            JsonObject enchant = new JsonObject();
            enchant.addProperty("function", "minecraft:enchant_randomly");
            functions.add(enchant);
        }
        // Last, because enchanting a book makes a new one.
        if (entry.min() != 1 || entry.max() != 1) {
            JsonObject count = new JsonObject();
            count.addProperty("function", "minecraft:set_count");
            count.add("count", uniform(entry.min(), entry.max()));
            functions.add(count);
        }
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:item");
        json.addProperty("name", BuiltInRegistries.ITEM.getKey(found.item()).toString());
        json.addProperty("weight", entry.weight());
        if (!functions.isEmpty()) json.add("functions", functions);
        return json;
    }

    private static JsonElement uniform(int min, int max) {
        if (min == max) return new com.google.gson.JsonPrimitive(min);
        JsonObject range = new JsonObject();
        range.addProperty("type", "minecraft:uniform");
        range.addProperty("min", min);
        range.addProperty("max", max);
        return range;
    }

    private static void addModifier(Map<ResourceLocation, String> files) {
        JsonObject modifier = new JsonObject();
        modifier.addProperty("type", LootRegistration.OLD_CHEST_SLOTS.toString());
        modifier.add("conditions", new JsonArray());
        GeneratedPack.addJson(files, LootRegistration.OLD_CHEST_SLOTS.withPrefix("loot_modifiers/"), modifier);
        JsonArray entries = new JsonArray();
        entries.add(LootRegistration.OLD_CHEST_SLOTS.toString());
        JsonObject list = new JsonObject();
        list.addProperty("replace", false);
        list.add("entries", entries);
        GeneratedPack.addJson(files, ResourceLocation.fromNamespaceAndPath("neoforge", "loot_modifiers/global_loot_modifiers"), list);
    }
}
