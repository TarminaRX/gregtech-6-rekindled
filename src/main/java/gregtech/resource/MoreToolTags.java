package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTGround;
import gregtech.registry.GTRocks;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Creates the block tags of spades and construction pickaxes, which contain blocks of our own. Those of all other tools are files. */
final class MoreToolTags {
    /** Shovels take more than that, but sand slips off a spade. */
    private static final List<String> GROUND = List.of("#minecraft:dirt", "minecraft:clay", "minecraft:gravel", "minecraft:snow_block");
    private static final List<String> ONLY_MINED = List.of("minecraft:farmland", "minecraft:dirt_path", "minecraft:soul_soil",
            "minecraft:muddy_mangrove_roots", "#minecraft:fire");
    /** What the world consists of, as opposed to what people build of it. */
    private static final List<String> NATURAL_ROCK = List.of("#c:ores", "#c:obsidians", "#c:cobblestones", "minecraft:stone", "minecraft:granite",
            "minecraft:diorite", "minecraft:andesite", "minecraft:deepslate", "minecraft:tuff", "minecraft:calcite", "minecraft:dripstone_block",
            "minecraft:basalt", "minecraft:blackstone", "minecraft:netherrack", "minecraft:end_stone", "minecraft:sandstone", "minecraft:red_sandstone");

    private static final Set<GTGround.Kind> DUG = Set.of(GTGround.Kind.SOFT, GTGround.Kind.CLAY, GTGround.Kind.GRASS);

    private MoreToolTags() {}

    static void addTo(Map<ResourceLocation, String> files) {
        List<String> ownGround = GTGround.all().stream().filter(ground -> DUG.contains(ground.kind())).map(ground -> ground.block().getId().toString()).toList();
        add(files, "dug_whole_with_spade", Stream.concat(GROUND.stream(), ownGround.stream()));
        add(files, "mineable/spade", Stream.concat(Stream.of("#gregtech:dug_whole_with_spade", GTBuildingBlocks.PATH.getId().toString()), ONLY_MINED.stream()));
        Stream<String> ownRock = GTRocks.rocks().values().stream().flatMap(shapes -> shapes.entrySet().stream())
                .filter(entry -> entry.getKey().isNatural()).map(entry -> entry.getValue().getId().toString());
        add(files, "slow_with_construction_pickaxe", Stream.concat(NATURAL_ROCK.stream(), ownRock));
    }

    private static void add(Map<ResourceLocation, String> files, String tag, Stream<String> blocks) {
        JsonArray values = new JsonArray();
        blocks.forEach(values::add);
        JsonObject content = new JsonObject();
        content.add("values", values);
        GeneratedPack.addJson(files, GregTech.id("tags/block/" + tag), content);
    }
}
