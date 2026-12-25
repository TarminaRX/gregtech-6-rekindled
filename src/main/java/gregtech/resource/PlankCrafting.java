package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTTools;
import gregtech.registry.GTWoods.Planks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * Creates the recipes that the original has for every kind of planks, and for what they are cut from. See
 * {@code Loader_Recipes_Woods}.
 *
 * <p>Two planks above each other give the four sticks of vanilla, not two of their own wood.
 */
final class PlankCrafting {
    private final Map<ResourceLocation, String> files;
    private final String name;
    private final ResourceLocation planks;
    private final ResourceLocation slab;
    private final Material material;

    /**
     * @param name     what tells its recipes from those of other planks
     * @param material what the parts are made of
     */
    PlankCrafting(Map<ResourceLocation, String> files, String name, ResourceLocation planks, ResourceLocation slab, String material) {
        this.files = files;
        this.name = name;
        this.planks = planks;
        this.slab = slab;
        this.material = MaterialCatalog.get().material(material);
    }

    static PlankCrafting of(Map<ResourceLocation, String> files, Planks planks) {
        return new PlankCrafting(files, (planks.isFireproof() ? "fireproof_" : "") + planks.name(),
                planks.planks().getId(), planks.slab().getId(), planks.material());
    }

    /**
     * Everything but what logs and beams give.
     *
     * @param stick what sticks are made of, or empty for none
     */
    void addAll(ResourceLocation stairs, String stick) {
        addParts();
        if (!stick.isEmpty()) addStick(stick);
        addRollingPins();
        addSlabsAndToolHeads(stairs);
    }

    void addSlabsAndToolHeads(ResourceLocation stairs) {
        addSlabs(stairs);
        addExactPart("casingSmall", 2, " X", "s ");
        if (material.name().equals("WoodTreated")) {
            // Vanilla does not know them as planks, so its own recipe for sticks does not work.
            ResourceLocation sticks = ResourceLocation.withDefaultNamespace("stick");
            add(GregTech.id("stick"), "two_" + name + "_planks", new ShapedRecipe("X", "X").with('X', ShapedRecipe.item(planks)).makes(sticks, 2));
        } else {
            // Oil has soaked into treated wood, which spoils it for tools.
            addRawToolHeads();
        }
    }

    void addRollingPins() {
        addRollingPin("file", "  S", " X ", "S f");
        addRollingPin("knife", "  S", " X ", "S k");
    }

    /** Planks from logs or beams, by hand and with a saw. */
    void addPlanksFrom(ResourceLocation wood, String from, int byHand, int withSaw) {
        ResourceLocation result = GregTech.id(planks.getPath());
        add(result, from, ShapedRecipe.shapeless(planks, byHand, ShapedRecipe.item(wood)));
        addSawnPlanks(wood, from, withSaw);
    }

    void addSawnPlanks(ResourceLocation wood, String from, int count) {
        add(GregTech.id(planks.getPath()), from + "_with_saw", new ShapedRecipe("s", "X").with('X', ShapedRecipe.item(wood)).makes(planks, count));
    }

    /** Long sticks from logs or beams. */
    void addSticksFrom(ResourceLocation wood, String from, int count) {
        addSticksFrom(files, wood, name + "_" + from, material.name(), count);
    }

    static void addSticksFrom(Map<ResourceLocation, String> files, ResourceLocation wood, String from, String material, int count) {
        ResourceLocation stick = idOf("stickLong", MaterialCatalog.get().material(material));
        ShapedRecipe.add(files, stick.withSuffix("_from_" + from), new ShapedRecipe("sXf").with('X', ShapedRecipe.item(wood)).makes(stick, count));
    }

    private void addSlabs(ResourceLocation stairs) {
        add(GregTech.id(planks.getPath()), "slabs", new ShapedRecipe("X", "X").with('X', ShapedRecipe.item(slab)).makes(planks, 1));
        add(GregTech.id(slab.getPath()), "planks", new ShapedRecipe("vX").with('X', ShapedRecipe.item(planks)).makes(slab, 2));
        ResourceLocation stairsRecipe = GregTech.id(stairs.getPath());
        add(stairsRecipe, name + "_planks", new ShapedRecipe("vX", "XX").with('X', ShapedRecipe.item(planks)).makes(stairs, 4));
        add(stairsRecipe, name + "_slabs", new ShapedRecipe("vX", "XX").with('X', ShapedRecipe.item(slab)).makes(stairs, 2));
    }

    void addStick(String stick) {
        ResourceLocation item = MaterialItemLookup.find(MaterialCatalog.get().form("stick"), MaterialCatalog.get().material(stick))
                .map(BuiltInRegistries.ITEM::getKey).orElseThrow();
        add(GregTech.id("stick/" + item.getPath().replace("stick/", "")), name + "_planks",
                new ShapedRecipe("s", "X").with('X', ShapedRecipe.item(planks)).makes(item, 2));
    }

    /** Without small casings and raw heads of tools. */
    void addParts() {
        addPart("toolHeadHammer", 1, "XX ", "XXg", "XXv");
        // Its mirror image makes a small casing.
        addExactPart("gearGtSmall", 1, "X ", " s");
        addPart("plateTiny", 9, "s ", " X");
        addPart("ring", 4, "X ", " k");
        addPart("round", 9, "X ", "fk");
        ResourceLocation gear = idOf("gearGt", material);
        add(gear, name + "_planks", new ShapedRecipe("BXB", "XsX", "BXB").with('X', ShapedRecipe.item(planks))
                .with('B', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("bolt"), material.name()))).makes(gear, 1));
    }

    private void addRawToolHeads() {
        addPart("toolHeadRawArrow", 4, "  X", "r v");
        addPart("toolHeadRawSword", 1, " X ", "rXv");
        addPart("toolHeadRawPickaxe", 1, "XXX", "rgv");
        addPart("toolHeadRawShovel", 1, "rXv");
        addPart("toolHeadRawSpade", 1, " X ", "r v");
        addPart("toolHeadRawAxe", 1, " XX", "rXv");
        addPart("toolHeadRawHoe", 1, " XX", "r v");
        addPart("toolHeadRawSense", 1, "XXX", "   ", "r v");
        addPart("toolHeadRawPlow", 1, "XXX", "XXX", "r v");
    }

    private void addRollingPin(String tool, String... pattern) {
        ResourceLocation rollingPin = GTTools.ROLLING_PIN.getId();
        String wood = ResourceNames.toSnakeCase(material.name());
        // Several kinds of planks can be of the same wood.
        String suffix = files.containsKey(rollingPin.withPrefix("recipe/").withSuffix("/" + wood + "_with_" + tool + ".json")) ? name + "_planks" : wood;
        ShapedRecipe.add(files, rollingPin.withSuffix("/" + suffix + "_with_" + tool), new ShapedRecipe(pattern)
                .with('X', ShapedRecipe.item(planks))
                .with('S', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("stick"), "AnyWood")))
                .makesTool(rollingPin, material.name(), "Wood"));
    }

    private void addPart(String form, int count, String... pattern) {
        ResourceLocation part = idOf(form, material);
        add(part, name + "_planks", new ShapedRecipe(pattern).with('X', ShapedRecipe.item(planks)).makes(part, count));
    }

    private void addExactPart(String form, int count, String... pattern) {
        ResourceLocation part = idOf(form, material);
        add(part, name + "_planks", new ShapedRecipe(pattern).with('X', ShapedRecipe.item(planks)).makesExactly(part, count));
    }

    private static ResourceLocation idOf(String form, Material material) {
        MaterialForm found = MaterialCatalog.get().form(form);
        return GregTech.id(ResourceNames.itemPath(found, material));
    }

    private void add(ResourceLocation result, String from, JsonObject recipe) {
        ShapedRecipe.add(files, result.withSuffix("_from_" + from), recipe);
    }
}
