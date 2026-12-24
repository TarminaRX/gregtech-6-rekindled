package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTCrucibles.ClayMold;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/** Creates the recipes that press an item into a soft clay mold, which then has the shape of that item. */
final class ClayImprints {
    private static final Set<String> PLASTICS = Set.of("Plastic", "Teflon", "PVC", "Bakelite", "HardPlastic");
    private static final Set<String> IRON_OR_STEEL = Set.of("Iron", "Steel", "PigIron", "WroughtIron", "IronCompressed",
            "MeteoricIron", "MeteoricSteel", "Knightmetal", "Meteorite", "CastIron", "Enori");
    /** These have the flags of wood or stone, but the original does not count them. */
    private static final Set<String> NO_ORDINARY_WOOD = Set.of("Steeleaf", "Ironwood", "Fireleaf");
    private static final Set<String> NO_ORDINARY_STONE = Set.of("Obsidian", "PetrifiedWood", "Bedrock", "Flint");

    /** What a sample may be made of. Where two samples are needed, both have to be from the same line. */
    private static final Map<String, Predicate<Material>> SAMPLE_MATERIALS = new LinkedHashMap<>();

    static {
        SAMPLE_MATERIALS.put("wood_or_plastic", material -> PLASTICS.contains(material.name())
                || material.hasTag(MaterialTags.WOOD) && !NO_ORDINARY_WOOD.contains(material.name()));
        SAMPLE_MATERIALS.put("stone", material -> material.name().equals("NetherBrick")
                || material.hasTag(MaterialTags.STONE) && !NO_ORDINARY_STONE.contains(material.name()));
        SAMPLE_MATERIALS.put("wax", material -> material.name().startsWith("Wax"));
        SAMPLE_MATERIALS.put("iron_or_steel", material -> IRON_OR_STEEL.contains(material.name()));
        SAMPLE_MATERIALS.put("copper", material -> Set.of("Copper", "AnnealedCopper").contains(material.name()));
        for (String metal : List.of("Glass", "Tin", "Zinc", "Lead", "Bismuth", "Brass", "Bronze", "ArsenicCopper",
                "ArsenicBronze", "BismuthBronze", "Gold")) {
            SAMPLE_MATERIALS.put(ResourceNames.toSnakeCase(metal), material -> material.name().equals(metal));
        }
    }

    /** Gem plates are as good as metal ones. */
    private static final Map<String, String> SIMILAR_FORMS = Map.of("plate", "plateGem", "plateTiny", "plateGemTiny");
    private static final JsonObject PANE = tag("c", "glass_panes");
    private static final JsonObject PLANKS = tag("minecraft", "planks");
    /** Ordinary things that have the right shape. */
    private static final Map<String, List<JsonObject>> OTHER_SAMPLES = Map.of(
            "ingot", List.of(item("brick")),
            "plate", List.of(PANE, PLANKS),
            "toolHeadHammer", List.of(ShapedRecipe.item(GTTools.SOFT_HAMMER.getId())),
            "toolHeadRawArrow", List.of(item("flint"), item("arrow"), form("arrowGtWood"), form("arrowGtPlastic")));
    private static final Map<String, DeferredItem<?>> TOOLS = Map.of(
            "toolHeadRawSword", GTTools.SWORD, "toolHeadRawPickaxe", GTTools.PICKAXE, "toolHeadRawShovel", GTTools.SHOVEL,
            "toolHeadRawAxe", GTTools.AXE, "toolHeadRawHoe", GTTools.HOE, "toolHeadRawSaw", GTTools.SAW,
            "toolHeadHammer", GTTools.HARD_HAMMER, "toolHeadFile", GTTools.FILE,
            "toolHeadScrewdriver", GTTools.SCREWDRIVER, "toolHeadRawChisel", GTTools.CHISEL);
    private static final String TOOL_HEAD = "toolHead";
    private static final String UNFINISHED = "toolHeadRaw";

    private ClayImprints() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (ClayMold mold : GTCrucibles.shapedClayMolds()) {
            JsonArray samples = mold.form().name().startsWith(TOOL_HEAD) ? toolSamples(mold.form().name()) : partSamples(files, mold.form().name());
            OTHER_SAMPLES.getOrDefault(mold.form().name(), List.of()).forEach(samples::add);
            add(files, mold, "", samples);
        }
        addPairs(files);
    }

    /** A tool, its head before and after it was sharpened, or the wooden and stone tool of vanilla. */
    private static JsonArray toolSamples(String form) {
        JsonArray samples = new JsonArray();
        samples.add(form(form));
        if (form.startsWith(UNFINISHED)) samples.add(form(TOOL_HEAD + form.substring(UNFINISHED.length())));
        DeferredItem<?> tool = TOOLS.get(form);
        if (tool == null) return samples;
        samples.add(ShapedRecipe.item(tool.getId()));
        for (String material : List.of("wooden", "stone")) {
            ResourceLocation vanilla = ResourceLocation.withDefaultNamespace(material + "_" + tool.getId().getPath());
            if (BuiltInRegistries.ITEM.containsKey(vanilla)) samples.add(ShapedRecipe.item(vanilla));
        }
        return samples;
    }

    private static JsonArray partSamples(Map<ResourceLocation, String> files, String form) {
        JsonArray samples = new JsonArray();
        for (String line : SAMPLE_MATERIALS.keySet()) {
            sample(files, form, line).ifPresent(samples::add);
            if (SIMILAR_FORMS.containsKey(form)) sample(files, SIMILAR_FORMS.get(form), line).ifPresent(samples::add);
        }
        return samples;
    }

    /** Shapes that take two things to press. */
    private static void addPairs(Map<ResourceLocation, String> files) {
        addPair(files, "toolHeadRawAxeDouble", "axe_heads", form("toolHeadAxe"), form("toolHeadAxe"));
        addPair(files, "toolHeadRawAxeDouble", "raw_axe_heads", form("toolHeadRawAxe"), form("toolHeadRawAxe"));
        addPair(files, "toolHeadFile", "panes", PANE, PANE);
        addPair(files, "toolHeadFile", "planks", PLANKS, PLANKS);
        for (String line : SAMPLE_MATERIALS.keySet()) {
            Optional<JsonObject> plate = sample(files, "plate", line);
            Optional<JsonObject> stick = sample(files, "stick", line);
            plate.ifPresent(sample -> addPair(files, "toolHeadFile", line, sample, sample));
            stick.ifPresent(sample -> {
                addPair(files, "stickLong", line, sample, sample);
                addPair(files, "toolHeadRawChisel", line + "_and_pane", PANE, sample);
                addPair(files, "toolHeadRawChisel", line + "_and_planks", PLANKS, sample);
                plate.ifPresent(other -> addPair(files, "toolHeadRawChisel", line, other, sample));
            });
        }
    }

    private static void addPair(Map<ResourceLocation, String> files, String form, String name, JsonObject first, JsonObject second) {
        ClayMold mold = GTCrucibles.shapedClayMolds().stream()
                .filter(candidate -> candidate.form().name().equals(form)).findFirst().orElseThrow();
        add(files, mold, "_from_two_" + name, first, second);
    }

    private static void add(Map<ResourceLocation, String> files, ClayMold mold, String suffix, JsonElement... samples) {
        JsonElement[] ingredients = new JsonElement[samples.length + 1];
        ingredients[0] = ShapedRecipe.item(GTCrucibles.CLAY_MOLD.getId());
        System.arraycopy(samples, 0, ingredients, 1, samples.length);
        ShapedRecipe.add(files, mold.item().getId().withSuffix(suffix), ShapedRecipe.shapeless(mold.item().getId(), 1, ingredients));
    }

    /** The tag for a form of one line of materials, or empty if there are no such items. */
    private static Optional<JsonObject> sample(Map<ResourceLocation, String> files, String formName, String line) {
        MaterialForm form = MaterialCatalog.get().form(formName);
        ResourceLocation tag = GregTech.id("clay_samples/" + ResourceNames.toSnakeCase(formName) + "/" + line);
        JsonArray items = new JsonArray();
        MaterialCatalog.get().materials().stream()
                .filter(material -> !material.isReplaced())
                .filter(SAMPLE_MATERIALS.get(line))
                .flatMap(material -> MaterialItemLookup.find(form, material).stream())
                .map(item -> BuiltInRegistries.ITEM.getKey(item).toString())
                .distinct()
                .forEach(items::add);
        if (items.isEmpty()) return Optional.empty();
        JsonObject content = new JsonObject();
        content.add("values", items);
        GeneratedPack.addJson(files, tag.withPrefix("tags/item/"), content);
        return Optional.of(ShapedRecipe.tag(tag));
    }

    private static JsonObject form(String name) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(name)));
    }

    private static JsonObject item(String vanilla) {
        return ShapedRecipe.item(ResourceLocation.withDefaultNamespace(vanilla));
    }

    private static JsonObject tag(String namespace, String path) {
        return ShapedRecipe.tag(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }
}
