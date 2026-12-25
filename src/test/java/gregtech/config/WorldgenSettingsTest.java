package gregtech.config;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.worldgen.WorldgenData;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Each kind of world generation setting with a value other than its default. */
@ExtendWith(EphemeralTestServerProvider.class)
class WorldgenSettingsTest {
    private final WorldgenSettings settings = WorldgenSettings.detached(new WorldgenSettings.Slots(0, 0, 0));
    private final List<Setting.Restore> changes = new ArrayList<>();

    @Test
    void theDefaultsChangeNothing(MinecraftServer server) {
        assertEquals(settings.original(), settings.apply());
        assertEquals(WorldgenSettings.get().original(), WorldgenSettings.get().apply());
        assertTrue(settings.stoneLayers());
    }

    @Test
    void smallOresTakeTheirNumbersAndOre(MinecraftServer server) {
        String copper = "worldgenerator.ore.small.copper";
        set(settings.number(copper, "MinHeight"), 30);
        set(settings.number(copper, "MaxHeight"), 10);
        set(settings.number(copper, "Amount"), 0);
        set(settings.name(copper, "Ore"), "Tin");
        set(settings.flag("worldgenerator.ore.small.coal", "Enabled"), false);
        try {
            WorldgenData data = data();
            WorldgenData.Generator changed = generator(data, "ore.small.copper");
            // The original's limits: one above the lowest, and at least one.
            assertEquals(List.of(30, 31, 1, "Tin"), List.of(changed.minY(), changed.maxY(), changed.amount(), changed.material()));
            assertTrue(data.generators("GEN_GT", WorldgenData.SMALL_ORE_CLASS).stream().noneMatch(g -> g.name().equals("ore.small.coal")));
        } finally {
            restore();
        }
    }

    @Test
    void anUnknownOreTurnsAGeneratorOff(MinecraftServer server) {
        set(settings.name("worldgenerator.ore.small.copper", "Ore"), "Nonsense");
        try {
            assertFalse(generator(data(), "ore.small.copper").enabled());
        } finally {
            restore();
        }
    }

    @Test
    void veinsTakeTheirNumbersAndOres(MinecraftServer server) {
        String tin = "worldgenerator.ore.large.cassiterite";
        set(settings.number(tin, "MinHeight"), 100);
        set(settings.number(tin, "MaxHeight"), 50);
        set(settings.number(tin, "RandomWeight"), 7);
        set(settings.number(tin, "Density"), 2);
        set(settings.number(tin, "DistanceFromSpawn"), 500);
        set(settings.number(tin, "Size"), 12);
        set(settings.flag(tin, "IndicatorRocks"), false);
        set(settings.name(tin, "OreTop"), "Copper");
        set(settings.name(tin, "OreBottom"), "Tetrahedrite");
        set(settings.name(tin, "OreBetween"), "Chalcopyrite");
        set(settings.name(tin, "OreSpread"), "Malachite");
        try {
            JsonObject vein = raw("ore.large.cassiterite");
            assertEquals(List.of(100, 105, 7, 2, 500, 12), List.of(vein.get("minY").getAsInt(), vein.get("maxY").getAsInt(),
                    vein.get("weight").getAsInt(), vein.get("density").getAsInt(), vein.get("distance").getAsInt(), vein.get("size").getAsInt()));
            assertFalse(vein.get("indicatorRocks").getAsBoolean());
            WorldgenData.Generator changed = generator(data(), "ore.large.cassiterite");
            assertEquals(List.of("Copper", "Tetrahedrite", "Chalcopyrite", "Malachite"),
                    List.of(changed.top(), changed.bottom(), changed.between(), changed.spread()));
        } finally {
            restore();
        }
    }

    @Test
    void bedrockOresTakeTheirNumbersAndOre(MinecraftServer server) {
        String diamond = "worldgenerator.ore.bedrock.diamond";
        set(settings.number(diamond, "Probability"), 3);
        set(settings.name(diamond, "Ore"), "Emerald");
        set(settings.flag(diamond, "IndicatorRocks"), false);
        set(settings.flag(diamond, "IndicatorFlowers"), false);
        try {
            JsonObject ore = raw("ore.bedrock.diamond");
            assertEquals(3, ore.get("probability").getAsInt());
            assertEquals("Emerald", ore.get("material").getAsString());
            assertFalse(ore.get("indicatorRocks").getAsBoolean());
            assertFalse(ore.get("indicatorFlowers").getAsBoolean());
        } finally {
            restore();
        }
    }

    @Test
    void springsCanBeRarerOrWithoutRefill(MinecraftServer server) {
        set(settings.number("worldgenerator.overworld.fluid.water", "Probability"), 5);
        set(settings.infiniteOil(), false);
        try {
            assertEquals(5, raw("overworld.fluid.water").get("probability").getAsInt());
            assertTrue(raw("overworld.fluid.oil.heavy").get("noSpring").getAsBoolean());
            assertFalse(raw("overworld.fluid.gas.natural").has("noSpring"));
            assertFalse(raw("overworld.fluid.water").has("noSpring"));
        } finally {
            restore();
        }
        set(settings.infiniteGas(), false);
        try {
            assertTrue(raw("overworld.fluid.gas.natural").get("noSpring").getAsBoolean());
            assertFalse(raw("overworld.fluid.oil.heavy").has("noSpring"));
        } finally {
            restore();
        }
    }

    @Test
    void coltanAndThingsOnTheSurfaceTakeTheirNumbers(MinecraftServer server) {
        String coltan = "worldgenerator.ore.special.coltan";
        set(settings.number(coltan, "MinHeight"), 10);
        set(settings.number(coltan, "MaxHeight"), 11);
        set(settings.number(coltan, "Amount"), 4);
        set(settings.number(coltan, "Range"), 3);
        set(settings.number("worldgenerator.sticks", "Amount"), 9);
        set(settings.number("worldgenerator.sticks", "Probability"), 2);
        try {
            JsonObject changed = raw("ore.special.coltan");
            assertEquals(List.of(10, 11, 4, 16), List.of(changed.get("minY").getAsInt(), changed.get("maxY").getAsInt(),
                    changed.get("amount").getAsInt(), changed.get("range").getAsInt()));
            assertEquals(9, raw("sticks").get("amount").getAsInt());
            assertEquals(2, raw("sticks").get("probability").getAsInt());
        } finally {
            restore();
        }
    }

    @Test
    void aGeneratorCanBeTurnedOffInOneDimension(MinecraftServer server) {
        set(settings.flag("worldgenerator.ore.small.copper.dim", "Overworld"), false);
        try {
            List<String> lists = generator(data(), "ore.small.copper").lists();
            assertFalse(lists.contains("GEN_GT"));
            assertFalse(lists.contains("GEN_OVERWORLD"));
            assertTrue(lists.contains("GEN_END"));
        } finally {
            restore();
        }
    }

    @Test
    void oresOfLayersBordersAndGemsCanBeLeftOut(MinecraftServer server) {
        JsonObject original = settings.original();
        JsonObject layer = original.getAsJsonArray("layers").asList().stream().map(JsonElement::getAsJsonObject)
                .filter(l -> !l.getAsJsonArray("ores").isEmpty()).findFirst().orElseThrow();
        String rock = layer.get("material").getAsString();
        String ore = layer.getAsJsonArray("ores").get(0).getAsJsonObject().get("material").getAsString();
        JsonObject border = original.getAsJsonArray("borders").get(0).getAsJsonObject();
        String borderCategory = "doublelayers." + border.get("top").getAsString() + "." + border.get("bottom").getAsString();
        String borderOre = border.getAsJsonArray("ores").get(0).getAsJsonObject().get("material").getAsString();
        set(settings.flag("stonelayers." + rock, ore), false);
        set(settings.flag(borderCategory, borderOre), false);
        set(settings.flag("ore.random_small_gem_ores", "Ruby"), false);
        try {
            WorldgenData data = data();
            assertTrue(data.layers().stream().filter(l -> l.material().equals(rock))
                    .allMatch(l -> l.ores().stream().noneMatch(o -> o.material().equals(ore))));
            assertTrue(data.borders().stream().filter(b -> (b.top() + "." + b.bottom()).equals(borderCategory.substring(13)))
                    .allMatch(b -> b.ores().stream().noneMatch(o -> o.material().equals(borderOre))));
            assertFalse(data.randomSmallGems().contains("Ruby"));
            assertTrue(data.randomSmallGems().contains("Emerald"));
        } finally {
            restore();
        }
    }

    @Test
    void customSlotsAreOffUntilTheyHaveAnOre(MinecraftServer server) {
        WorldgenSettings withSlots = WorldgenSettings.detached(new WorldgenSettings.Slots(2, 1, 1));
        assertEquals(withSlots.original().getAsJsonArray("generators").size() + 4, withSlots.apply().getAsJsonArray("generators").size());
        String small = "worldgenerator.ore.small.custom01";
        assertFalse(withSlots.flag(small, "Enabled").get());
        set(withSlots.flag(small, "Enabled"), true);
        try {
            // Without an ore it stays off.
            assertFalse(generator(new Gson().fromJson(withSlots.apply(), WorldgenData.class), "ore.small.custom01").enabled());
        } finally {
            restore();
        }
        set(withSlots.flag(small, "Enabled"), true);
        set(withSlots.name(small, "Ore"), "Copper");
        set(withSlots.number(small, "MinHeight"), 10);
        set(withSlots.number(small, "MaxHeight"), 20);
        set(withSlots.number(small, "Amount"), 3);
        set(withSlots.flag("worldgenerator.ore.bedrock.custom00", "Enabled"), true);
        set(withSlots.name("worldgenerator.ore.bedrock.custom00", "Ore"), "Copper");
        set(withSlots.flag("worldgenerator.ore.large.custom00", "Enabled"), true);
        for (String ore : List.of("OreTop", "OreBottom", "OreBetween", "OreSpread")) set(withSlots.name("worldgenerator.ore.large.custom00", ore), "Tin");
        try {
            WorldgenData data = new Gson().fromJson(withSlots.apply(), WorldgenData.class);
            WorldgenData.Generator custom = data.generators("GEN_GT", WorldgenData.SMALL_ORE_CLASS).stream()
                    .filter(g -> g.name().equals("ore.small.custom01")).findFirst().orElseThrow();
            assertEquals(List.of(10, 20, 3, "Copper"), List.of(custom.minY(), custom.maxY(), custom.amount(), custom.material()));
            assertTrue(data.generators("GEN_END", WorldgenData.SMALL_ORE_CLASS).contains(custom));
            assertTrue(generator(data, "ore.bedrock.custom00").enabled());
            assertTrue(data.generators("ORE_NETHER", WorldgenData.VEIN_CLASS).stream().anyMatch(g -> g.name().equals("ore.large.custom00")));
        } finally {
            restore();
        }
    }

    @Test
    void theSettingsKeepTheOriginalNames(MinecraftServer server) {
        assertNotNull(settings.setting("worldgenerator.stonelayers", "Enabled"));
        assertNotNull(settings.setting("worldgenerator.ore.large.cassiterite", "OreSpread"));
        assertNotNull(settings.setting("worldgenerator.ore.small.copper.dim", "The_End"));
        assertEquals("general.GenerateInfiniteOilSources", settings.infiniteOil().name());
        // Generators of dimensions that need other mods are not offered.
        assertNull(settings.setting("worldgenerator.atum.fluid.oil.heavy", "Enabled"));
    }

    private WorldgenData data() {
        return new Gson().fromJson(settings.apply(), WorldgenData.class);
    }

    private JsonObject raw(String name) {
        return StreamSupport.stream(settings.apply().getAsJsonArray("generators").spliterator(), false).map(JsonElement::getAsJsonObject)
                .filter(generator -> generator.get("name").getAsString().equals(name)).findFirst().orElseThrow();
    }

    private static WorldgenData.Generator generator(WorldgenData data, String name) {
        return data.generators().stream().filter(generator -> generator.name().equals(name)).findFirst().orElseThrow();
    }

    private <T> void set(Setting<T> setting, T value) {
        changes.add(setting.set(value));
    }

    private void restore() {
        for (int i = changes.size() - 1; i >= 0; i--) changes.get(i).close();
        changes.clear();
    }
}
