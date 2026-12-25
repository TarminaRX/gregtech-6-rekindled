package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.item.gadget.CompassItem;
import gregtech.item.gadget.LighterItem;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.registry.GTGadgets;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Creates the crafting recipes, tags and loot of the small things in {@link GTGadgets}. */
final class GadgetData {
    /** Everything that lights a fire in a recipe. */
    static final ResourceLocation FIRESTARTERS = GregTech.id("firestarters");
    private static final ResourceLocation ENDLESS = GregTech.id("autocrafter_endless");

    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final int DRY_GRASS = 12_001;
    private static final int DRY_BARK = 12_201;
    private static final int FIRST_ROBOT_TIP = 8000;
    private static final int LAST_ROBOT_TIP = 8009;
    private static final int LAST_LIGHTER = 5015;
    private static final int FIRST_LIGHTER = 5000;
    /** Machines for HV by their numbers without the voltage. */
    private static final int MOTOR = 12_003;
    private static final int CONVEYOR = 12_043;
    private static final int PISTON = 12_063;
    private static final int EMITTER_EV = 12_124;


    private static final List<String> PHOSPHORUS = List.of("Phosphor", "Phosphorus", "BluePhosphorus", "RedPhosphorus", "WhitePhosphorus");
    private static final List<String> PLASTICS = List.of("Plastic", "Teflon", "PVC", "Bakelite", "HardPlastic");
    /** Wooden in name or nature, but no wood that burns like a match. */
    private static final Set<String> NOT_FOR_MATCHES = Set.of("Bark", "Fireleaf", "Ironwood", "LiveRoot", "PetrifiedWood", "Steeleaf");

    private final Map<ResourceLocation, String> files;

    private GadgetData(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        GadgetData data = new GadgetData(files);
        data.addTags();
        data.addLighters();
        data.addRobotTips();
        data.addRemote();
        data.addCompasses();
    }

    private void addTags() {
        GTGadgets.entries().forEach(entry -> entry.usableAs().forEach(tool -> addToTag(GTTools.usableAs(tool).location(), entry)));
        Map<Integer, GTGadgets.Entry> things = GTGadgets.smallThings();
        for (int id = FIRST_ROBOT_TIP; id <= LAST_ROBOT_TIP; id++) addToTag(ENDLESS, things.get(id));
        List.of(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE, GTMoreTools.FLINT_AND_TINDER).forEach(lighter -> addToTag(FIRESTARTERS, lighter));
        things.values().stream().filter(entry -> entry.id() >= FIRST_LIGHTER && entry.id() <= LAST_LIGHTER)
                .filter(entry -> entry.asItem() instanceof LighterItem).forEach(entry -> addToTag(FIRESTARTERS, entry));
    }

    private void addLighters() {
        JsonArray bolts = new JsonArray();
        MaterialCatalog.get().materials().stream().filter(material -> material.hasTag(MaterialTags.WOOD) && !NOT_FOR_MATCHES.contains(material.name()) && !material.isReplaced())
                .forEach(material -> addPart(bolts, "bolt", material.name()));
        add(GTGadgets.MATCH, "", new ShapedRecipe("P", "S").with('P', anyOf("dustSmall", PHOSPHORUS)).with('S', bolts), 1);
        add(GTGadgets.MATCH, "_from_dust", new ShapedRecipe(" S ", "SPS", " S ").with('P', anyOf("dust", PHOSPHORUS)).with('S', bolts), 4);
        add(GTGadgets.EMPTY_PLASTIC_LIGHTER, "", new ShapedRecipe("IF", "dP", "xP").with('I', part("screw", "AnyIronOrSteel")).with('F', item(Items.FLINT))
                .with('P', anyOf("plateCurved", PLASTICS)), 1);
        addFireStarter(5014, DRY_GRASS);
        addFireStarter(5015, DRY_BARK);
    }

    private void addFireStarter(int id, int tinder) {
        for (Item dry : OldItems.find(FOOD, tinder)) {
            GTGadgets.Entry starter = GTGadgets.smallThings().get(id);
            // The only ones that work mirrored.
            ShapedRecipe.add(files, starter.item().getId(), new ShapedRecipe("S ", "GS").with('S', part("stick", "AnyWood")).with('G', item(dry)).makes(starter.item().getId(), 1));
        }
    }

    private void addRobotTips() {
        addRobotTip(0, MOTOR, part("toolHeadWrench", "Chromium"), " X ");
        addRobotTip(1, MOTOR, part("toolHeadScrewdriver", "StainlessSteel"), " X ");
        addRobotTip(2, MOTOR, part("toolHeadBuzzSaw", "CobaltBrass"), "DXd");
        addRobotTip(3, PISTON, part("toolHeadHammer", "TungstenCarbide"), " X ");
        addRobotTip(4, MOTOR, part("plate", "StainlessSteel"), "XfX");
        addRobotTip(5, PISTON, part("toolHeadChisel", "Tungstensteel"), " X ");
        addRobotTip(6, PISTON, part("toolHeadHammer", "AnyRubber"), " X ");
        addRobotTip(7, PISTON, part("toolHeadSword", "Bronze"), " X ");
        addRobotTip(8, MOTOR, part("stick", "AnyIronSteel"), "fX ");
        addRobotTip(9, CONVEYOR, part("dust", "AnyDiamond"), " X ");
    }

    private void addRobotTip(int number, int engine, JsonElement head, String lastRow) {
        ShapedRecipe recipe = new ShapedRecipe("wPh", "CMC", lastRow).with('P', part("plateCurved", "SteelGalvanized"))
                .with('C', ShapedRecipe.tag(CircuitTags.atLeast(3))).with('M', technological(engine)).with('X', head);
        if (lastRow.startsWith("D")) recipe.with('D', part("dust", "AnyDiamond"));
        add(GTGadgets.smallThings().get(FIRST_ROBOT_TIP + number), "", recipe, 1);
    }

    private void addRemote() {
        add(GTGadgets.smallThings().get(9000), "", new ShapedRecipe("TPE", "BCd", "xPT").with('T', part("screw", "Chromium")).with('P', part("plate", "Chromium"))
                .with('E', technological(EMITTER_EV)).with('B', ShapedRecipe.tag(ItemTags.BUTTONS.location())).with('C', ShapedRecipe.tag(CircuitTags.atLeast(4))), 1);
    }

    private void addCompasses() {
        ResourceLocation north = id(GTGadgets.compass(CompassItem.Target.NORTH));
        ShapedRecipe.add(files, north, ShapedRecipe.shapeless(north, 1, item(Items.COMPASS)));
        JsonArray all = new JsonArray();
        for (CompassItem.Target target : CompassItem.Target.values()) all.add(item(GTGadgets.compass(target)));
        ShapedRecipe.add(files, GregTech.id("compass"), ShapedRecipe.shapeless(id(Items.COMPASS), 1, all));
    }

    // Ingredients

    private void add(ItemLike result, String suffix, ShapedRecipe recipe, int count) {
        ShapedRecipe.add(files, id(result.asItem()).withSuffix(suffix), recipe.makesExactly(id(result.asItem()), count));
    }

    private void addToTag(ResourceLocation tag, ItemLike item) {
        JsonArray entries = new JsonArray();
        entries.add(id(item.asItem()).toString());
        TagFiles.add(files, "tags/item/", tag, entries);
    }

    private static JsonArray anyOf(String form, List<String> materials) {
        JsonArray parts = new JsonArray();
        materials.forEach(material -> addPart(parts, form, material));
        return parts;
    }

    private static void addPart(JsonArray parts, String form, String material) {
        ShapedRecipe.materialItem(form(form), MaterialCatalog.get().material(material)).ifPresent(parts::add);
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(form(form), material));
    }

    private static JsonObject technological(int id) {
        return item(OldItems.find(OldItems.TECHNOLOGICAL, id).iterator().next());
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(id(item));
    }

    private static ResourceLocation id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    private static MaterialForm form(String name) {
        return MaterialCatalog.get().form(name);
    }
}
