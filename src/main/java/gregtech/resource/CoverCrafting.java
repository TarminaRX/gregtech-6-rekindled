package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTechnology;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.Tags;

import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Creates the recipes of covers. None of their patterns works mirrored. */
final class CoverCrafting {
    private static final String IRON = MaterialGroup.IRON_OR_STEEL.originalName();
    private static final String COPPER = MaterialGroup.COPPER.originalName();
    private static final int BLANK = 1000;
    private static final int ITEM_FILTER = 1023;
    private static final int FLUID_FILTER = 1024;
    private static final int CONDUCTOR_IN = 1029;
    private static final int CONDUCTOR_OUT = 1030;
    private static final int ITEM_RETRIEVER = 1031;
    private static final int PRESSURE_VALVE = 2000;
    private static final int LV_PISTON = 12061;
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";

    private CoverCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        add(files, BLANK, new ShapedRecipe("Sh", "Pd").with('P', part("plate", "Aluminium")).with('S', part("screw", "Aluminium")));
        add(files, 1001, onBlank("C", "Q").with('C', ShapedRecipe.tag(Tags.Items.PLAYER_WORKSTATIONS_CRAFTING_TABLES.location())));
        add(files, 1002, onBlank("WWL", "CQT").with('W', part("wireGt01", "Lumium")).with('L', vanilla("lever")).with('C', circuitOf(1)).with('T', part("cableGt01", "Tin")));
        add(files, 1003, circuit(1, "Tin").with('B', vanilla("lever")));
        add(files, 1004, onBlank("CLW", "TQT").with('C', circuitOf(1)).with('L', part("wireGt01", "Lumium")).with('W', part("wireGt01", "Tin")).with('T', part("cableGt01", "Tin")));
        add(files, 1005, circuit(1, "Tin").with('B', vanilla("redstone_torch")));
        add(files, 1006, circuit(2, COPPER).with('B', vanilla("lever")));
        JsonObject buttons = ShapedRecipe.tag(ItemTags.BUTTONS.location());
        add(files, 1007, selector().with('B', vanilla("comparator")));
        add(files, 1008, selector().with('B', buttons));
        // The better the circuit, the more often it tries. A tool says which one is wanted.
        add(files, 1009, reboot(5, "RWd", "CQ "));
        add(files, 1010, reboot(4, "RW ", "CQd"));
        add(files, 1011, reboot(3, "RW ", "CQ ", "  d"));
        add(files, 1012, reboot(2, "RW", "CQ", " d"));
        add(files, 1013, reboot(1, "RW", "CQ", "d "));
        add(files, 1014, sensor(part("wireGt01", "Tin"), part("wireGt01", "Tin")));
        add(files, 1015, sensor(vanilla("comparator"), vanilla("comparator")));
        add(files, 1016, sensor(vanilla("repeater"), vanilla("repeater")));
        add(files, 1017, sensor(vanilla("comparator"), vanilla("repeater")));
        add(files, 1018, sensor(part("gearGtSmall", "Brass"), part("gearGtSmall", "Brass")));
        add(files, 1019, sensor(buttons, vanilla("redstone_torch")));
        add(files, 1020, new ShapedRecipe("RRR", "RwR", "RRR").with('R', part("stick", IRON)));
        add(files, 1021, onBlank("BQB", "WXW").with('W', part("cableGt01", "Tin")).with('B', ShapedRecipe.tag(ItemTags.BUTTONS.location()))
                .with('X', vanilla("comparator")));
        add(files, 1022, new ShapedRecipe("RRR", "RXR", "RRR").with('R', part("stick", IRON)).with('X', part("rotor", IRON)));
        add(files, ITEM_FILTER, onBlank(" Z ", "ZQZ", " Z ").with('Z', part("foil", "Zinc")));
        add(files, FLUID_FILTER, onBlank("Z Z", " Q ", "Z Z").with('Z', part("foil", "Zinc")));
        add(files, 1025, circuit(2, "Tin").with('B', vanilla("comparator")));
        add(files, 1026, onBlank("TwT", "PQP", "TdT").with('P', part("plate", "StainlessSteel")).with('T', part("screw", "StainlessSteel")));
        add(files, 1027, onBlank("BTB", "BQB", "BCB").with('B', buttons).with('T', selectorTags()).with('C', circuitOf(1)));
        glue().ifPresent(glue -> add(files, 1028, onBlank("G ", "YQ").with('G', glue).with('Y', ShapedRecipe.tag(Tags.Items.DYES_YELLOW.location()))));
        add(files, CONDUCTOR_IN, onBlank("W", "Q").with('W', part("wireGt01", "RedAlloy")));
        add(files, CONDUCTOR_OUT, onBlank("Q", "W").with('W', part("wireGt01", "RedAlloy")));
        add(files, ITEM_RETRIEVER, new ShapedRecipe("PRP", "CFC").with('P', part("plateCurved", "Electrum")).with('C', circuitOf(3))
                .with('R', ShapedRecipe.item(GTTechnology.get(LV_PISTON).getId())).with('F', ShapedRecipe.item(GTTechnology.get(ITEM_FILTER).getId())));
        // One conductor becomes the other.
        convert(files, CONDUCTOR_IN, CONDUCTOR_OUT);
        convert(files, CONDUCTOR_OUT, CONDUCTOR_IN);
        // Another way to reset them.
        for (int filter : new int[] {ITEM_FILTER, FLUID_FILTER, ITEM_RETRIEVER}) {
            ResourceLocation id = GTTechnology.get(filter).getId();
            ShapedRecipe.add(files, id.withSuffix("_reset"), ShapedRecipe.shapeless(id, 1, ShapedRecipe.item(id)));
        }
    }

    /** The only cover with a number of its own, far from the others. */
    static void addPressureValve(Map<ResourceLocation, String> files) {
        add(files, PRESSURE_VALVE, new ShapedRecipe("TCT", "wPd").with('T', part("screw", "Brass")).with('C', part("plateCurved", "Brass")).with('P', part("plate", "Brass")));
    }

    private static void convert(Map<ResourceLocation, String> files, int from, int to) {
        ResourceLocation id = GTTechnology.get(to).getId();
        ShapedRecipe.add(files, id.withSuffix("_from_other"), ShapedRecipe.shapeless(id, 1, ShapedRecipe.item(GTTechnology.get(from).getId())));
    }

    private static ShapedRecipe selector() {
        return onBlank(" C ", "WQT", " B ").with('C', circuitOf(1)).with('W', part("cableGt01", COPPER)).with('T', selectorTags());
    }

    private static ShapedRecipe reboot(int tier, String... pattern) {
        return onBlank(pattern).with('R', vanilla("repeater")).with('W', part("cableGt01", "Tin")).with('C', circuitOf(tier));
    }

    private static ShapedRecipe sensor(JsonObject left, JsonObject right) {
        return onBlank("WQW", "LCR").with('W', part("cableGt01", "Tin")).with('C', circuitOf(2)).with('L', left).with('R', right);
    }

    private static JsonObject circuitOf(int tier) {
        return ShapedRecipe.tag(CircuitTags.atLeast(tier));
    }

    private static JsonArray selectorTags() {
        JsonArray tags = new JsonArray();
        GTSelectorTags.all().forEach(tag -> tags.add(ShapedRecipe.item(tag.getId())));
        return tags;
    }

    /** What the original calls glue: bottles and cells of it. Empty as long as there are none. */
    private static Optional<JsonArray> glue() {
        JsonArray glue = new JsonArray();
        Stream.concat(IntStream.rangeClosed(20, 28).boxed().flatMap(kind -> OldItems.find(OldItems.SMALL_THINGS, 100 * kind + 15).stream()),
                        IntStream.of(2200, 2201, 2202, 32762, 32766).boxed().flatMap(bottle -> OldItems.find(BOTTLES, bottle).stream()))
                .distinct().forEach(item -> glue.add(ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item))));
        return glue.isEmpty() ? Optional.empty() : Optional.of(glue);
    }

    /** With a blank cover for the letter Q. */
    private static ShapedRecipe onBlank(String... pattern) {
        return new ShapedRecipe(pattern).with('Q', ShapedRecipe.item(GTTechnology.get(BLANK).getId()));
    }

    /** A cover with a circuit. Something for the letter B tells it apart from the others. */
    private static ShapedRecipe circuit(int tier, String cable) {
        return onBlank("BW", "CQ").with('C', ShapedRecipe.tag(CircuitTags.atLeast(tier))).with('W', part("cableGt01", cable));
    }

    private static JsonObject vanilla(String item) {
        return ShapedRecipe.item(ResourceLocation.withDefaultNamespace(item));
    }

    private static void add(Map<ResourceLocation, String> files, int number, ShapedRecipe recipe) {
        ResourceLocation cover = GTTechnology.get(number).getId();
        ShapedRecipe.add(files, cover, recipe.makesExactly(cover, 1));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
