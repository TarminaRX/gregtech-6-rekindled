package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.registry.GTStorageBlocks;
import gregtech.registry.GTWoods;
import gregtech.registry.GTWoods.Panel;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Map;

/** Creates the block states, models and names of all wood that is not part of one of our trees. Fireproof wood looks like any other. */
final class WoodAssets {
    private final Map<ResourceLocation, String> files;
    private final JsonObject names = new JsonObject();

    private WoodAssets(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        WoodAssets assets = new WoodAssets(files);
        assets.addBlocks(new TreeAssets(files));
        GTWoods.panels().values().forEach(assets::addPanel);
        assets.addItem(GTWoods.HAZELNUT, "Hazelnut", "");
        assets.addItem(GTWoods.CINNAMON_BARK, "Cinnamon Bark", "Don't let anyone Challenge you!");
        assets.addItem(GTWoods.COCONUT, "Coconut", "His Coconut Gun can fire in spurts. If he shoots ya, it's gonna hurt!");
        assets.addItem(GTWoods.NUT_REMAINS, "Nut Remains", "");
        assets.addItem(GTWoods.DRY_BARK, "Dry Bark", "Useful for making a simple Fire Starter");
        assets.addItem(GTWoods.GLUE_BOTTLE, "Glue Bottle", "");
        GeneratedPack.addEnglishNames(files, assets.names);
    }

    private void addBlocks(TreeAssets models) {
        GTWoods.planks().forEach(planks -> {
            String texture = planks.isCrate() ? textureOfCrate() : TreeAssets.texture("planks", planks.name());
            if (!planks.isCrate()) models.addPlanks(planks.planks().getId(), texture, planks.plankName() + " Planks" + suffix(planks.isFireproof()));
            models.addSlab(planks.slab().getId(), texture, planks.slabName() + " Slab" + suffix(planks.isFireproof()));
        });
        GTWoods.beams().forEach(beam -> models.addBeam(beam.block().getId(), TreeAssets.texture("beam", beam.name()),
                TreeAssets.texture("beam_top", beam.name()), beam.englishName() + " Beam" + suffix(beam.isFireproof())));
        GTWoods.deadLogs().forEach(log -> {
            String wood = log.wood().getSerializedName();
            models.addBeam(log.block().getId(), TreeAssets.texture("log", wood), TreeAssets.texture("log_top", wood),
                    log.wood().englishName() + " Log" + suffix(log.isFireproof()));
        });
        GTWoods.fireproofTrees().forEach(tree -> {
            String name = tree.type().name();
            models.addLogs(tree.log().getId(), tree.bark().getId(), name, tree.type().englishName() + " Log" + suffix(true));
            models.addBeam(tree.beam().getId(), TreeAssets.texture("beam", name), TreeAssets.texture("beam_top", name),
                    tree.type().englishName() + " Beam" + suffix(true));
        });
        models.finish();
    }

    private static String suffix(boolean isFireproof) {
        return isFireproof ? " (Fireproof)" : "";
    }

    private static String textureOfCrate() {
        return GregTech.id("block/storage/crate").toString();
    }

    /** Two pixels thick, in the middle of the slot like in the original. */
    private void addPanel(Panel panel) {
        ResourceLocation id = panel.item().getId();
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), TreeData.parse("""
                {
                    "parent": "minecraft:block/block", "textures": { "all": "%s", "particle": "%1$s" },
                    "elements": [{ "from": [0, 0, 7], "to": [16, 16, 9], "faces": {
                        "north": { "texture": "#all" }, "south": { "texture": "#all" }, "west": { "texture": "#all" },
                        "east": { "texture": "#all" }, "up": { "texture": "#all" }, "down": { "texture": "#all" }
                    } }]
                }""".formatted(textureOf(panel.planks()))));
        names.addProperty(Util.makeDescriptionId("item", id), "Wooden Panel");
    }

    static String textureOf(ResourceLocation planks) {
        return planks.equals(GTStorageBlocks.EMPTY_CRATE.getId()) ? textureOfCrate() : planks.withPrefix("block/").toString();
    }

    private void addItem(DeferredItem<?> item, String name, String tooltip) {
        ResourceLocation id = item.getId();
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(id.withPrefix("item/")));
        String key = Util.makeDescriptionId("item", id);
        names.addProperty(key, name);
        if (!tooltip.isEmpty()) names.addProperty(key + ".tooltip", tooltip);
    }
}
