package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.block.misc.BarsType;
import gregtech.block.misc.LaidKind;
import gregtech.block.misc.portal.PortalKind;
import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Creates the drops, tags and recipes of spikes, bars, small portals and the like. */
final class MiscData {
    private static final ResourceLocation PICKAXE = BlockTags.MINEABLE_WITH_PICKAXE.location();
    private static final ResourceLocation AXE = BlockTags.MINEABLE_WITH_AXE.location();
    private static final ResourceLocation FILE = GregTech.id("mineable/file");
    private static final Map<PortalKind, Integer> PORTAL_LEVELS = Map.of(PortalKind.NETHER, 3, PortalKind.END, 1);
    /** Each side of the bars took one item. */
    private static final String BARS_ON_A_SIDE = """
            {
              "rolls": 1,
              "entries": [{"type": "minecraft:item", "name": "%1$s"}],
              "conditions": [
                {"condition": "minecraft:block_state_property", "block": "%1$s", "properties": {"%2$s": "true"}},
                {"condition": "minecraft:survives_explosion"}
              ]
            }""";
    private static final String KEEPS_NAME = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%s",
                  "functions": [{"function": "minecraft:copy_components", "source": "block_entity", "include": ["minecraft:custom_name"]}]
                }]
              }]
            }""";

    private final Map<ResourceLocation, String> files;
    private final Map<ResourceLocation, JsonArray> tags = new HashMap<>();

    private MiscData(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    /** Has to run after the other tags were created, because it adds to them. */
    static void addTo(Map<ResourceLocation, String> files) {
        MiscData data = new MiscData(files);
        GTMiscBlocks.spikes().forEach((type, spikes) -> spikes.all().forEach(block -> data.addPlain(block, PICKAXE, type.material().toolQuality())));
        GTMiscBlocks.bars().forEach((type, bars) -> data.addBars(bars, type == BarsType.WOOD ? AXE : PICKAXE, type.material().toolQuality()));
        GTMiscBlocks.miniPortals().forEach((kind, portal) -> data.addPlain(portal, PICKAXE, PORTAL_LEVELS.get(kind)));
        data.addPlain(GTMiscBlocks.GREG_O_LANTERN, AXE, 0);
        data.mine(GTMiscBlocks.CERTIFICATE, PICKAXE, 0);
        data.addDrops(GTMiscBlocks.CERTIFICATE, JsonParser.parseString(KEEPS_NAME.formatted(GTMiscBlocks.CERTIFICATE.getId())).getAsJsonObject());
        data.mine(GTMiscBlocks.COIN, BlockTags.MINEABLE_WITH_SHOVEL.location(), 0);
        for (LaidKind kind : LaidKind.values()) data.mine(GTMiscBlocks.laidItems(kind), PICKAXE, 0);
        ElectricData.addWrenchTags(data.tags, GTMiscBlocks.MAGIC_FIELD_ABSORBER);
        data.addDrops(GTMiscBlocks.MAGIC_FIELD_ABSORBER, CasingData.dropsItself(GTMiscBlocks.MAGIC_FIELD_ABSORBER.getId()));
        data.tags.forEach((tag, blocks) -> TagFiles.add(files, "tags/block/", tag, blocks));
        MiscCrafting.addTo(files);
    }

    private void addPlain(DeferredBlock<?> block, ResourceLocation tool, int level) {
        mine(block, tool, level);
        addDrops(block, CasingData.dropsItself(block.getId()));
    }

    private void addBars(DeferredBlock<?> bars, ResourceLocation tool, int level) {
        mine(bars, tool, level);
        tag(FILE, bars);
        JsonArray pools = new JsonArray();
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST)) {
            pools.add(JsonParser.parseString(BARS_ON_A_SIDE.formatted(bars.getId(), side.getName())));
        }
        JsonObject table = new JsonObject();
        table.addProperty("type", "minecraft:block");
        table.add("pools", pools);
        addDrops(bars, table);
    }

    private void addDrops(DeferredBlock<?> block, JsonObject table) {
        GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"), table);
    }

    private void mine(DeferredBlock<?> block, ResourceLocation tool, int level) {
        tag(tool, block);
        ToolLevels.tagOf(level).ifPresent(needed -> tag(needed.location(), block));
    }

    private void tag(ResourceLocation tag, DeferredBlock<?> block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.getId().toString());
    }
}
