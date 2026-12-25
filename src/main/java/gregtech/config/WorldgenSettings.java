package gregtech.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.ReferenceDataLoader;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The original's {@code WorldGenerationNew.cfg}, together with the large veins of its second world generation file, with the same
 * categories and keys. Every generator that can run in the overworld, the nether or the end is listed with the numbers it has. They are
 * read once at startup, before the first chunk.
 *
 * <p>The settings are applied to the export of the original's world generation as it is read, so whatever reads it sees the changed
 * numbers. With the defaults the export stays exactly as it is.
 */
public final class WorldgenSettings {
    static final String FILE = "gregtech-worldgen.toml";

    /** The lists of the original that this mod generates from, by the dimension name the original uses in its settings. */
    static final Map<String, Set<String>> DIMENSION_LISTS = Map.of(
            "Overworld", Set.of("GEN_GT", "GEN_OVERWORLD", "ORE_OVERWORLD"),
            "Nether", Set.of("GEN_NETHER", "ORE_NETHER"),
            "The_End", Set.of("GEN_END", "ORE_END"));
    private static final Set<String> USED_LISTS = Set.of("GEN_GT", "GEN_OVERWORLD", "ORE_OVERWORLD", "GEN_NETHER", "ORE_NETHER", "GEN_END",
            "ORE_END");

    static final String SMALL_ORE = "gregapi.worldgen.WorldgenOresSmall";
    static final String VEIN = "gregapi.worldgen.WorldgenOresLarge";
    static final String BEDROCK_ORE = "gregapi.worldgen.WorldgenOresBedrock";
    static final String SPRING = "gregtech.worldgen.WorldgenFluidSpring";
    static final String COLTAN = "gregtech.worldgen.overworld.WorldgenColtan";
    static final String STONE_LAYERS = "gregtech.worldgen.WorldgenStoneLayers";
    /** Trees and dead logs, whose features are made at startup. The original's amount is always one, and so it is not offered. */
    private static final String TREES = "gregtech.worldgen.tree.";
    /** Generators this mod does not have, or not from the export: dungeons, the centre of the world, blobs of rock. */
    private static final Set<String> NOT_OFFERED = Set.of("gregapi.worldgen.dungeon.WorldgenDungeonGT", "gregapi.worldgen.WorldgenStone",
            "gregapi.worldgen.WorldgenOresVanilla", "gregtech.worldgen.center.WorldgenCenterBiomes", "gregtech.worldgen.center.WorldgenStreets",
            "gregtech.worldgen.center.WorldgenNexus", "gregtech.worldgen.center.WorldgenBeacon", "gregtech.worldgen.center.WorldgenTesting");
    private static final Set<String> ON_SURFACE = Set.of("gregtech.worldgen.WorldgenRocks", "gregtech.worldgen.WorldgenSticks",
            "gregtech.worldgen.WorldgenGlowtus", "gregtech.worldgen.WorldgenBushes");

    private static WorldgenSettings instance;

    private final SettingsFile file = new SettingsFile();
    private final Map<String, Setting<?>> settings = new HashMap<>();
    private final JsonObject original;

    final Setting<Boolean> infiniteOil;
    final Setting<Boolean> infiniteGas;
    final Setting<Integer> customSmallOres;
    final Setting<Integer> customBedrockOres;
    final Setting<Integer> customVeins;

    private final Slots slots;

    private WorldgenSettings(JsonObject original, Slots slots) {
        this.original = original;
        this.slots = slots;
        file.section("general", "World generation as a whole. Changes apply to chunks that are generated after the next start.");
        infiniteOil = file.bool("general", "GenerateInfiniteOilSources", true,
                "Whether lakes of oil on the bedrock get springs that fill them up again. Without, they are only lakes.");
        infiniteGas = file.bool("general", "GenerateInfiniteGasSources", true,
                "Whether lakes of natural gas on the bedrock get springs that fill them up again. Without, they are only lakes.");
        customSmallOres = file.integer("general", "AmountOfCustomSmallOreSlots", 0, 0, 100,
                "How many small ores of your own to offer below, as worldgenerator.ore.small.custom00 and so on.",
                "Each one is off until you turn it on and choose its ore. Needs a restart to show up.");
        customBedrockOres = file.integer("general", "AmountOfCustomBedrockOreSlots", 0, 0, 100,
                "How many ores in the bedrock of your own to offer below, as worldgenerator.ore.bedrock.custom00 and so on.");
        customVeins = file.integer("general", "AmountOfCustomLargeVeinSlots", 0, 0, 100,
                "How many large veins of your own to offer below, as worldgenerator.ore.large.custom00 and so on.");

        file.section("worldgenerator", "Everything that generates, one section each. 'Enabled' turns it off or on everywhere,",
                "'dim' in single dimensions. Heights count from the bottom of the original's world, which is y 0 here.");
        Set<String> seen = new HashSet<>();
        for (JsonElement element : withCustomSlots(original, slots)) defineGenerator(element.getAsJsonObject(), seen);

        file.section("stonelayers", "The ores inside each layer of rock: false leaves one out of that rock.");
        for (JsonElement layer : original.getAsJsonArray("layers")) {
            String rock = string(layer, "material");
            for (JsonElement ore : layer.getAsJsonObject().getAsJsonArray("ores")) {
                define("stonelayers." + rock, string(ore, "material"), category -> file.bool(category, string(ore, "material"), true));
            }
        }
        file.section("doublelayers", "The ores where one rock lies on another: false leaves one out of that border.");
        for (JsonElement border : original.getAsJsonArray("borders")) {
            String category = "doublelayers." + string(border, "top") + "." + string(border, "bottom");
            for (JsonElement ore : border.getAsJsonObject().getAsJsonArray("ores")) {
                define(category, string(ore, "material"), c -> file.bool(c, string(ore, "material"), true));
            }
        }
        file.section("ore.random_small_gem_ores", "Small gem ores that turn up at the border of any two layers of rock.");
        for (JsonElement gem : original.getAsJsonArray("randomSmallGems")) {
            define("ore.random_small_gem_ores", gem.getAsString(), c -> file.bool(c, gem.getAsString(), true));
        }
    }

    /** The settings, read from the export when first needed. */
    public static synchronized WorldgenSettings get() {
        if (instance == null) {
            instance = new WorldgenSettings(ReferenceDataLoader.read("worldgen.json", new TypeToken<JsonObject>() {}),
                    Slots.read(FILE));
        }
        return instance;
    }

    /** A separate copy that no file belongs to, with room for some custom ores. For tests. */
    static WorldgenSettings detached(Slots slots) {
        WorldgenSettings settings = new WorldgenSettings(ReferenceDataLoader.read("worldgen.json", new TypeToken<JsonObject>() {}), slots);
        settings.file.spec();
        return settings;
    }

    /** The export as it is, without any setting. */
    JsonObject original() {
        return original.deepCopy();
    }

    ModConfigSpec spec() {
        return file.spec();
    }

    /** One of the settings by its original category and key, or null if there is no such one. Tests change values through it. */
    public Setting<?> setting(String category, String key) {
        return settings.get(category + "." + key);
    }

    @SuppressWarnings("unchecked")
    public Setting<Boolean> flag(String category, String key) {
        return (Setting<Boolean>) require(category, key);
    }

    @SuppressWarnings("unchecked")
    public Setting<Integer> number(String category, String key) {
        return (Setting<Integer>) require(category, key);
    }

    @SuppressWarnings("unchecked")
    public Setting<String> name(String category, String key) {
        return (Setting<String>) require(category, key);
    }

    public Setting<Boolean> infiniteOil() {
        return infiniteOil;
    }

    public Setting<Boolean> infiniteGas() {
        return infiniteGas;
    }

    /** Whether the overworld has layers of rock. Without, it has the large veins and small gem ores of the original instead. */
    public boolean stoneLayers() {
        return flag("worldgenerator.stonelayers", "Enabled").get();
    }

    /** Whether a tree or dead log of the original grows in new chunks of the overworld. */
    public boolean generates(String generator) {
        Setting<?> dimension = settings.get("worldgenerator." + generator + ".dim.Overworld");
        return flag("worldgenerator." + generator, "Enabled").get() && (dimension == null || (Boolean) dimension.get());
    }

    /** One in so many chunks tries to grow a tree or dead log of the original. */
    public int rarity(String generator) {
        return Math.max(1, number("worldgenerator." + generator, "Probability").get());
    }

    /** The export of the original's world generation with all settings applied. A copy each time. */
    public JsonObject apply() {
        JsonObject result = original.deepCopy();
        JsonArray generators = new JsonArray();
        Set<String> seen = new HashSet<>();
        for (JsonElement element : withCustomSlots(result, slots)) {
            JsonObject generator = element.getAsJsonObject();
            applyToGenerator(generator, seen);
            generators.add(generator);
        }
        result.add("generators", generators);
        for (JsonElement layer : result.getAsJsonArray("layers")) {
            String category = "stonelayers." + string(layer, "material");
            filter(layer.getAsJsonObject().getAsJsonArray("ores"), ore -> enabled(category, string(ore, "material")));
        }
        for (JsonElement border : result.getAsJsonArray("borders")) {
            String category = "doublelayers." + string(border, "top") + "." + string(border, "bottom");
            filter(border.getAsJsonObject().getAsJsonArray("ores"), ore -> enabled(category, string(ore, "material")));
        }
        filter(result.getAsJsonArray("randomSmallGems"), gem -> enabled("ore.random_small_gem_ores", gem.getAsString()));
        return result;
    }

    // Generators

    private void defineGenerator(JsonObject generator, Set<String> seen) {
        if (!usedHere(generator)) return;
        String category = category(generator, seen);
        String className = string(generator, "class");
        boolean custom = string(generator, "name").contains(".custom");
        define(category, "Enabled", c -> file.bool(c, "Enabled", generator.get("enabled").getAsBoolean()));
        for (String dimension : DIMENSION_LISTS.keySet().stream().sorted().toList()) {
            if (generator.getAsJsonArray("lists").asList().stream().map(JsonElement::getAsString).anyMatch(DIMENSION_LISTS.get(dimension)::contains)
                    && !custom) {
                define(category + ".dim", dimension, c -> file.bool(c, dimension, true));
            }
        }
        switch (className) {
            case SMALL_ORE -> {
                number(category, "MinHeight", generator, "minY", -1000, 1000);
                number(category, "MaxHeight", generator, "maxY", -1000, 1000);
                number(category, "Amount", generator, "amount", 0, 1000);
                text(category, "Ore", generator, "material");
            }
            case VEIN -> {
                number(category, "MinHeight", generator, "minY", 0, 1000);
                number(category, "MaxHeight", generator, "maxY", 0, 1000);
                number(category, "RandomWeight", generator, "weight", 0, 100000);
                number(category, "Density", generator, "density", 0, 1000);
                number(category, "DistanceFromSpawn", generator, "distance", 0, 100000000);
                number(category, "Size", generator, "size", 0, 1000);
                flag(category, "IndicatorRocks", generator, "indicatorRocks");
                text(category, "OreTop", generator, "top");
                text(category, "OreBottom", generator, "bottom");
                text(category, "OreBetween", generator, "between");
                text(category, "OreSpread", generator, "spread");
            }
            case BEDROCK_ORE -> {
                number(category, "Probability", generator, "probability", 0, Integer.MAX_VALUE);
                text(category, "Ore", generator, "material");
                flag(category, "IndicatorRocks", generator, "indicatorRocks");
                flag(category, "IndicatorFlowers", generator, "indicatorFlowers");
            }
            case SPRING -> number(category, "Probability", generator, "probability", 0, Integer.MAX_VALUE);
            case COLTAN -> {
                number(category, "MinHeight", generator, "minY", -1000, 1000);
                number(category, "MaxHeight", generator, "maxY", -1000, 1000);
                number(category, "Amount", generator, "amount", 0, 1000);
                number(category, "Range", generator, "range", 0, 100000);
            }
            default -> {
                if (ON_SURFACE.contains(className)) number(category, "Amount", generator, "amount", 0, 1000);
                if (ON_SURFACE.contains(className) || className.startsWith(TREES)) {
                    number(category, "Probability", generator, "probability", 0, Integer.MAX_VALUE);
                }
            }
        }
    }

    private void applyToGenerator(JsonObject generator, Set<String> seen) {
        if (!usedHere(generator)) return;
        String category = category(generator, seen);
        boolean enabled = flag(category, "Enabled").get();
        JsonArray lists = new JsonArray();
        for (JsonElement list : generator.getAsJsonArray("lists")) {
            boolean allowed = DIMENSION_LISTS.entrySet().stream().filter(dimension -> dimension.getValue().contains(list.getAsString()))
                    .map(dimension -> settings.get(category + ".dim." + dimension.getKey()))
                    .allMatch(setting -> setting == null || (Boolean) setting.get());
            if (allowed) lists.add(list);
        }
        generator.add("lists", lists);
        switch (string(generator, "class")) {
            case SMALL_ORE -> {
                int minY = number(category, "MinHeight").get();
                generator.addProperty("minY", minY);
                generator.addProperty("maxY", Math.max(minY + 1, number(category, "MaxHeight").get()));
                generator.addProperty("amount", Math.max(1, number(category, "Amount").get()));
                enabled &= setMaterial(generator, "material", name(category, "Ore").get());
            }
            case VEIN -> {
                int minY = Math.max(0, number(category, "MinHeight").get());
                generator.addProperty("minY", minY);
                generator.addProperty("maxY", Math.max(minY + 5, number(category, "MaxHeight").get()));
                generator.addProperty("weight", Math.max(1, number(category, "RandomWeight").get()));
                generator.addProperty("density", Math.max(1, number(category, "Density").get()));
                generator.addProperty("distance", Math.max(0, number(category, "DistanceFromSpawn").get()));
                generator.addProperty("size", Math.max(1, number(category, "Size").get()));
                generator.addProperty("indicatorRocks", flag(category, "IndicatorRocks").get());
                for (String[] ore : new String[][] {{"top", "OreTop"}, {"bottom", "OreBottom"}, {"between", "OreBetween"}, {"spread", "OreSpread"}}) {
                    enabled &= setMaterial(generator, ore[0], name(category, ore[1]).get());
                }
            }
            case BEDROCK_ORE -> {
                generator.addProperty("probability", Math.max(1, number(category, "Probability").get()));
                enabled &= setMaterial(generator, "material", name(category, "Ore").get());
                generator.addProperty("indicatorRocks", flag(category, "IndicatorRocks").get());
                generator.addProperty("indicatorFlowers", flag(category, "IndicatorFlowers").get());
            }
            case SPRING -> {
                generator.addProperty("probability", Math.max(1, number(category, "Probability").get()));
                String name = string(generator, "name");
                if (name.contains(".fluid.oil.") && !infiniteOil.get() || name.contains(".fluid.gas.") && !infiniteGas.get()) {
                    generator.addProperty("noSpring", true);
                }
            }
            case COLTAN -> {
                int minY = number(category, "MinHeight").get();
                generator.addProperty("minY", minY);
                generator.addProperty("maxY", Math.max(minY + 1, number(category, "MaxHeight").get()));
                generator.addProperty("amount", Math.max(1, number(category, "Amount").get()));
                generator.addProperty("range", Math.max(16, number(category, "Range").get()));
            }
            default -> {
                String className = string(generator, "class");
                if (ON_SURFACE.contains(className)) generator.addProperty("amount", Math.max(1, number(category, "Amount").get()));
                if (ON_SURFACE.contains(className) || className.startsWith(TREES)) {
                    generator.addProperty("probability", Math.max(1, number(category, "Probability").get()));
                }
            }
        }
        generator.addProperty("enabled", enabled);
    }

    /**
     * The original names one of its ores in the bedrock twice. It tells them apart because its keys carry their default, which differs
     * for the ore. Here the second one gets its ore added to the name of its section.
     */
    private static String category(JsonObject generator, Set<String> seen) {
        String name = string(generator, "name");
        return "worldgenerator." + (seen.add(name) ? name : name + "_" + stringOrEmpty(generator, "material"));
    }

    /** Unknown materials turn a generator off, as the original's empty material generated nothing. */
    private static boolean setMaterial(JsonObject generator, String field, String material) {
        if (material.isBlank()) return false;
        if (material.equals(stringOrEmpty(generator, field))) return true;
        if (!hasOres(material)) {
            GregTech.LOGGER.warn("World generator {} has an unknown material {} and stays off", string(generator, "name"), material);
            return false;
        }
        generator.addProperty(field, material);
        return true;
    }

    private static boolean hasOres(String material) {
        return MaterialCatalog.get().form("oreSmall").blockMaterials().contains(material);
    }

    /** The generators of the export, and the empty slots for custom ones where the original adds them. */
    private static List<JsonElement> withCustomSlots(JsonObject worldgen, Slots slots) {
        List<JsonElement> result = new ArrayList<>();
        JsonArray generators = worldgen.getAsJsonArray("generators");
        int lastBedrock = lastOf(generators, BEDROCK_ORE);
        int lastSmall = lastOf(generators, SMALL_ORE);
        int lastVein = lastOf(generators, VEIN);
        for (int i = 0; i < generators.size(); i++) {
            result.add(generators.get(i));
            if (i == lastBedrock) {
                for (int slot = 0; slot < slots.bedrock(); slot++) {
                    result.add(custom("ore.bedrock.custom", slot, BEDROCK_ORE, values("probability", 100000, "indicatorRocks", true,
                            "indicatorFlowers", true, "flower", "gregtech:gt.block.flower.a", "flowerMeta", 7)));
                }
            }
            if (i == lastSmall) {
                for (int slot = 0; slot < slots.small(); slot++) {
                    result.add(custom("ore.small.custom", slot, SMALL_ORE, values("minY", 0, "maxY", 1, "amount", 1)));
                }
            }
            if (i == lastVein) {
                for (int slot = 0; slot < slots.veins(); slot++) {
                    result.add(custom("ore.large.custom", slot, VEIN, values("minY", 0, "maxY", 5, "weight", 1, "density", 1,
                            "distance", 0, "size", 1, "indicatorRocks", true, "top", "", "bottom", "", "between", "", "spread", "")));
                }
            }
        }
        return result;
    }

    private static JsonObject custom(String prefix, int slot, String className, Map<String, Object> values) {
        JsonObject generator = new JsonObject();
        generator.addProperty("name", prefix + (slot < 10 ? "0" : "") + slot);
        generator.addProperty("class", className);
        generator.addProperty("enabled", false);
        JsonArray lists = new JsonArray();
        for (String name : USED_LISTS) lists.add(name);
        generator.add("lists", lists);
        if (className.equals(SMALL_ORE) || className.equals(BEDROCK_ORE)) generator.addProperty("material", "");
        values.forEach((key, value) -> generator.add(key, value instanceof Boolean flag ? new JsonPrimitive(flag)
                : value instanceof Number number ? new JsonPrimitive(number) : new JsonPrimitive(value.toString())));
        return generator;
    }

    private static Map<String, Object> values(Object... keysAndValues) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) values.put((String) keysAndValues[i], keysAndValues[i + 1]);
        return values;
    }

    private static int lastOf(JsonArray generators, String className) {
        int last = -1;
        for (int i = 0; i < generators.size(); i++) if (string(generators.get(i), "class").equals(className)) last = i;
        return last;
    }

    private static boolean usedHere(JsonObject generator) {
        if (NOT_OFFERED.contains(string(generator, "class"))) return false;
        return generator.getAsJsonArray("lists").asList().stream().map(JsonElement::getAsString).anyMatch(USED_LISTS::contains);
    }

    // Defining and reading

    private void number(String category, String key, JsonObject generator, String field, int min, int max) {
        int value = generator.has(field) ? generator.get(field).getAsInt() : 0;
        define(category, key, c -> file.integer(c, key, Math.max(min, Math.min(max, value)), min, max));
    }

    private void flag(String category, String key, JsonObject generator, String field) {
        define(category, key, c -> file.bool(c, key, generator.has(field) && generator.get(field).getAsBoolean()));
    }

    private void text(String category, String key, JsonObject generator, String field) {
        define(category, key, c -> file.text(c, key, stringOrEmpty(generator, field)));
    }

    private void define(String category, String key, Function<String, Setting<?>> definition) {
        String name = category + "." + key;
        if (!settings.containsKey(name)) settings.put(name, definition.apply(category));
    }

    private boolean enabled(String category, String key) {
        Setting<?> setting = settings.get(category + "." + key);
        return setting == null || (Boolean) setting.get();
    }

    private Setting<?> require(String category, String key) {
        Setting<?> setting = settings.get(category + "." + key);
        if (setting == null) throw new IllegalArgumentException("There is no world generation setting " + category + "." + key);
        return setting;
    }

    private static void filter(JsonArray array, java.util.function.Predicate<JsonElement> keep) {
        List<JsonElement> kept = new ArrayList<>();
        for (JsonElement element : array) if (keep.test(element)) kept.add(element);
        while (!array.isEmpty()) array.remove(0);
        kept.forEach(array::add);
    }

    private static String string(JsonElement object, String field) {
        return object.getAsJsonObject().get(field).getAsString();
    }

    private static String stringOrEmpty(JsonElement object, String field) {
        JsonElement value = object.getAsJsonObject().get(field);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    /** How many custom slots the file asks for, which has to be known before the file can be described. */
    record Slots(int small, int bedrock, int veins) {
        static Slots read(String fileName) {
            Map<String, Integer> values = new LinkedHashMap<>(RawSettings.integers(fileName, List.of("general.AmountOfCustomSmallOreSlots",
                    "general.AmountOfCustomBedrockOreSlots", "general.AmountOfCustomLargeVeinSlots")));
            return new Slots(values.getOrDefault("general.AmountOfCustomSmallOreSlots", 0),
                    values.getOrDefault("general.AmountOfCustomBedrockOreSlots", 0), values.getOrDefault("general.AmountOfCustomLargeVeinSlots", 0));
        }
    }
}
