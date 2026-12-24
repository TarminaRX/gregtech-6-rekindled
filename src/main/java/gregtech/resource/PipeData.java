package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.pipe.FluidPipeType;
import gregtech.pipe.PipeSize;
import gregtech.registry.GTPipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Creates the drops, tags and recipes of pipes. */
final class PipeData {
    private static final ResourceLocation MINED_WITH_WRENCH = GregTech.id("mineable/wrench");
    /** They exist, but the original leaves it to machines to make single pipes of them. Wood is worked on differently. */
    private static final Set<String> NOT_BENT_BY_HAND = Set.of("Wood", "WoodTreated", "Plastic", "Rubber", "Carbon");

    /** @param part what the letter P stands for */
    private record Bending(PipeSize size, String part, List<String> pattern) {}

    private static final List<Bending> BENDING = List.of(
            new Bending(PipeSize.TINY, "plateCurved", List.of("sP ", "wzh")),
            new Bending(PipeSize.SMALL, "plateCurved", List.of(" P ", "wzh")),
            new Bending(PipeSize.MEDIUM, "plateCurved", List.of("PPP", "wzh")),
            new Bending(PipeSize.LARGE, "plateCurved", List.of("PPP", "wzh", "PPP")),
            new Bending(PipeSize.HUGE, "plateDouble", List.of("PPP", "wzh", "PPP")));

    private PipeData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        GTPipes.fluidPipesByForm().forEach((form, pipes) -> MaterialItemTags.addForm(files, form, pipes));
        Map<ResourceLocation, JsonArray> blockTags = new HashMap<>();
        GTPipes.fluidPipes().forEach(pipe -> {
            FluidPipeType type = pipe.get().type();
            GeneratedPack.addJson(files, pipe.getId().withPrefix("loot_table/blocks/"), CasingData.dropsItself(pipe.getId()));
            switch (type.definition().harvestTool()) {
                case "wrench" -> addToTag(blockTags, MINED_WITH_WRENCH, pipe.getId());
                case "axe" -> addToTag(blockTags, BlockTags.MINEABLE_WITH_AXE.location(), pipe.getId());
                default -> {} // Rubber comes off with anything.
            }
            ToolLevels.tagOf(type.definition().harvestLevel()).ifPresent(level -> addToTag(blockTags, level.location(), pipe.getId()));
        });
        blockTags.forEach((tag, blocks) -> TagFiles.add(files, "tags/block/", tag, blocks));
        GTPipes.fluidPipesByForm().get(form(PipeSize.MEDIUM)).keySet().forEach(material -> addRecipes(files, material));
    }

    private static void addRecipes(Map<ResourceLocation, String> files, Material material) {
        if (!NOT_BENT_BY_HAND.contains(material.name())) {
            for (Bending bending : BENDING) {
                ResourceLocation pipe = pipe(bending.size, material);
                MaterialForm part = MaterialCatalog.get().form(bending.part);
                ShapedRecipe.add(files, pipe, new ShapedRecipe(bending.pattern)
                        .with('P', ShapedRecipe.materialItem(part, material).orElseThrow()).makes(pipe, 1));
            }
        }
        addBundle(files, PipeSize.QUADRUPLE, PipeSize.MEDIUM, material, "PP", "PP");
        addBundle(files, PipeSize.NONUPLE, PipeSize.SMALL, material, "PPP", "PPP", "PPP");
    }

    /** Bundles come apart again without any tools. */
    private static void addBundle(Map<ResourceLocation, String> files, PipeSize bundle, PipeSize single, Material material, String... pattern) {
        ResourceLocation bundleId = pipe(bundle, material);
        ResourceLocation singleId = pipe(single, material);
        ShapedRecipe.add(files, bundleId, new ShapedRecipe(pattern)
                .with('P', ShapedRecipe.tag(MaterialItemTags.tagOf(form(single), material.name()))).makes(bundleId, 1));
        ShapedRecipe.add(files, singleId.withSuffix("_from_" + ResourceNames.toSnakeCase(bundle.name())),
                ShapedRecipe.shapeless(singleId, bundle.tanks(), ShapedRecipe.item(bundleId)));
    }

    private static MaterialForm form(PipeSize size) {
        return MaterialCatalog.get().form(size.form());
    }

    private static ResourceLocation pipe(PipeSize size, Material material) {
        return GTPipes.find(form(size), material).orElseThrow().getId();
    }

    private static void addToTag(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, ResourceLocation block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.toString());
    }
}
