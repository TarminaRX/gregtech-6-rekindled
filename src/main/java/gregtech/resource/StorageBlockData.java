package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.block.StorageBlock;
import gregtech.block.ToolLevels;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCasings;
import gregtech.registry.GTStorageBlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Creates the tags of storage blocks and crates: what mines them, what cannot destroy them, and how other mods call them.
 *
 * <p>They need no loot tables, because {@link StorageBlock} drops itself. The tags by form and material are in
 * {@link MaterialItemTags}.
 */
final class StorageBlockData {
    private static final ResourceLocation STORAGE_BLOCKS = ResourceLocation.fromNamespaceAndPath("c", "storage_blocks");

    private static final String COAL = "PROPERTIES.COAL";

    private final Map<ResourceLocation, Set<String>> blockTags = new LinkedHashMap<>();
    private final Map<ResourceLocation, Set<String>> commonTags = new LinkedHashMap<>();

    private StorageBlockData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        StorageBlockData data = new StorageBlockData();
        GTStorageBlocks.stream().forEach(holder -> data.addBlock(holder.get(), holder.getId().toString()));
        // How to mine cast blocks is in CasingData.
        GTCasings.all().forEach((form, blocks) -> blocks.values().stream().filter(holder -> holder.get() instanceof StorageBlock).forEach(holder -> {
            data.addProtection(((StorageBlock) holder.get()).material(), holder.getId().toString());
            data.commonTags.computeIfAbsent(STORAGE_BLOCKS, name -> new LinkedHashSet<>()).add(holder.getId().toString());
        }));
        data.blockTags.forEach((tag, blocks) -> write(files, tag.withPrefix("tags/block/"), blocks));
        data.commonTags.forEach((tag, blocks) -> {
            write(files, tag.withPrefix("tags/block/"), blocks);
            write(files, tag.withPrefix("tags/item/"), blocks);
        });
    }

    private void addBlock(StorageBlock block, String id) {
        add(blockTags, switch (block.type().body()) {
            case ROCK, METAL -> BlockTags.MINEABLE_WITH_PICKAXE.location();
            case SAND -> BlockTags.MINEABLE_WITH_SHOVEL.location();
            case CRATE -> BlockTags.MINEABLE_WITH_AXE.location();
        }, id);
        if (!block.type().body().needsNoTool()) {
            int level = block.type().toolLevel(block.material());
            ToolLevels.tagOf(level).ifPresent(tag -> {
                add(blockTags, tag.location(), id);
                if (level > ToolLevels.NETHERITE) ToolLevels.INCORRECT_FOR_VANILLA_TOOLS.forEach(incorrect -> add(blockTags, incorrect.location(), "#" + tag.location()));
            });
        }
        if (block.type().isCrate()) return;
        if (block.type().isBeaconBase()) add(blockTags, BlockTags.BEACON_BASE_BLOCKS.location(), id);
        addProtection(block.material(), id);
        add(commonTags, STORAGE_BLOCKS, id);
        commonName(block.type().form(), block.material()).ifPresent(name -> add(commonTags, STORAGE_BLOCKS.withSuffix("/" + name), id));
    }

    private void addProtection(Material material, String id) {
        if (material.hasTag(MaterialTags.DRAGON_PROOF)) add(blockTags, BlockTags.DRAGON_IMMUNE.location(), id);
        if (material.hasTag(MaterialTags.WITHER_PROOF)) add(blockTags, BlockTags.WITHER_IMMUNE.location(), id);
    }

    /** Other mods expect nine ingots under the name of a material, or nine gems of coal and of what has no ingots. */
    private static Optional<String> commonName(MaterialForm form, Material material) {
        String name = ResourceNames.toSnakeCase(material.name());
        return switch (form.name()) {
            case "blockRaw" -> Optional.of("raw_" + name);
            case "blockIngot" -> material.hasTag(COAL) ? Optional.empty() : Optional.of(name);
            case "blockGem" -> material.hasTag(COAL) || !hasIngots(material) ? Optional.of(name) : Optional.empty();
            default -> Optional.empty();
        };
    }

    private static boolean hasIngots(Material material) {
        return GTStorageBlocks.find(MaterialCatalog.get().form("blockIngot"), material).isPresent();
    }

    private static void write(Map<ResourceLocation, String> files, ResourceLocation file, Set<String> entries) {
        JsonArray values = new JsonArray();
        entries.forEach(values::add);
        GeneratedPack.addToTag(files, file, values);
    }

    private static void add(Map<ResourceLocation, Set<String>> tags, ResourceLocation tag, String id) {
        tags.computeIfAbsent(tag, name -> new LinkedHashSet<>()).add(id);
    }
}
