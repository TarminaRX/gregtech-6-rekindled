package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.logistics.LogisticsCovers;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTExtenders;
import gregtech.registry.GTLogistics;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Creates the recipes of everything for logistics, and of extenders, bridges and filters. None of the patterns works mirrored. */
final class LogisticsCrafting {
    private static final String STEEL = "AnyIronSteel";
    private static final String GALVANIZED = "SteelGalvanized";
    private static final String STAINLESS = "StainlessSteel";

    /** What the original calls "AnyPlastic" and "AnyEmerald". No tags exist for these forms of them. */
    private static final List<String> PLASTICS = List.of("Plastic", "HardPlastic", "Bakelite", "PVC", "Teflon");
    private static final List<String> EMERALDS = List.of("Emerald", "Aquamarine", "Morganite", "Emeradic", "Heliodor", "Goshenite", "Bixbite", "Maxixe");

    private static final int BLANK_COVER = 1000;
    private static final int ITEM_FILTER_COVER = 1023;
    private static final int FLUID_FILTER_COVER = 1024;
    private static final int STORAGE_BUS = 1098;
    private static final int WEAKEST_FIELD_GENERATOR = 12100;
    private static final int EMERALD_PROCESSOR = 30503;
    private static final int LASER_WIRE = 24900;
    private static final int TUNGSTEN_DRUM = 32718;
    /** Both are item pipes. Without them, the blocks that need them have no recipe. */
    private static final int ELECTRUM_PIPE = 25102;
    private static final int PLATINUM_PIPE = 25202;
    /** A redstone wire. */
    private static final int LUMIUM_WIRE = 27500;

    /** Where the tool lies tells what comes out. The order is that of the lists in {@link LogisticsCovers}. */
    private static final List<String[]> DISPLAY_PATTERNS = List.of(rows("dL ", " Q ", " C "), rows(" Ld", " Q ", " C "),
            rows(" L ", " Q ", "dC "), rows(" L ", " Q ", " Cd"));
    private static final List<String> BUS_TOOLS = List.of("  w", " w ", "w  ", "  r", " r ", "r  ", "  d", " d ", "d  ", "   ");

    private LogisticsCrafting() {}

    private static String[] rows(String... rows) {
        return rows;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        addDisplays(files);
        addBuses(files);
        find(OldItems.MACHINES, LASER_WIRE).ifPresent(laserWire -> add(files, GTLogistics.WIRE.getId(), new ShapedRecipe("PEP", "dFx", "POP")
                .with('F', laserWire).with('O', part("wireFine", "OsmiumElemental")).with('P', anyOf("foil", PLASTICS)).with('E', anyOf("gem", EMERALDS))));
        add(files, GTLogistics.DRUM.getId(), new ShapedRecipe("TQT", "wFd", "TMT").with('M', machine(TUNGSTEN_DRUM)).with('T', part("screw", "AnyTungsten"))
                .with('Q', technological(STORAGE_BUS)).with('F', technological(WEAKEST_FIELD_GENERATOR)));
        addExtenders(files);
    }

    private static void addDisplays(Map<ResourceLocation, String> files) {
        Optional<JsonObject> lumiumWire = find(OldItems.MACHINES, LUMIUM_WIRE);
        for (int i = 0; lumiumWire.isPresent() && i < DISPLAY_PATTERNS.size(); i++) {
            add(files, cover(LogisticsCovers.DISPLAYS, i), new ShapedRecipe(DISPLAY_PATTERNS.get(i)).with('Q', technological(BLANK_COVER))
                    .with('C', ShapedRecipe.tag(CircuitTags.atLeast(2))).with('L', lumiumWire.get()));
        }
        addCycle(files, LogisticsCovers.DISPLAYS);
    }

    private static void addBuses(Map<ResourceLocation, String> files) {
        for (int i = 0; i < BUS_TOOLS.size(); i++) {
            add(files, cover(LogisticsCovers.BUSES, i), new ShapedRecipe(BUS_TOOLS.get(i), "WQW", "CPC").with('Q', technological(BLANK_COVER))
                    .with('P', technological(EMERALD_PROCESSOR)).with('C', ShapedRecipe.tag(CircuitTags.atLeast(4))).with('W', part("wireFine", "OsmiumElemental")));
        }
        addCycle(files, LogisticsCovers.BUSES);
    }

    /** Each one can be turned into the next. */
    private static void addCycle(Map<ResourceLocation, String> files, List<LogisticsCovers.Entry> covers) {
        for (int i = 0; i < covers.size(); i++) {
            ResourceLocation made = cover(covers, (i + 1) % covers.size());
            ShapedRecipe.add(files, made.withSuffix("_from_other"), ShapedRecipe.shapeless(made, 1, ShapedRecipe.item(cover(covers, i))));
        }
    }

    private static ResourceLocation cover(List<LogisticsCovers.Entry> covers, int index) {
        return GTLogistics.covers().get(covers.get(index)).getId();
    }

    // Extenders

    private static void addExtenders(Map<ResourceLocation, String> files) {
        addExtender(files, 30000, "casingMachine", STEEL, " hY", " M ", "Yw ");
        addExtender(files, 30001, "casingMachine", STEEL, "Xh ", " M ", " wX");
        addExtender(files, 30002, "casingMachineDouble", STEEL, "XhY", " M ", "YwX");
        addUniversal(files, 30255, "XRY", "CMG", "YSX");
        addFilter(files, 30256, "casingMachine", " hY", "ZMZ", "Yw ");
        addFilter(files, 30257, "casingMachine", "Xh ", "FMF", " wX");
        addFilter(files, 30258, "casingMachineDouble", "XhY", "ZMF", "YwX");
        addFilter(files, 30259, "casingMachineDouble", "XZY", "hMw", "YZX");
        addExtender(files, 30500, "casingMachine", STEEL, "hY ", " M ", " Yw");
        addExtender(files, 30501, "casingMachine", STEEL, "h  ", "XMX", "  w");
        addExtender(files, 30502, "casingMachineDouble", STEEL, "hY ", "XMX", " Yw");
        addUniversal(files, 30755, "SYR", "XMX", "CYG");
    }

    /** The letter X is a pipe of the block's own metal, and Y one of electrum. */
    private static void addExtender(Map<ResourceLocation, String> files, int number, String casing, String metal, String... pattern) {
        String letters = String.join("", pattern);
        Optional<JsonObject> electrumPipe = find(OldItems.MACHINES, ELECTRUM_PIPE);
        if (letters.contains("Y") && electrumPipe.isEmpty()) return;
        ShapedRecipe recipe = new ShapedRecipe(pattern).with('M', part(casing, metal));
        if (letters.contains("X")) recipe.with('X', part("pipeMedium", metal));
        if (letters.contains("Y")) recipe.with('Y', electrumPipe.orElseThrow());
        if (letters.contains("Z")) recipe.with('Z', technological(ITEM_FILTER_COVER));
        if (letters.contains("F")) recipe.with('F', technological(FLUID_FILTER_COVER));
        add(files, GTExtenders.all().get(number).getId(), recipe);
    }

    /** A filter alone in the grid forgets what it was set to. */
    private static void addFilter(Map<ResourceLocation, String> files, int number, String casing, String... pattern) {
        addExtender(files, number, casing, GALVANIZED, pattern);
        ResourceLocation id = GTExtenders.all().get(number).getId();
        ShapedRecipe.add(files, id.withSuffix("_reset"), ShapedRecipe.shapeless(id, 1, ShapedRecipe.item(id)));
    }

    private static void addUniversal(Map<ResourceLocation, String> files, int number, String... pattern) {
        find(OldItems.MACHINES, PLATINUM_PIPE).ifPresent(platinumPipe -> add(files, GTExtenders.all().get(number).getId(), new ShapedRecipe(pattern)
                .with('M', part("casingMachineQuadruple", STAINLESS)).with('X', part("pipeMedium", STAINLESS)).with('Y', platinumPipe).with('S', part("spring", STAINLESS))
                .with('G', part("gearGt", STAINLESS)).with('R', part("rotor", STAINLESS)).with('C', ShapedRecipe.tag(CircuitTags.atLeast(3)))));
    }

    // Ingredients

    private static void add(Map<ResourceLocation, String> files, ResourceLocation id, ShapedRecipe recipe) {
        ShapedRecipe.add(files, id, recipe.makesExactly(id, 1));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static JsonArray anyOf(String form, List<String> materials) {
        JsonArray items = new JsonArray();
        MaterialCatalog catalog = MaterialCatalog.get();
        for (String material : materials) ShapedRecipe.materialItem(catalog.form(form), catalog.material(material)).ifPresent(items::add);
        return items;
    }

    private static JsonObject technological(int number) {
        return find(OldItems.TECHNOLOGICAL, number).orElseThrow();
    }

    private static JsonObject machine(int number) {
        return find(OldItems.MACHINES, number).orElseThrow();
    }

    private static Optional<JsonObject> find(String oldName, int number) {
        return OldItems.find(oldName, number).stream().findFirst().map((Item item) -> ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item)));
    }
}
