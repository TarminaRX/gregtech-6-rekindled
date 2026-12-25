package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.material.ResourceNames;
import gregtech.registry.GTBottles;
import gregtech.registry.GTPipes;
import gregtech.registry.GTRotation;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTools;
import gregtech.registry.GTWoods;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.Tags;

import java.util.Arrays;
import java.util.Map;

/**
 * Creates the recipes of everything that needs planks, beams or glue: barrels, pipes, things that turn, and panels.
 *
 * <p>The huge wooden axle has none yet, because nothing here holds a bucket of creosote.
 */
final class WoodenMachineCrafting {
    private static final String ANY_IRON = MaterialGroup.IRON_OR_STEEL.originalName();
    /** The hoops of cheap barrels, by the number of the barrel in the original. */
    private static final Map<Integer, String> CHEAP_BARRELS = Map.of(32733, "Lead", 32752, "Bismuth", 32753, "Bronze", 32754, "Brass");
    private static final Map<Integer, String> GOOD_BARRELS = Map.of(32714, "WoodTreated", 32109, "Rainbowood", 32734, "Ironwood");
    private static final int GEARBOX = 24809;
    private static final int TRANSFORMER = 24808;
    private static final int ROTATION_ENGINE = 24807;
    private static final int MEDIUM_AXLE = 24801;

    private final Map<ResourceLocation, String> files;

    private WoodenMachineCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        WoodenMachineCrafting crafting = new WoodenMachineCrafting(files);
        crafting.addBarrels();
        crafting.addPipes();
        crafting.addTurningThings();
        crafting.addPanels();
        crafting.addPartsFromButtons();
        crafting.addPartsOfRainbowood();
        crafting.addGluedThings();
        crafting.addThingsOfVanilla();
        crafting.takeThingsApart();
        // The one of vanilla is gone.
        ResourceLocation bowl = ResourceLocation.withDefaultNamespace("bowl");
        ShapedRecipe.add(files, GregTech.id("bowl"), new ShapedRecipe("k", "X").with('X', ShapedRecipe.tag(ItemTags.PLANKS.location())).makes(bowl, 1));
    }

    private void addBarrels() {
        CHEAP_BARRELS.forEach((number, metal) -> addBarrel(number, anyPlanks(), metal));
        GOOD_BARRELS.forEach((number, wood) -> addBarrel(number, part("plate", wood), ANY_IRON));
    }

    private void addBarrel(int number, JsonObject planks, String metal) {
        ResourceLocation barrel = GTTanks.byId().get(number).getId();
        ShapedRecipe.add(files, barrel, new ShapedRecipe("rGs", "PSP", "PSP").with('G', glue()).with('P', planks)
                .with('S', part("stickLong", metal)).makes(barrel, 1));
    }

    private void addPipes() {
        addPipe("pipeTiny", ShapedRecipe.tag(ItemTags.WOODEN_SLABS.location()), "  s", " X ", "r  ");
        addPipe("pipeSmall", anyPlanks(), "  s", " X ", "r  ");
        addPipe("pipeMedium", anyPlanks(), "  s", "XXX", "r  ");
        addPipe("pipeLarge", anyPlanks(), "XXs", "X X", "rXX");
        addPipe("pipeHuge", ShapedRecipe.tag(WoodData.BEAMS), "  s", "X X", "r  ");
    }

    private void addPipe(String form, JsonObject wood, String... pattern) {
        ResourceLocation pipe = GTPipes.find(MaterialCatalog.get().form(form), MaterialCatalog.get().material("Wood")).orElseThrow().getId();
        ShapedRecipe.add(files, pipe, new ShapedRecipe(pattern).with('X', wood).makes(pipe, 1));
    }

    private void addTurningThings() {
        addTurning(GEARBOX, new ShapedRecipe("PsP", "ALA", "PAP"));
        addTurning(TRANSFORMER, new ShapedRecipe("ASL", "SGS", "PSA")
                .with('S', part("gearGtSmall", "WoodTreated")).with('G', part("gearGt", "WoodTreated")));
        addTurning(ROTATION_ENGINE, new ShapedRecipe("PSP", "wAL", "GAG")
                .with('S', part("gearGtSmall", "WoodTreated")).with('G', part("gearGt", "WoodTreated")));
    }

    private void addTurning(int number, ShapedRecipe recipe) {
        ResourceLocation machine = turning(number);
        ShapedRecipe.add(files, machine, recipe.with('P', part("plate", "WoodTreated")).with('A', ShapedRecipe.item(turning(MEDIUM_AXLE)))
                .with('L', ShapedRecipe.tag(GTBottles.EARLY_LUBRICANTS.location())).makes(machine, 1));
    }

    private static ResourceLocation turning(int number) {
        return GTRotation.all().entrySet().stream().filter(entry -> entry.getKey().id() == number).findFirst().orElseThrow().getValue().getId();
    }

    private void addPanels() {
        GTWoods.panels().values().forEach(panel -> ShapedRecipe.add(files, panel.item().getId(), new ShapedRecipe("TsT", "TPT", "TdT")
                .with('T', part("screw", ANY_IRON)).with('P', ShapedRecipe.item(panel.planks())).makes(panel.item().getId(), 6)));
    }

    /** A wooden button is as good as a small piece of wood. */
    private void addPartsFromButtons() {
        JsonObject button = ShapedRecipe.tag(ItemTags.WOODEN_BUTTONS.location());
        add("gearGt", 1, new ShapedRecipe("BXB", "XsX", "BXB").with('X', anyPlanks()).with('B', button));
        addExactly("gearGtSmall", 1, new ShapedRecipe("X ", " s").with('X', button));
        addExactly("casingSmall", 2, new ShapedRecipe(" X", "s ").with('X', button));
        addFromButton("plateTiny", 9, "s ", " X");
        addFromButton("ring", 4, "X ", " k");
        addFromButton("round", 9, "X ", "fk");
        addFromButton("toolHeadHammer", 1, "XX ", "XXg", "XXv");
        addFromButton("toolHeadRawArrow", 4, "  X", "r v");
        addFromButton("toolHeadRawSword", 1, " X ", "rXv");
        addFromButton("toolHeadRawPickaxe", 1, "XXX", "rgv");
        addFromButton("toolHeadRawShovel", 1, "rXv");
        addFromButton("toolHeadRawSpade", 1, " X ", "r v");
        addFromButton("toolHeadRawAxe", 1, " XX", "rXv");
        addFromButton("toolHeadRawHoe", 1, " XX", "r v");
        addFromButton("toolHeadRawSense", 1, "XXX", "   ", "r v");
        addFromButton("toolHeadRawPlow", 1, "XXX", "XXX", "r v");
    }

    private void addFromButton(String form, int count, String... pattern) {
        add(form, count, new ShapedRecipe(pattern).with('X', ShapedRecipe.tag(ItemTags.WOODEN_BUTTONS.location())));
    }

    private void add(String form, int count, ShapedRecipe recipe) {
        ResourceLocation part = idOf(form, "Wood");
        ShapedRecipe.add(files, part.withSuffix("_from_buttons"), recipe.makes(part, count));
    }

    private void addExactly(String form, int count, ShapedRecipe recipe) {
        ResourceLocation part = idOf(form, "Wood");
        ShapedRecipe.add(files, part.withSuffix("_from_buttons"), recipe.makesExactly(part, count));
    }

    /** Magic makes it hard enough to be hammered like metal. */
    private void addPartsOfRainbowood() {
        addOfRainbowood("toolHeadSword", " X ", "fXh");
        addOfRainbowood("toolHeadShovel", "fXh");
        addOfRainbowood("toolHeadSpade", "fXh", " s ");
    }

    private void addOfRainbowood(String form, String... pattern) {
        ResourceLocation part = idOf(form, "Rainbowood");
        ShapedRecipe.add(files, part.withSuffix("_from_planks"), new ShapedRecipe(pattern).with('X', part("plate", "Rainbowood")).makes(part, 1));
    }

    private void addGluedThings() {
        ResourceLocation paper = idOf("plateDouble", "Paper");
        ResourceLocation sheet = ResourceLocation.withDefaultNamespace("paper");
        for (int count = 1; count <= 4; count++) {
            JsonElement[] ingredients = new JsonElement[2 * count + 1];
            Arrays.fill(ingredients, ShapedRecipe.item(sheet));
            ingredients[2 * count] = glue();
            ShapedRecipe.add(files, paper.withSuffix("_from_" + 2 * count + "_sheets_with_glue"), ShapedRecipe.shapeless(paper, count, ingredients));
        }
        ResourceLocation lead = ResourceLocation.withDefaultNamespace("lead");
        ShapedRecipe.add(files, GregTech.id("lead_from_glue"), new ShapedRecipe(" SS", " GS", "S  ")
                .with('S', ShapedRecipe.tag(Tags.Items.STRINGS.location())).with('G', glue()).makes(lead, 1));
    }

    /**
     * Vanilla makes these of its own planks only. Those of our trees give the kind of oak, which was the only one in the
     * original, but as many as oak does today.
     */
    private void addThingsOfVanilla() {
        JsonObject planks = ShapedRecipe.tag(WoodData.PLANKS_WITHOUT_DOORS);
        JsonObject stick = ShapedRecipe.tag(Tags.Items.RODS_WOODEN.location());
        addOak("button", 1, new ShapedRecipe("X").with('X', planks));
        addOak("door", 3, new ShapedRecipe("XX", "XX", "XX").with('X', planks));
        addOak("trapdoor", 2, new ShapedRecipe("XXX", "XXX").with('X', planks));
        addOak("boat", 1, new ShapedRecipe("X X", "XXX").with('X', planks));
        addOak("sign", 3, new ShapedRecipe("XXX", "XXX", " I ").with('X', planks).with('I', stick));
        addOak("fence_gate", 1, new ShapedRecipe("IXI", "IXI").with('X', planks).with('I', stick));
        addOak("fence", 3, new ShapedRecipe("XIX", "XIX").with('X', planks).with('I', stick));
        JsonArray anyOfOurs = new JsonArray();
        anyOfOurs.add(planks);
        anyOfOurs.add(part("plate", "WoodTreated"));
        addOak("pressure_plate", 1, new ShapedRecipe("XX").with('X', anyOfOurs));
    }

    private void addOak(String thing, int count, ShapedRecipe recipe) {
        ShapedRecipe.add(files, GregTech.id("oak_" + thing + "_from_our_planks"), recipe.makes(ResourceLocation.withDefaultNamespace("oak_" + thing), count));
    }

    /** A saw gets the planks back out of wooden things of vanilla. */
    private void takeThingsApart() {
        // Diagonally to each other, a saw and a button make small gears and casings.
        ResourceLocation planks = GregTech.id("planks/wood");
        JsonObject button = ShapedRecipe.tag(ItemTags.WOODEN_BUTTONS.location());
        ShapedRecipe.add(files, planks.withSuffix("_from_button"), new ShapedRecipe("sX").with('X', button).makes(planks, 1));
        ShapedRecipe.add(files, planks.withSuffix("_from_button_below"), new ShapedRecipe("s", "X").with('X', button).makes(planks, 1));
        takeApart("pressure_plate", 2, ShapedRecipe.tag(ItemTags.WOODEN_PRESSURE_PLATES.location()));
        takeApart("sign", 2, ShapedRecipe.tag(ItemTags.SIGNS.location()));
        takeApart("door", 2, ShapedRecipe.tag(ItemTags.WOODEN_DOORS.location()));
        takeApart("fence_gate", 2, ShapedRecipe.tag(ItemTags.FENCE_GATES.location()));
        takeApart("trapdoor", 3, ShapedRecipe.tag(ItemTags.WOODEN_TRAPDOORS.location()));
        takeApart("bed", 3, ShapedRecipe.tag(ItemTags.BEDS.location()));
        takeApart("crafting_table", 4, vanilla("crafting_table"));
        takeApart("boat", 5, ShapedRecipe.tag(ItemTags.BOATS.location()));
        takeApart("bookshelf", 6, vanilla("bookshelf"));
        takeApart("chest", 8, vanilla("chest"));
        takeApart("trapped_chest", 8, vanilla("trapped_chest"));
        takeApart("note_block", 8, vanilla("note_block"));
        takeApart("jukebox", 8, vanilla("jukebox"));
    }

    private void takeApart(String thing, int count, JsonObject ingredient) {
        ResourceLocation planks = GregTech.id("planks/wood");
        ShapedRecipe.add(files, planks.withSuffix("_from_" + thing), ShapedRecipe.shapeless(planks, count,
                ShapedRecipe.tag(GTTools.usableAs("saw").location()), ingredient));
    }

    private static JsonObject vanilla(String item) {
        return ShapedRecipe.item(ResourceLocation.withDefaultNamespace(item));
    }

    private static JsonObject glue() {
        return ShapedRecipe.tag(WoodData.GLUE);
    }

    private static JsonObject anyPlanks() {
        return ShapedRecipe.tag(WoodData.ANY_PLANKS);
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static ResourceLocation idOf(String form, String material) {
        return GregTech.id(ResourceNames.itemPath(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material)));
    }
}
