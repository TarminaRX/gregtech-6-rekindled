package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.block.OreBlockType;
import gregtech.block.OreKind;
import gregtech.block.ToolLevels;
import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTOreBlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Creates the tags of all ore blocks: what is in them, which tool mines them, and which monsters cannot break them. */
final class OreBlockTags {
    private static final ResourceLocation ORES = ResourceLocation.fromNamespaceAndPath("c", "ores");

    /** Small ores contain less, so recipes for ores must not accept them. The original keeps them apart as well. */
    private static final ResourceLocation SMALL_ORES = ResourceLocation.fromNamespaceAndPath("c", "small_ores");

    private final Map<ResourceLocation, Set<String>> oreTags = new LinkedHashMap<>();
    private final Map<ResourceLocation, Set<String>> behaviorTags = new LinkedHashMap<>();

    private OreBlockTags() {}

    static void addTo(Map<ResourceLocation, String> files) {
        OreBlockTags tags = new OreBlockTags();
        GTOreBlocks.all().forEach((type, blocks) -> blocks.forEach((material, block) ->
                tags.addBlock(type, material, block.getId().toString())));
        // Other mods look for ores among both blocks and items.
        write(files, "tags/block/", tags.oreTags);
        write(files, "tags/item/", tags.oreTags);
        write(files, "tags/block/", tags.behaviorTags);
    }

    private void addBlock(OreBlockType type, Material material, String block) {
        if (type.isUnbreakable()) {
            // Not an ore for recipes and for tools that look for ores, because nobody can mine it.
            add(behaviorTags, BlockTags.DRAGON_IMMUNE.location(), block);
            add(behaviorTags, BlockTags.WITHER_IMMUNE.location(), block);
            return;
        }
        ResourceLocation ores = type.kind() == OreKind.SMALL ? SMALL_ORES : ORES;
        ResourceLocation oresOfMaterial = ores.withSuffix("/" + ResourceNames.toSnakeCase(material.name()));
        add(oreTags, oresOfMaterial, block);
        add(oreTags, ores, "#" + oresOfMaterial);

        add(behaviorTags, type.ground().mineableTag().location(), block);
        addToolLevel(type.toolLevel(material), block);
        if (type.dragonProof() || material.hasTag(MaterialTags.DRAGON_PROOF)) {
            add(behaviorTags, BlockTags.DRAGON_IMMUNE.location(), block);
        }
        if (material.hasTag(MaterialTags.WITHER_PROOF)) {
            add(behaviorTags, BlockTags.WITHER_IMMUNE.location(), block);
        }
    }

    private void addToolLevel(int level, String block) {
        ToolLevels.tagOf(level).ifPresent(tag -> {
            add(behaviorTags, tag.location(), block);
            if (level <= ToolLevels.NETHERITE) return;
            ToolLevels.INCORRECT_FOR_VANILLA_TOOLS.forEach(incorrect ->
                    add(behaviorTags, incorrect.location(), "#" + tag.location()));
        });
    }

    private static void add(Map<ResourceLocation, Set<String>> tags, ResourceLocation tag, String entry) {
        tags.computeIfAbsent(tag, name -> new LinkedHashSet<>()).add(entry);
    }

    private static void write(
            Map<ResourceLocation, String> files, String folder, Map<ResourceLocation, Set<String>> tags) {
        tags.forEach((tag, entries) -> GeneratedPack.addJson(files, tag.withPrefix(folder), tagFile(entries)));
    }

    private static JsonObject tagFile(Collection<String> entries) {
        JsonArray values = new JsonArray();
        entries.forEach(values::add);
        JsonObject content = new JsonObject();
        content.add("values", values);
        return content;
    }
}
