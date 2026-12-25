package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.bee.BeeFamily;
import gregtech.bee.BeeKind;
import gregtech.bee.BeeStage;
import gregtech.GregTech;
import gregtech.registry.GTBees;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Creates the models and English names of bumblebees, combs, hives and bumbliaries.
 *
 * <p>All stages of a bee share its picture, with something above it. The client puts them together, so that not every bee has a shape of its own.
 */
public final class BeeAssets {
    private static final String TOOLTIP = "tooltip.gregtech.bumblebee.";

    private final Map<ResourceLocation, String> files;
    private final JsonObject names = new JsonObject();

    private BeeAssets(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        BeeAssets assets = new BeeAssets(files);
        assets.addBees();
        GTBees.combs().forEach((comb, item) -> {
            assets.names.addProperty(Util.makeDescriptionId("item", item.getId()), comb.englishName());
            GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
        });
        assets.addBlock(GTBees.HIVE, Set.of());
        assets.addBlock(GTBees.BUMBLIARY, EnumSet.of(Direction.UP));
        assets.addBlock(GTBees.ADVANCED_BUMBLIARY, ModelBox.ALL);
        assets.addNames();
        GeneratedPack.addEnglishNames(files, assets.names);
    }

    /** What lies above the picture of the bee itself, from back to front. Each is a model of its own as well. */
    public static List<ResourceLocation> overlays(BeeStage stage) {
        List<ResourceLocation> overlays = new ArrayList<>();
        if (stage.life() != BeeStage.DRONE) overlays.add(overlay(stage.life().path()));
        if (stage.isScanned()) overlays.add(overlay("scanned"));
        return overlays;
    }

    private static ResourceLocation overlay(String name) {
        return GregTech.id("item/bumblebee/overlay/" + name);
    }

    private void addBees() {
        for (BeeStage stage : BeeStage.values()) {
            overlays(stage).forEach(overlay -> GeneratedPack.addJson(files, overlay.withPrefix("models/"), GeneratedPack.flatItemModel(overlay)));
        }
        GTBees.bees().forEach(bee -> {
            BeeKind kind = bee.get().kind();
            JsonObject model = GeneratedPack.flatItemModel(GregTech.id("item/bumblebee/" + kind.path()));
            int layer = 1;
            for (ResourceLocation overlay : overlays(bee.get().stage())) model.getAsJsonObject("textures").addProperty("layer" + layer++, overlay.toString());
            GeneratedPack.addJson(files, bee.getId().withPrefix("models/item/"), model);
            names.addProperty(Util.makeDescriptionId("item", bee.getId()), bee.get().stage().englishName(kind.englishName()));
        });
    }

    /** @param overlaid the sides with something above the colour */
    private void addBlock(DeferredBlock<?> block, Set<Direction> overlaid) {
        String folder = block.getId().getPath();
        List<JsonObject> elements = new ArrayList<>(List.of(RotationAssets.WHOLE_BLOCK.element(side -> texture(folder, "colored", side), true, false)));
        if (!overlaid.isEmpty()) elements.add(new ModelBox(0, 0, 0, 16, 16, 16, overlaid).element(side -> texture(folder, "overlay", side), false, false));
        ResourceLocation model = RotationAssets.addModel(files, folder, folder + "/colored/side", elements);
        JsonObject variants = new JsonObject();
        variants.add("", RotationAssets.variant(model));
        CrucibleAssets.addBlock(files, block, variants, model);
    }

    private static String texture(String folder, String layer, Direction side) {
        return RotationAssets.texture(folder + "/" + layer + "/" + (side == Direction.UP ? "top" : side == Direction.DOWN ? "bottom" : "side"));
    }

    private void addNames() {
        names.addProperty("itemGroup.gregtech.bumblebees", "GregTech: Bumblebees");
        names.addProperty(GTBees.HIVE.get().getDescriptionId(), "Bumble Hive");
        GTBees.bumbliaries().forEach(block -> names.addProperty(block.get().getDescriptionId(), block.get().definition().displayName()));
        for (String suffix : List.of("", ".player", ".item")) names.addProperty("death.attack.gregtech.bumble" + suffix, "%1$s was allergic to Bumblebees");
        names.addProperty("message.gregtech.bee.climate", "Temperature: %sK - Humidity: %s");
        names.addProperty("tooltip.gregtech.bumbliary.range", "Range: %s");
        names.addProperty("tooltip.gregtech.bumbliary.scoop", "Use Scoop to extract (Bumble-)Bees");

        for (BeeKind kind : BeeKind.all()) if (!kind.description().isEmpty()) tooltip("description." + kind.path(), kind.description());
        for (BeeFamily.Likes likes : BeeFamily.Likes.values()) tooltip("likes." + likes.name().toLowerCase(Locale.ROOT), likes.englishName());
        tooltip("requirement", "Requirement: %s");
        tooltip("no_genes", "No Genetic Data to display");
        tooltip("no_genes.hint", "Generates random 'Outsider-Plains-Biome' Genes when used");
        tooltip("level", "Level: %s of %s");
        tooltip("not_scanned", "Not scanned yet!");
        tooltip("humidity", "Humidity: %s to %s");
        tooltip("temperature", "Temp: %sK to %sK");
        tooltip("offspring", "Offspring: %s");
        tooltip("life", "Life: %s ticks");
        tooltip("work_force", "Eff: %s%%");
        tooltip("aggressiveness", "Aggro: %s%%");
        tooltip("active.both", "Doesn't take breaks");
        tooltip("active.day", "Works at Day");
        tooltip("active.night", "Works at Night");
        tooltip("active.neither", "Doesn't work at any Time (BUG!!!)");
        tooltip("weather.both", "Can fly during any Weather");
        tooltip("weather.rain", "Can fly during Rain, but not during Storms");
        tooltip("weather.storm", "Can fly during Storms, but not when it Rains");
        tooltip("weather.neither", "Weak to Weather");
        tooltip("place.both", "Doesn't care whether to bee In- or Outside");
        tooltip("place.outside", "Needs to bee Outside");
        tooltip("place.inside", "Needs to bee Inside");
        tooltip("place.neither", "Doesn't work anywhere (BUG!!!)");
    }

    private void tooltip(String key, String text) {
        names.addProperty(TOOLTIP + key, text);
    }
}
