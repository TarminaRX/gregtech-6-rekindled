package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the items of the port that stand for an item in the exported recipes. */
final class OriginalItems {
    /** That of canned food. Other names only explain fake recipes to NEI. */
    private static final Pattern CUSTOM_NAME = Pattern.compile("\\{display:\\{Name:\"([^\"]+)\"}}");
    /** Where items of 1.7.10 went, for all that have a new name or were split up. Double slabs lost their item. */
    private static final Map<String, List<String>> NEW_NAMES = Map.ofEntries(
            Map.entry("coal:1", List.of("charcoal")),
            Map.entry("dye:3", List.of("cocoa_beans")),
            Map.entry("dye:15", List.of("bone_meal")),
            Map.entry("fish:0", List.of("cod")),
            Map.entry("fish:1", List.of("salmon")),
            Map.entry("fish:2", List.of("tropical_fish")),
            Map.entry("fish:3", List.of("pufferfish")),
            Map.entry("leaves:32767", List.of("oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves")),
            Map.entry("leaves2:32767", List.of("acacia_leaves", "dark_oak_leaves")),
            Map.entry("melon:0", List.of("melon_slice")),
            Map.entry("sapling:32767", List.of("oak_sapling", "spruce_sapling", "birch_sapling", "jungle_sapling",
                    "acacia_sapling", "dark_oak_sapling")),
            Map.entry("skull:0", List.of("skeleton_skull")),
            Map.entry("skull:1", List.of("wither_skeleton_skull")),
            Map.entry("brick_block:32767", List.of("bricks")),
            Map.entry("double_stone_slab:4", List.of("bricks")),
            Map.entry("double_stone_slab:6", List.of("nether_bricks")),
            Map.entry("double_stone_slab:8", List.of("smooth_stone")),
            Map.entry("double_stone_slab:7", List.of("quartz_block")),
            Map.entry("hardened_clay:32767", List.of("terracotta")),
            Map.entry("nether_brick:32767", List.of("nether_bricks")),
            Map.entry("netherbrick:0", List.of("nether_brick")),
            Map.entry("quartz_block:32767", List.of("quartz_block", "chiseled_quartz_block", "quartz_pillar")),
            Map.entry("sandstone:32767", List.of("sandstone", "chiseled_sandstone", "cut_sandstone")),
            Map.entry("stained_glass:32767", dyed("stained_glass")),
            Map.entry("stained_glass_pane:32767", dyed("stained_glass_pane")),
            Map.entry("stained_hardened_clay:32767", dyed("terracotta")),
            Map.entry("stone_slab:4", List.of("brick_slab")),
            Map.entry("stone_slab:6", List.of("nether_brick_slab")),
            Map.entry("stone_slab:7", List.of("quartz_slab")),
            Map.entry("stonebrick:0", List.of("stone_bricks")),
            Map.entry("stonebrick:1", List.of("mossy_stone_bricks")),
            Map.entry("stonebrick:2", List.of("cracked_stone_bricks")),
            Map.entry("stonebrick:3", List.of("chiseled_stone_bricks")));

    private OriginalItems() {}

    /** All items that an old one became, or none if the port does not have it yet. */
    static List<Item> itemsFor(JsonObject old) {
        String id = old.get("item").getAsString();
        if (id.startsWith("minecraft:")) {
            String name = id.substring("minecraft:".length());
            List<String> newNames = NEW_NAMES.get(name + ":" + old.get("meta").getAsInt());
            // What is not in the list above has either kept its name or is in the conversion table of vanilla.
            if (newNames == null) return List.copyOf(OldItems.find(id, old.get("meta").getAsInt()));
            return newNames.stream()
                    .map(ResourceLocation::withDefaultNamespace)
                    .map(location -> BuiltInRegistries.ITEM.getOptional(location).orElseThrow())
                    .toList();
        }
        Set<Item> own = OldItems.find(id, old.get("meta").getAsInt());
        if (!own.isEmpty()) return List.copyOf(own);
        if (!old.has("prefix")) return List.of();
        MaterialCatalog catalog = MaterialCatalog.get();
        return MaterialItemLookup.find(
                catalog.form(old.get("prefix").getAsString()), catalog.material(old.get("material").getAsString())).stream().toList();
    }

    static Optional<ItemStack> stackFor(JsonObject old) {
        return itemsFor(old).stream().findFirst().map(item -> {
            ItemStack stack = new ItemStack(item, old.get("count").getAsInt());
            boolean can = old.get("item").getAsString().equals("gregtech:gt.multiitem.cans");
            Matcher name = CUSTOM_NAME.matcher(can && old.has("nbt") ? old.get("nbt").getAsString() : "");
            if (name.matches()) stack.set(DataComponents.CUSTOM_NAME, Component.literal(name.group(1)));
            return stack;
        });
    }

    private static List<String> dyed(String name) {
        return Arrays.stream(DyeColor.values()).map(color -> color.getName() + "_" + name).toList();
    }
}
