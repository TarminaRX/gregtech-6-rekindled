package gregtech.recipe.exported;

import gregtech.material.MaterialCatalog;
import gregtech.recipe.exported.OldRecipe.OldStack;
import gregtech.registry.GTClayware;
import gregtech.registry.GTRocks;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Finds the items of today that stand for an item of the original. New kinds of items need a line in {@link #ownItem}. */
public final class OldItems {
    private static final String VANILLA = "minecraft:";

    /** Where items of 1.7.10 went, for all that have a new name or were split up. Double slabs lost their item. */
    private static final Map<String, List<String>> NEW_NAMES = Map.ofEntries(
            Map.entry("coal:1", List.of("charcoal")),
            Map.entry("dirt:1", List.of("coarse_dirt")),
            Map.entry("dirt:2", List.of("podzol")),
            Map.entry("dye:0", List.of("ink_sac")),
            Map.entry("dye:2", List.of("green_dye")),
            Map.entry("dye:3", List.of("cocoa_beans")),
            Map.entry("dye:4", List.of("lapis_lazuli")),
            Map.entry("dye:11", List.of("yellow_dye")),
            Map.entry("dye:15", List.of("bone_meal")),
            Map.entry("double_plant:0", List.of("sunflower")),
            Map.entry("double_plant:1", List.of("lilac")),
            Map.entry("double_plant:4", List.of("rose_bush")),
            Map.entry("double_plant:5", List.of("peony")),
            Map.entry("fish:0", List.of("cod")),
            Map.entry("fish:1", List.of("salmon")),
            Map.entry("fish:2", List.of("tropical_fish")),
            Map.entry("fish:3", List.of("pufferfish")),
            Map.entry("golden_apple:1", List.of("enchanted_golden_apple")),
            Map.entry("grass:32767", List.of("grass_block")),
            Map.entry("leaves:32767", List.of("oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves")),
            Map.entry("leaves2:32767", List.of("acacia_leaves", "dark_oak_leaves")),
            Map.entry("melon:0", List.of("melon_slice")),
            Map.entry("melon_block:32767", List.of("melon")),
            Map.entry("quartz_ore:0", List.of("nether_quartz_ore")),
            Map.entry("red_flower:0", List.of("poppy")),
            Map.entry("red_flower:1", List.of("blue_orchid")),
            Map.entry("red_flower:2", List.of("allium")),
            Map.entry("red_flower:3", List.of("azure_bluet")),
            Map.entry("red_flower:4", List.of("red_tulip")),
            Map.entry("red_flower:5", List.of("orange_tulip")),
            Map.entry("red_flower:6", List.of("white_tulip")),
            Map.entry("red_flower:7", List.of("pink_tulip")),
            Map.entry("red_flower:8", List.of("oxeye_daisy")),
            Map.entry("reeds:32767", List.of("sugar_cane")),
            Map.entry("sapling:32767", List.of("oak_sapling", "spruce_sapling", "birch_sapling", "jungle_sapling",
                    "acacia_sapling", "dark_oak_sapling")),
            Map.entry("skull:0", List.of("skeleton_skull")),
            Map.entry("skull:1", List.of("wither_skeleton_skull")),
            Map.entry("snow:32767", List.of("snow_block")),
            Map.entry("snow:0", List.of("snow_block")),
            Map.entry("tallgrass:1", List.of("short_grass")),
            Map.entry("tallgrass:2", List.of("fern")),
            Map.entry("yellow_flower:0", List.of("dandelion")),
            Map.entry("brick_block:32767", List.of("bricks")),
            Map.entry("double_stone_slab:4", List.of("bricks")),
            Map.entry("double_stone_slab:6", List.of("nether_bricks")),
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

    private OldItems() {}

    /**
     * All items that an old one became, or none if the port does not have it yet.
     *
     * @throws IllegalArgumentException if a vanilla item has no new name here
     */
    public static List<Item> find(OldStack old) {
        if (old.item().startsWith(VANILLA)) return vanilla(old.item().substring(VANILLA.length()), old.meta());
        if (old.prefix() == null || old.material() == null) return ownItem(old.item(), old.meta()).stream().toList();
        MaterialCatalog catalog = MaterialCatalog.get();
        return MaterialItemLookup.find(catalog.form(old.prefix()), catalog.material(old.material())).stream().toList();
    }

    private static List<Item> vanilla(String name, int meta) {
        return NEW_NAMES.getOrDefault(name + ":" + meta, List.of(name)).stream()
                .map(ResourceLocation::withDefaultNamespace)
                .map(id -> BuiltInRegistries.ITEM.getOptional(id)
                        .orElseThrow(() -> new IllegalArgumentException("What became of " + name + ":" + meta + "?")))
                .toList();
    }

    /** Items of this mod that are not a form of a material. */
    private static Optional<Item> ownItem(String id, int meta) {
        return Stream.of(
                        GTTechnology.findOriginal(id, meta),
                        GTSelectorTags.findOriginal(id, meta),
                        GTClayware.findOriginal(id, meta),
                        isRock(id) ? GTRocks.findOriginal(id, meta).<Item>map(block -> block.get().asItem()) : Optional.<Item>empty())
                .flatMap(Optional::stream).findFirst();
    }

    private static boolean isRock(String id) {
        return id.startsWith("gregtech:gt.stone.");
    }

    private static List<String> dyed(String name) {
        return Arrays.stream(DyeColor.values()).map(color -> color.getName() + "_" + name).toList();
    }
}
