package gregtech.worldgen;

import com.google.gson.reflect.TypeToken;
import gregtech.block.OreBlock;
import gregtech.block.OreKind;
import gregtech.block.RockShape;
import gregtech.material.MaterialCatalog;
import gregtech.material.ProcessingStep;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.GTRocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.worldgen.surface.Surface;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Rocks on the surface and on the floors of caves that say what is right below: the rock, or the last ore on the way up.
 *
 * <p>The original drops them while it makes the layers. Here they come from a look at the finished layers, so that the random
 * numbers of the ores stay the same.
 */
final class LayerHints {
    static final String NAME = "stonelayers.rocks";
    private static final int RARITY = 128;
    private static final String DEEPEST_ROCK = "Deepslate";

    /** The part of the export that {@link WorldgenData} leaves out: which ores give hints. */
    private record Data(List<Layer> layers, List<Border> borders) {
        record Layer(String material, String stone, int stoneMeta, List<LayerOre> ores) {}

        record Border(String top, String bottom, List<LayerOre> ores) {}

        record LayerOre(String material, int minY, int maxY, @Nullable String block, int blockMeta, boolean indicators) {}
    }

    private record Heights(int minY, int maxY) {}

    /** An ore in one kind of ground, and at which heights it gives hints. */
    private record HintingOre(String material, List<Heights> heights) {
        boolean hintsAt(int y) {
            return heights.stream().anyMatch(range -> y >= range.minY() && y <= range.maxY());
        }
    }

    record Hint(BlockPos pos, String material) {}

    private final Map<Block, HintingOre> ores = new IdentityHashMap<>();
    private final Map<Block, String> rocks = new IdentityHashMap<>();
    /** Vanilla blocks in the layers. They are ground, but give no hints. */
    private final Set<Block> quietOres = new HashSet<>();

    LayerHints(OreHosts hosts) {
        Data data = ReferenceDataLoader.read("worldgen.json", new TypeToken<Data>() {});
        Map<String, List<Block>> grounds = new HashMap<>();
        for (Data.Layer layer : data.layers()) {
            Block ground = OriginalBlocks.stateOf(layer.stone(), layer.stoneMeta()).getBlock();
            grounds.computeIfAbsent(layer.material(), material -> new ArrayList<>()).add(ground);
            rocks.putIfAbsent(ground, layer.material());
            layer.ores().forEach(ore -> add(ore, ground, hosts));
        }
        for (Data.Border border : data.borders()) {
            for (String material : List.of(border.top(), border.bottom())) {
                for (Block ground : grounds.getOrDefault(material, List.of())) border.ores().forEach(ore -> add(ore, ground, hosts));
            }
        }
        // Several layers can look the same, but the block says what it is.
        rocks.put(Blocks.STONE, "Stone");
        GTRocks.rocks().forEach((rock, shapes) -> {
            for (RockShape shape : RockShape.values()) rocks.put(shapes.get(shape).get(), rock.material());
        });
    }

    private void add(Data.LayerOre ore, Block ground, OreHosts hosts) {
        if (ore.block() != null) quietOres.add(OriginalBlocks.stateOf(ore.block(), ore.blockMeta()).getBlock());
        if (!ore.indicators() || ore.block() != null) return;
        for (OreKind kind : List.of(OreKind.NORMAL, OreKind.SMALL)) {
            BlockState state = hosts.ore(ore.material(), kind).in(ground);
            if (state != null) ores.computeIfAbsent(state.getBlock(), block -> new HintingOre(ore.material(), new ArrayList<>()))
                    .heights().add(new Heights(ore.minY(), ore.maxY()));
        }
    }

    /** Only looks. The level cannot be changed as long as the chunk is open. */
    List<Hint> find(ChunkBlocks blocks, Random random) {
        List<Hint> hints = new ArrayList<>();
        int endY = blocks.highestSectionY() + 16;
        for (int x = blocks.minX(); x < blocks.minX() + 16; x++) {
            for (int z = blocks.minZ(); z < blocks.minZ() + 16; z++) findInColumn(blocks, x, z, endY, random, hints);
        }
        return hints;
    }

    private void findInColumn(ChunkBlocks blocks, int x, int z, int endY, Random random, List<Hint> hints) {
        String rock = DEEPEST_ROCK;
        String ore = null;
        boolean isOnGround = false;
        for (int y = StoneLayerGenerator.LOWEST_Y; y < endY; y++) {
            BlockState state = blocks.get(x, y, z);
            if (state.isAir()) {
                if (isOnGround) addHint(hints, new BlockPos(x, y, z), rock, ore, random);
                ore = null;
                isOnGround = false;
                continue;
            }
            Block block = state.getBlock();
            HintingOre hinting = ores.get(block);
            String rockHere = rocks.get(block);
            if (hinting != null) {
                isOnGround = true;
                if (hinting.hintsAt(y)) ore = hinting.material();
            } else if (rockHere != null) {
                isOnGround = true;
                rock = rockHere;
            } else if (Surface.isReplaceable(state)) {
                if (isOnGround) addHint(hints, new BlockPos(x, y, z), rock, ore, random);
                ore = null;
                isOnGround = false;
            } else if (Surface.isFull(state)) {
                isOnGround = Surface.isSoil(state) || Surface.isSand(state) || state.is(Blocks.CLAY) || block instanceof OreBlock || quietOres.contains(block);
            } else {
                ore = null;
                isOnGround = false;
            }
        }
    }

    private static void addHint(List<Hint> hints, BlockPos pos, String rock, @Nullable String ore, Random random) {
        if (random.nextInt(RARITY) != 0) return;
        boolean isOre = random.nextBoolean() && ore != null;
        hints.add(new Hint(pos, isOre ? MaterialCatalog.get().material(ore).resultOf(ProcessingStep.CRUSHING).material() : rock));
    }

    static void place(WorldGenLevel level, List<Hint> hints) {
        for (Hint hint : hints) {
            Surface.clear(level, hint.pos());
            GTPlacedRocks.generateRock(level, hint.pos(), MaterialItemLookup.stack("rockGt", MaterialCatalog.get().material(hint.material()), 1));
        }
    }
}
