package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.block.building.BuildingKind;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTBuildingBlocks.Track;
import gregtech.registry.GTScaffolds;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Creates the drops and tags of made building blocks, scaffolds and ropes, and their recipes. */
final class BuildingData {
    private static final ResourceLocation MINED_WITH_WRENCH = GregTech.id("mineable/wrench");
    private static final ResourceLocation MINED_WITH_SCISSORS = GregTech.id("mineable/scissors");
    static final ResourceLocation ROPES = ResourceLocation.fromNamespaceAndPath("c", "ropes");
    /** A broken block of glass leaves as much as there was in it. */
    private static final int SCRAP_OF_GLASS = 80;

    private final Map<ResourceLocation, String> files;
    private final Map<ResourceLocation, JsonArray> blockTags = new HashMap<>();
    private final Map<ResourceLocation, JsonArray> itemTags = new HashMap<>();

    private BuildingData(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        BuildingData data = new BuildingData(files);
        data.addColored();
        data.addPlain(GTBuildingBlocks.OWNED_FOAM, BlockTags.MINEABLE_WITH_PICKAXE.location(), BuildingKind.FOAM.harvestLevel());
        data.addPath();
        for (Track track : GTBuildingBlocks.tracks()) data.addRail(track.block(), track.material().harvestLevel());
        data.addRail(GTBuildingBlocks.ROAD_STRIPE, 0);
        GTScaffolds.scaffolds().forEach(scaffold -> data.addPlain(scaffold, MINED_WITH_WRENCH, scaffold.get().definition().harvestLevel()));
        GTScaffolds.ropes().values().forEach(rope -> {
            data.addPlain(rope, MINED_WITH_SCISSORS, 0);
            data.tag(data.itemTags, ROPES, rope.getId());
        });
        data.blockTags.forEach((tag, ids) -> TagFiles.add(files, "tags/block/", tag, ids));
        data.itemTags.forEach((tag, ids) -> TagFiles.add(files, "tags/item/", tag, ids));
        BuildingCrafting.addTo(files);
    }

    private void addColored() {
        for (BuildingKind kind : BuildingKind.values()) {
            for (DyeColor color : DyeColor.values()) {
                for (DeferredBlock<?> block : List.of(GTBuildingBlocks.block(kind, color), GTBuildingBlocks.slab(kind, color))) {
                    ResourceLocation id = block.getId();
                    tag(blockTags, BlockTags.MINEABLE_WITH_PICKAXE.location(), id);
                    addLevel(id, kind.harvestLevel());
                    if (kind.isGlass()) {
                        tag(blockTags, BlockTags.IMPERMEABLE.location(), id);
                        addGlassDrop(id, block == GTBuildingBlocks.block(kind, color) ? SCRAP_OF_GLASS : SCRAP_OF_GLASS / 2);
                    } else if (kind != BuildingKind.FRESH_FOAM) {
                        addDrop(id, id);
                    }
                }
            }
        }
    }

    private void addPath() {
        ResourceLocation id = GTBuildingBlocks.PATH.getId();
        tag(blockTags, BlockTags.MINEABLE_WITH_SHOVEL.location(), id);
        addDrop(id, ResourceLocation.withDefaultNamespace("dirt"));
    }

    /** Vanilla's tag also makes the crowbar the right tool. */
    private void addRail(DeferredBlock<?> rail, int harvestLevel) {
        addPlain(rail, BlockTags.RAILS.location(), harvestLevel);
        tag(itemTags, BlockTags.RAILS.location(), rail.getId());
    }

    private void addPlain(DeferredBlock<?> block, ResourceLocation tool, int harvestLevel) {
        tag(blockTags, tool, block.getId());
        addLevel(block.getId(), harvestLevel);
        addDrop(block.getId(), block.getId());
    }

    private void addLevel(ResourceLocation id, int harvestLevel) {
        ToolLevels.tagOf(harvestLevel).ifPresent(level -> tag(blockTags, level.location(), id));
    }

    private void addDrop(ResourceLocation block, ResourceLocation item) {
        GeneratedPack.addJson(files, block.withPrefix("loot_table/blocks/"), CasingData.dropsItself(item));
    }

    private void addGlassDrop(ResourceLocation block, int count) {
        ResourceLocation scrap = BuiltInRegistries.ITEM.getKey(
                MaterialItemLookup.find(MaterialCatalog.get().form("scrapGt"), MaterialCatalog.get().material("Glass")).orElseThrow());
        GeneratedPack.addJson(files, block.withPrefix("loot_table/blocks/"), TreeData.parse("""
                {
                  "type": "minecraft:block",
                  "pools": [{
                    "rolls": 1,
                    "entries": [{
                      "type": "minecraft:alternatives",
                      "children": [
                        {
                          "type": "minecraft:item", "name": "%s",
                          "conditions": [{ "condition": "minecraft:match_tool", "predicate": { "predicates": {
                              "minecraft:enchantments": [{ "enchantments": "minecraft:silk_touch", "levels": { "min": 1 } }] } } }]
                        },
                        {
                          "type": "minecraft:item", "name": "%s",
                          "functions": [{ "function": "minecraft:set_count", "count": %d }, { "function": "minecraft:explosion_decay" }]
                        }
                      ]
                    }]
                  }]
                }""".formatted(block, scrap, count)));
    }

    private void tag(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, ResourceLocation id) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(id.toString());
    }
}
