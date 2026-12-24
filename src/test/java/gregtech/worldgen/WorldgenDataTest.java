package gregtech.worldgen;

import gregtech.block.OreKind;
import gregtech.worldgen.WorldgenData.Generator;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BiomeTags;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class WorldgenDataTest {
    private final WorldgenData data = WorldgenData.load();

    @Test
    void containsWhatTheOriginalGeneratesByDefault(MinecraftServer server) {
        assertEquals(131, data.layers().stream().filter(layer -> !layer.deepReplacement()).count());
        assertEquals(1, data.layers().stream().filter(WorldgenData.Layer::deepReplacement).count());
        assertEquals(40, data.borders().size());
        assertEquals(61, data.randomSmallGems().size());
        assertEquals(List.of("ore.large.platinum", "ore.large.molybdenum", "ore.large.cassiterite",
                        "ore.large.naquadah", "ore.large.trinium"),
                data.generators("ORE_END", WorldgenData.VEIN_CLASS).stream().map(Generator::name).toList());
        assertEquals(List.of(), data.generators("ORE_NETHER", WorldgenData.VEIN_CLASS));
    }

    /** Checks some numbers against {@code Loader_Worldgen}, in case the names of the fields stop matching. */
    @Test
    void readsAllNumbers(MinecraftServer server) {
        Generator tin = generator("ore.large.cassiterite");
        assertEquals(List.of(40, 90, 170, 5, 24), List.of(tin.minY(), tin.maxY(), tin.weight(), tin.density(), tin.size()));
        assertEquals(List.of("Stannite", "Kesterite", "Huebnerite", "Cassiterite"),
                List.of(tin.top(), tin.bottom(), tin.between(), tin.spread()));
        Generator coal = generator("ore.small.coal");
        assertEquals(List.of(40, 100, 36, "Coal"), List.of(coal.minY(), coal.maxY(), coal.amount(), coal.material()));
    }

    @Test
    void veinsAreChosenByWeight(MinecraftServer server) {
        OreHosts hosts = new OreHosts();
        List<Vein> veins = data.generators("ORE_END", WorldgenData.VEIN_CLASS).stream().map(vein -> new Vein(vein, hosts)).toList();
        VeinGrid grid = new VeinGrid(veins);
        Map<String, Integer> counts = new HashMap<>();
        int attempts = 100_000;
        for (int i = 0; i < attempts; i++) counts.merge(grid.choose(new Random(i * 7919L)).name(), 1, Integer::sum);
        int total = veins.stream().mapToInt(Vein::weight).sum();
        for (Vein vein : veins) {
            assertEquals((double) vein.weight() / total, counts.get(vein.name()) / (double) attempts, 0.01, vein.name());
        }
    }

    @Test
    void everyThirdChunkHoldsTheMiddleOfAVein(MinecraftServer server) {
        assertTrue(VeinGrid.isOrigin(1, 1));
        assertTrue(VeinGrid.isOrigin(-2, 4));
        long origins = Stream.iterate(-30, x -> x + 1).limit(60)
                .flatMap(x -> Stream.iterate(-30, z -> z + 1).limit(60).filter(z -> VeinGrid.isOrigin(x, z))).count();
        assertEquals(400, origins);
    }

    @Test
    void mistakesInTheDataAreNoticed(MinecraftServer server) {
        OreHosts hosts = new OreHosts();
        assertThrows(IllegalArgumentException.class, () -> hosts.ore("Unobtainium", OreKind.SMALL));
        assertThrows(IllegalStateException.class, () -> hosts.ore("Bronze", OreKind.SMALL));
        assertThrows(IllegalStateException.class, () -> OriginalBlocks.stateOf("gregtech:gt.stone.cheese", 0));
    }

    /** Otherwise the ores of its biome would silently be missing. */
    @Test
    void everyOverworldBiomeHasAnOldName(MinecraftServer server) {
        Set<String> known = new HashSet<>();
        Stream.concat(data.layers().stream().map(WorldgenData.Layer::ores), data.borders().stream().map(WorldgenData.Border::ores))
                .flatMap(List::stream).forEach(ore -> known.addAll(ore.biomes()));
        Set<String> unknown = new TreeSet<>();
        server.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(BiomeTags.IS_OVERWORLD).forEach(biome -> {
            Set<String> names = OldBiomes.namesOf(biome.unwrapKey().orElseThrow());
            if (!known.containsAll(names)) unknown.add(biome.getRegisteredName());
        });
        // These are always below the surface, whose biome counts.
        assertEquals(Set.of("minecraft:deep_dark", "minecraft:dripstone_caves", "minecraft:lush_caves"), unknown);
    }

    private Generator generator(String name) {
        return data.generators().stream().filter(generator -> generator.name().equals(name)).findFirst().orElseThrow();
    }
}
