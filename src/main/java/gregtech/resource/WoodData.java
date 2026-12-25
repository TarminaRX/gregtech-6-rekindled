package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.block.tree.DeadWood;
import gregtech.config.WorldgenSettings;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import gregtech.registry.GTWoods.Planks;
import gregtech.worldgen.DeadLogsFeature;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;

/** Creates the drops, tags, recipes and generation of all wood that is not part of one of our trees. */
final class WoodData {
    /** Every kind of planks. Treated ones are not good enough for vanilla's recipes, but for ours. */
    static final ResourceLocation ANY_PLANKS = GregTech.id("planks/any_wood");
    /** All planks of ours that count as wood, for things that vanilla has in every kind of its own wood. */
    static final ResourceLocation PLANKS_WITHOUT_DOORS = GregTech.id("planks/without_doors");
    /** Dead logs are as good as beams. */
    static final ResourceLocation BEAMS = ResourceLocation.fromNamespaceAndPath("c", "beams");
    static final ResourceLocation GLUE = GregTech.id("glue");
    private static final String TREATED = "WoodTreated";

    private final Map<ResourceLocation, String> files;

    private WoodData(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    /** Has to run after the trees were added, which own some of the tags. */
    static void addTo(Map<ResourceLocation, String> files) {
        WoodData data = new WoodData(files);
        GTWoods.blocks().forEach(data::addBlock);
        GTWoods.allPlanks().forEach(data::addPlankTags);
        data.addBeamTags();
        data.addLogTags();
        data.addItemTag(ANY_PLANKS, "#" + ItemTags.PLANKS.location());
        data.addItemTag(GLUE, GTWoods.GLUE_BOTTLE.getId().toString());
        for (DeadWood wood : DeadWood.values()) data.addGeneration(wood);
        for (String ground : List.of("grass_block", "podzol", "dirt", "coarse_dirt", "farmland")) {
            data.addBlockTag(DeadLogsFeature.GROUND.location(), "minecraft:" + ground);
        }
        WoodCrafting.addOwnTo(files);
        WoodenMachineCrafting.addTo(files);
    }

    private void addBlock(DeferredBlock<?> block) {
        ResourceLocation id = block.getId();
        // Logs with bark all around drop ordinary ones.
        ResourceLocation drop = GregTech.id(id.getPath().replace("fireproof_bark_log/", "fireproof_log/"));
        GeneratedPack.addJson(files, id.withPrefix("loot_table/blocks/"), CasingData.dropsItself(drop));
        addBlockTag(BlockTags.MINEABLE_WITH_AXE.location(), id.toString());
    }

    private void addPlankTags(Planks planks) {
        String id = planks.planks().getId().toString();
        String material = planks.material();
        // Everything burning is in the tags of its tree already, and crates have theirs elsewhere.
        boolean isOfTree = !planks.isFireproof() && GTTrees.all().stream().anyMatch(tree -> tree.planks() == planks.planks());
        addItemTag(material.equals(TREATED) ? ANY_PLANKS : PLANKS_WITHOUT_DOORS, id);
        if (!material.equals(TREATED) && !isOfTree && !planks.isCrate()) addBoth(BlockTags.PLANKS.location(), id);
        if (!isOfTree) addBoth(BlockTags.WOODEN_SLABS.location(), planks.slab().getId().toString());

        boolean isPlate = material.equals(TREATED) || material.equals("Rainbowood") || planks.name().equals("wood") && !planks.isFireproof();
        if (isPlate) addItemTag(MaterialItemTags.tagOf(MaterialCatalog.get().form("plate"), material), id);
    }

    private void addBeamTags() {
        GTTrees.all().forEach(tree -> addBoth(BEAMS, tree.beam().getId().toString()));
        GTWoods.beams().forEach(beam -> addBoth(BEAMS, beam.block().getId().toString()));
        GTWoods.deadLogs().forEach(log -> addBoth(BEAMS, log.block().getId().toString()));
        GTWoods.fireproofTrees().forEach(tree -> addBoth(BEAMS, tree.beam().getId().toString()));
    }

    private void addLogTags() {
        GTWoods.fireproofTrees().forEach(tree -> List.of(tree.log(), tree.bark()).forEach(log -> {
            addBoth(BlockTags.LOGS.location(), log.getId().toString());
            addBoth(ResourceLocation.fromNamespaceAndPath("c", "logs/" + tree.type().name()), log.getId().toString());
        }));
    }

    private void addGeneration(DeadWood wood) {
        String original = "log." + (wood == DeadWood.DEAD ? "dry" : wood.getSerializedName());
        if (!WorldgenSettings.get().generates(original)) return;
        ResourceLocation feature = GregTech.id("dead_logs/" + wood.getSerializedName());
        ResourceLocation biomes = GregTech.id("has_dead_logs/" + wood.getSerializedName());
        JsonArray names = new JsonArray();
        wood.biomes().forEach(names::add);
        TagFiles.add(files, "tags/worldgen/biome/", biomes, names);
        GeneratedPack.addJson(files, feature.withPrefix("worldgen/configured_feature/"), TreeData.parse("""
                { "type": "%s", "config": { "wood": "%s", "biomes": "#%s", "rarity": %d } }"""
                .formatted(GTWoods.DEAD_LOGS_ON_SURFACE.getId(), wood.getSerializedName(), biomes, WorldgenSettings.get().rarity(original))));
        TreeData.addOncePerChunk(files, feature, biomes, "add_dead_logs_" + wood.getSerializedName());
    }

    private void addBoth(ResourceLocation tag, String id) {
        addBlockTag(tag, id);
        addItemTag(tag, id);
    }

    private void addBlockTag(ResourceLocation tag, String id) {
        TagFiles.add(files, "tags/block/", tag, listOf(id));
    }

    private void addItemTag(ResourceLocation tag, String id) {
        TagFiles.add(files, "tags/item/", tag, listOf(id));
    }

    private static JsonArray listOf(String id) {
        JsonArray list = new JsonArray();
        list.add(id);
        return list;
    }
}
