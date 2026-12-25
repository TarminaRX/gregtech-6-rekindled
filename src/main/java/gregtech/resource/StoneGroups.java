package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.block.RockBlock;
import gregtech.block.RockShape;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTRocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The groups of stone that recipes accept, as tags of items. The original calls them "stoneCobble", "stoneBasalt" and so on.
 *
 * <p>Most of the ground is not vanilla stone any more, so recipes of vanilla have to accept these as well. Those that name
 * a single block are replaced in {@code data/minecraft/recipe}.
 */
enum StoneGroups {
    SMOOTH("stoneSmooth", EnumSet.of(RockShape.STONE), Items.STONE),
    COBBLE("stoneCobble", EnumSet.of(RockShape.COBBLESTONE, RockShape.MOSSY_COBBLESTONE), Items.COBBLESTONE, Items.MOSSY_COBBLESTONE),
    MOSSY("stoneMossy", EnumSet.of(RockShape.MOSSY_COBBLESTONE, RockShape.MOSSY_BRICKS), Items.MOSSY_COBBLESTONE, Items.MOSSY_STONE_BRICKS),
    BRICKS("stoneBricks", EnumSet.of(RockShape.BRICKS, RockShape.CRACKED_BRICKS, RockShape.MOSSY_BRICKS, RockShape.CHISELED, RockShape.TILES,
            RockShape.SMALL_TILES, RockShape.SMALL_BRICKS, RockShape.WINDMILL_TILES_A, RockShape.WINDMILL_TILES_B, RockShape.SQUARE_BRICKS),
            Items.STONE_BRICKS, Items.MOSSY_STONE_BRICKS, Items.CRACKED_STONE_BRICKS, Items.CHISELED_STONE_BRICKS),
    MOSSY_BRICKS("stoneMossyBricks", EnumSet.of(RockShape.MOSSY_BRICKS), Items.MOSSY_STONE_BRICKS),
    CRACKED("stoneCracked", EnumSet.of(RockShape.CRACKED_BRICKS), Items.CRACKED_STONE_BRICKS),
    CHISELED("stoneChiseled", EnumSet.of(RockShape.CHISELED), Items.CHISELED_STONE_BRICKS),
    POLISHED("stonePolished", EnumSet.of(RockShape.SMOOTH));

    /** Cobblestone of our own rocks, for recipes of vanilla that have another one for mossy cobblestone. */
    private static final ResourceLocation COBBLE_OF_ROCKS = GregTech.id("stone_cobble/rocks");

    private final String originalName;
    private final Set<RockShape> shapes;
    private final List<Item> vanilla;

    StoneGroups(String originalName, Set<RockShape> shapes, Item... vanilla) {
        this.originalName = originalName;
        this.shapes = shapes;
        this.vanilla = List.of(vanilla);
    }

    String originalName() {
        return originalName;
    }

    ResourceLocation tag() {
        return MaterialItemTags.tagOf(MaterialCatalog.get().form(originalName));
    }

    /** Every shape of one rock that has nothing else in it. */
    static ResourceLocation ofRock(String material) {
        return MaterialItemTags.tagOf(MaterialCatalog.get().form("stone"), material);
    }

    static void addTo(Map<ResourceLocation, JsonArray> tags) {
        for (StoneGroups group : values()) group.vanilla.forEach(item -> RockData.add(tags, group.tag(), id(item)));
        GTRocks.rocks().forEach((rock, shapes) -> shapes.forEach((shape, block) -> {
            String id = block.getId().toString();
            for (StoneGroups group : values()) if (group.shapes.contains(shape)) RockData.add(tags, group.tag(), id);
            if (shape.isPure()) RockData.add(tags, ofRock(rock.material()), id);
            if (COBBLE.shapes.contains(shape)) RockData.add(tags, COBBLE_OF_ROCKS, id);
        }));
        // Furnaces and tools.
        for (ResourceLocation tag : List.of(ItemTags.STONE_CRAFTING_MATERIALS.location(), ItemTags.STONE_TOOL_MATERIALS.location())) {
            RockData.add(tags, tag, "#" + COBBLE.tag());
        }
        // The original has no moss of its own, but takes that of other mods.
        for (Item moss : List.of(Items.MOSS_BLOCK, Items.MOSS_CARPET)) RockData.add(tags, RockBlock.MOSS.location(), id(moss));
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
