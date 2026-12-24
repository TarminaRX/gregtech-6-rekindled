package gregtech.worldgen;

import gregtech.block.OreKind;
import gregtech.material.MaterialUnits;
import gregtech.worldgen.WorldgenData.Border;
import gregtech.worldgen.WorldgenData.Layer;
import gregtech.worldgen.WorldgenData.LayerOre;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Turns all vanilla stone into layers of different rocks with their ores.
 *
 * <p>Every rock has ores of its own. Where two rocks meet there are others, and sometimes small gems.
 */
final class StoneLayerGenerator implements OreGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenStoneLayers";

    /**
     * The world of the original ended here. Its heights apply unchanged from this one up. Below there was nothing, so
     * the deepslate stays as it is: rocks and ores there would be an invention, and give more of everything.
     */
    static final int LOWEST_Y = 1;
    /** Layers that must not be deep, because lava would burn them, start here. */
    private static final int NOT_DEEP_BELOW = 24;
    private static final int SMALL_GEM_RARITY = 100;

    /** What the layers replace: stone, and what vanilla mixes into it. */
    private static final Set<Block> REPLACED = Set.of(
            Blocks.STONE, Blocks.INFESTED_STONE,
            Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE,
            Blocks.LAPIS_ORE, Blocks.REDSTONE_ORE, Blocks.COPPER_ORE,
            // Deepslate begins slightly above the old bottom of the world.
            Blocks.DEEPSLATE, Blocks.INFESTED_DEEPSLATE,
            Blocks.DEEPSLATE_COAL_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.DEEPSLATE_GOLD_ORE,
            Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_EMERALD_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
            Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.DEEPSLATE_COPPER_ORE,
            // Large copper veins consist of these.
            Blocks.RAW_COPPER_BLOCK, Blocks.GRANITE);

    /** Vanilla makes its large copper and iron veins together with the stone, so they cannot be turned off elsewhere. */
    private static final Set<Block> VANILLA_VEINS = Set.of(
            Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE, Blocks.RAW_COPPER_BLOCK,
            Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.RAW_IRON_BLOCK);

    /**
     * A layer with its blocks looked up. Compared by identity, because equal layers are still different ones.
     *
     * @param ground the block that ores have to look like
     */
    private record Rock(String material, BlockState stone, BlockState cobble, BlockState mossy, Block ground,
                        boolean notDeep, List<Ore> ores) {}

    /** @param block replaces the ore blocks if it is not null */
    private record Ore(LayerOre data, OreHosts.Ore normal, OreHosts.Ore small, BlockState block) {
        /** The order matters: a random number is only used up at the right height. */
        boolean occurs(int y, Set<String> biomes, Random random) {
            if (y < data.minY() || y > data.maxY()) return false;
            if (random.nextInt((int) MaterialUnits.UNIT) >= data.chance()) return false;
            return data.biomes().isEmpty() || biomes.stream().anyMatch(data.biomes()::contains);
        }

        /** The block for this ore inside a rock, or null if there is none. */
        BlockState in(Block ground, boolean isSmall) {
            return block != null ? block : (isSmall ? small : normal).in(ground);
        }

        /** At borders, about half of the ores are small, and all of them where the ore begins and ends. */
        BlockState atBorder(Block ground, int y, Random random) {
            if (block != null) return block;
            return in(ground, y == data.minY() || y == data.maxY() || random.nextBoolean());
        }
    }

    private final Rock[] rocks;
    private final Rock deepRock;
    private final Map<String, Map<String, List<Ore>>> borders = new HashMap<>();
    private final List<OreHosts.Ore> smallGems;

    StoneLayerGenerator(WorldgenData data, OreHosts hosts) {
        rocks = data.layers().stream().filter(layer -> !layer.deepReplacement())
                .map(layer -> resolve(layer, hosts)).toArray(Rock[]::new);
        deepRock = data.layers().stream().filter(Layer::deepReplacement).findFirst()
                .map(layer -> resolve(layer, hosts)).orElseThrow();
        for (Border border : data.borders()) {
            borders.computeIfAbsent(border.top(), top -> new HashMap<>())
                    .put(border.bottom(), resolve(border.ores(), hosts));
        }
        smallGems = data.randomSmallGems().stream().map(gem -> hosts.ore(gem, OreKind.SMALL)).toList();
    }

    private static Rock resolve(Layer layer, OreHosts hosts) {
        BlockState stone = OriginalBlocks.stateOf(layer.stone(), layer.stoneMeta());
        return new Rock(layer.material(), stone,
                OriginalBlocks.stateOf(layer.cobble(), layer.cobbleMeta()),
                OriginalBlocks.stateOf(layer.mossy(), layer.mossyMeta()),
                stone.getBlock(), layer.notDeep(), resolve(layer.ores(), hosts));
    }

    private static List<Ore> resolve(List<LayerOre> ores, OreHosts hosts) {
        return ores.stream().map(ore -> ore.block() != null
                ? new Ore(ore, null, null, OriginalBlocks.stateOf(ore.block(), ore.blockMeta()))
                : new Ore(ore, hosts.ore(ore.material(), OreKind.NORMAL), hosts.ore(ore.material(), OreKind.SMALL), null)
        ).toList();
    }

    @Override
    public void generate(ChunkBlocks blocks, LayerNoise noise, Random random) {
        // Which gem it is does not depend on the world seed in the original. Here it does, so that worlds are repeatable.
        Random gemRandom = new Random(noise.seed() ^ ChunkPos.asLong(blocks.minX() >> 4, blocks.minZ() >> 4));
        int endY = blocks.highestSectionY() + 15;
        for (int x = blocks.minX(); x < blocks.minX() + 16; x++) {
            for (int z = blocks.minZ(); z < blocks.minZ() + 16; z++) {
                generateColumn(blocks, x, z, endY, noise, random, gemRandom);
            }
        }
        blocks.replaceBelow(LOWEST_Y, state -> VANILLA_VEINS.contains(state.getBlock()), Blocks.DEEPSLATE);
    }

    private void generateColumn(
            ChunkBlocks blocks, int x, int z, int endY, LayerNoise noise, Random random, Random gemRandom) {
        Set<String> biomes = blocks.oldBiomeNames(x, z);
        // The rocks from three blocks below to three blocks above. Number 3 is the one at the current height.
        Rock[] near = new Rock[7];
        for (int i = 0; i < near.length; i++) near[i] = rockAt(noise, x, LOWEST_Y - 3 + i, z);

        for (int y = LOWEST_Y; y < endY; y++) {
            Block block = blocks.get(x, y, z).getBlock();
            if (REPLACED.contains(block)) {
                BlockState ore = chooseOre(near, y, biomes, random, gemRandom);
                blocks.set(x, y, z, ore != null ? ore : near[3].stone());
            } else if (block == Blocks.COBBLESTONE) {
                blocks.set(x, y, z, near[3].cobble());
            } else if (block == Blocks.MOSSY_COBBLESTONE) {
                blocks.set(x, y, z, near[3].mossy());
            }
            System.arraycopy(near, 1, near, 0, near.length - 1);
            near[near.length - 1] = rockAt(noise, x, y + 4, z);
        }
    }

    private Rock rockAt(LayerNoise noise, int x, int y, int z) {
        Rock rock = rocks[noise.choose(x, y, z, rocks.length)];
        return rock.notDeep() && y < NOT_DEEP_BELOW ? deepRock : rock;
    }

    /** The ore for one block, or null if it should be plain rock. */
    private BlockState chooseOre(Rock[] near, int y, Set<String> biomes, Random random, Random gemRandom) {
        Block ground = near[3].ground();
        boolean insideLayer = near[5] == near[1];
        // Closer to the edge of the layer, its ores are small.
        boolean isSmall = near[6] != near[0];
        List<Ore> ores = insideLayer ? near[3].ores() : oresBetween(near[5], near[1]);
        for (Ore ore : ores) {
            if (!ore.occurs(y, biomes, random)) continue;
            BlockState state = insideLayer ? ore.in(ground, isSmall) : ore.atBorder(ground, y, random);
            if (state != null) return state;
        }
        boolean canHoldGems = near[4] != near[2] && smallGems.getFirst().in(ground) != null;
        if (!canHoldGems || random.nextInt(SMALL_GEM_RARITY) != 0) return null;
        return smallGems.get(gemRandom.nextInt(smallGems.size())).in(ground);
    }

    private List<Ore> oresBetween(Rock top, Rock bottom) {
        return borders.getOrDefault(top.material(), Map.of()).getOrDefault(bottom.material(), List.of());
    }
}
