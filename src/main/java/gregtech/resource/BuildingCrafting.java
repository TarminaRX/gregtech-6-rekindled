package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.block.building.BuildingKind;
import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTBuildingBlocks.Track;
import gregtech.registry.GTBuildingBlocks.TrackMaterial;
import gregtech.registry.GTScaffolds;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Creates the crafting recipes of made building blocks, panels, rails, scaffolds and ropes. The original also replaces
 * those of vanilla's rails, which is why {@code data/minecraft/recipe} takes them away.
 */
final class BuildingCrafting {
    private static final String ANY_IRON = "AnyIronOrSteel";
    private static final int PANELS = 6;
    private static final int RAILS = 4;
    /** What the original calls "AnyIron" and "AnyPlastic". There are no tags for them. */
    private static final List<String> IRONS = List.of("Iron", "WroughtIron", "MeteoricIron", "Meteorite");
    private static final List<String> PLASTICS = List.of("Plastic", "Teflon", "PVC", "Bakelite", "HardPlastic");
    private static final List<String> TREATED_WOOD = List.of("WoodTreated", "WoodPolished");
    /** What the original calls "itemRedstone", as form and material. */
    private static final List<List<String>> REDSTONE = List.of(
            List.of("dust", "Redstone"), List.of("gem", "Redstone"), List.of("gemFlawless", "Redstone"), List.of("plateGem", "Redstone"),
            List.of("oreRaw", "Redstone"), List.of("dust", "Redstonia"), List.of("gem", "Redstonia"), List.of("plateGem", "Redstonia"));
    /** How many activator rails come out of one recipe, by the material of the rails. */
    private static final Map<String, Integer> ACTIVATOR_RAILS = Map.ofEntries(
            Map.entry("Aluminium", 1), Map.entry("Magnalium", 1), Map.entry("Bronze", 1), Map.entry("AnyIronSteel", 3), Map.entry("HSLASteel", 3),
            Map.entry("StainlessSteel", 4), Map.entry("Titanium", 6), Map.entry("AnyTungsten", 6), Map.entry("Tungstensteel", 12),
            Map.entry("TungstenCarbide", 12), Map.entry("Adamantium", 64));
    private static final int ACTIVATOR_RAILS_OF_IRON = 2;
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final int DRY_GRASS = 12_001;

    private final Map<ResourceLocation, String> files;

    private BuildingCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        BuildingCrafting crafting = new BuildingCrafting(files);
        crafting.addColored();
        crafting.addPanels();
        crafting.addRails();
        crafting.addScaffolds();
        crafting.addRopes();
        crafting.add(GTBuildingBlocks.EMPTY_CAN.getId(), new ShapedRecipe("Rf", "Cs").with('R', redstone()).with('C', part("plateCurved", "Tin")), 1);
    }

    private void addColored() {
        for (DyeColor color : DyeColor.values()) {
            for (BuildingKind kind : BuildingKind.values()) {
                ResourceLocation block = GTBuildingBlocks.block(kind, color).getId();
                ResourceLocation slab = GTBuildingBlocks.slab(kind, color).getId();
                add(block, "slabs", new ShapedRecipe("X", "X").with('X', ShapedRecipe.item(slab)), 1);
                add(slab, new ShapedRecipe("sX").with('X', ShapedRecipe.item(block)), 2);
            }
            add(GTBuildingBlocks.block(BuildingKind.REINFORCED_CONCRETE, color).getId(), new ShapedRecipe("SD", "X ")
                    .with('S', part("stick", ANY_IRON)).with('D', tool("hand_drill"))
                    .with('X', ShapedRecipe.item(GTBuildingBlocks.block(BuildingKind.CONCRETE, color).getId())), 1);
        }
    }

    private void addPanels() {
        GTBuildingBlocks.panels().values().forEach(panel -> add(panel.getId(), new ShapedRecipe("TsT", "TPT", "TdT")
                .with('T', part("screw", ANY_IRON))
                .with('P', ShapedRecipe.item(GTBuildingBlocks.block(panel.get().kind(), panel.get().color()).getId())), PANELS));
    }

    // Rails

    private void addRails() {
        for (Track track : GTBuildingBlocks.tracks()) {
            TrackMaterial material = track.material();
            JsonElement rail = part("railGt", material.material());
            add(track.block().getId(), switch (track.kind()) {
                case PLAIN -> plainRail(rail);
                case BOOSTER -> boosterRail(rail, part("railGt", material.conductor()));
                case DETECTOR -> detectorRail(rail);
            }, RAILS);
        }
        JsonElement iron = anyOf("railGt", IRONS);
        addVanilla(Items.RAIL, "iron", plainRail(iron), RAILS);
        addVanilla(Items.POWERED_RAIL, "iron", boosterRail(iron, part("railGt", "Gold")), RAILS);
        addVanilla(Items.DETECTOR_RAIL, "iron", detectorRail(iron), RAILS);
        addVanilla(Items.ACTIVATOR_RAIL, "iron", activatorRail(iron), ACTIVATOR_RAILS_OF_IRON);
        ACTIVATOR_RAILS.forEach((material, count) -> addVanilla(Items.ACTIVATOR_RAIL, ResourceNames.toSnakeCase(material),
                activatorRail(part("railGt", material)), count));
    }

    private static ShapedRecipe plainRail(JsonElement rail) {
        return new ShapedRecipe("RSR", "RSR", "RSR").with('R', rail).with('S', treatedStick());
    }

    private static ShapedRecipe boosterRail(JsonElement rail, JsonElement conductor) {
        return new ShapedRecipe("RSR", "GDG", "RSR").with('R', rail).with('S', treatedStick()).with('G', conductor).with('D', redstone());
    }

    private static ShapedRecipe detectorRail(JsonElement rail) {
        return new ShapedRecipe("RSR", "RPR", "RDR").with('R', rail).with('S', treatedStick()).with('D', redstone())
                .with('P', item(Items.STONE_PRESSURE_PLATE));
    }

    private static ShapedRecipe activatorRail(JsonElement rail) {
        return new ShapedRecipe("RSR", "RTR", "RSR").with('R', rail).with('S', treatedStick()).with('T', item(Items.REDSTONE_TORCH));
    }

    private void addVanilla(Item result, String from, ShapedRecipe recipe, int count) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(result);
        ShapedRecipe.add(files, GregTech.id(id.getPath() + "_from_" + from), recipe.makes(id, count));
    }

    // Climbing

    private void addScaffolds() {
        GTScaffolds.scaffolds().forEach(scaffold -> {
            String material = scaffold.get().definition().parameters().getString("gt.material");
            add(scaffold.getId(), new ShapedRecipe("TPT", "SdS")
                    .with('T', part("screw", material)).with('P', part("plate", material)).with('S', part("stick", material)), 1);
        });
    }

    /** The one of hemp needs a plant of other mods here, but a loom makes it of any fiber. */
    private void addRopes() {
        addRope(32_012, item(Items.STRING), tool("scissors"));
        JsonArray blades = new JsonArray();
        List.of("knife", "sword").forEach(blade -> blades.add(tool(blade)));
        addRope(32_108, item(Items.VINE), blades);
        addRope(32_014, anyOf("wireFine", PLASTICS), tool("scissors"));
        addRope(32_112, part("wireFine", "AnyIronSteel"), tool("wire_cutter"));
        Set<Item> dryGrass = OldItems.find(FOOD, DRY_GRASS);
        if (!dryGrass.isEmpty()) {
            add(GTScaffolds.ropes().get(32_013).getId(), new ShapedRecipe(" GG", "GGG", "GGQ")
                    .with('G', item(dryGrass.iterator().next())).with('Q', tool("scissors")), 1);
        }
    }

    private void addRope(int id, JsonElement strand, JsonElement tool) {
        add(GTScaffolds.ropes().get(id).getId(), new ShapedRecipe(" S", "SS", "SQ").with('S', strand).with('Q', tool), 1);
    }

    // Ingredients

    private static JsonElement treatedStick() {
        return anyOf("stick", TREATED_WOOD);
    }

    private static JsonElement redstone() {
        JsonArray kinds = new JsonArray();
        for (List<String> kind : REDSTONE) addPart(kinds, kind.getFirst(), kind.getLast());
        return kinds;
    }

    /** Leaves out what does not exist in this form. */
    private static JsonElement anyOf(String form, List<String> materials) {
        JsonArray parts = new JsonArray();
        materials.forEach(material -> addPart(parts, form, material));
        if (parts.isEmpty()) throw new IllegalStateException("There is no " + form + " of " + materials);
        return parts;
    }

    private static void addPart(JsonArray parts, String form, String material) {
        ShapedRecipe.materialItem(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material)).ifPresent(parts::add);
    }

    /** @param material may also be a group */
    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static JsonObject tool(String name) {
        return ShapedRecipe.tag(GTTools.usableAs(name).location());
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item));
    }

    private void add(ResourceLocation result, ShapedRecipe recipe, int count) {
        ShapedRecipe.add(files, result, recipe.makes(result, count));
    }

    private void add(ResourceLocation result, String from, ShapedRecipe recipe, int count) {
        ShapedRecipe.add(files, result.withSuffix("_from_" + from), recipe.makes(result, count));
    }
}
