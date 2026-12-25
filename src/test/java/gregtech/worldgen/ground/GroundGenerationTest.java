package gregtech.worldgen.ground;

import gregtech.GregTech;
import gregtech.ServerWorldExtension;
import gregtech.fluid.world.FiniteFluidBlock;
import gregtech.fluid.world.FluidSpringBlock;
import gregtech.fluid.world.FluidSpringBlockEntity;
import gregtech.fluid.world.WaterlikeBlock;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.registry.GTGround;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.OreDimension;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class GroundGenerationTest {
    private static final List<OriginalGenerator> SPRINGS = OriginalGenerator.of("GEN_GT").stream().filter(generator -> generator.springFluid() != null).toList();

    /** One chunk in about 23 has a spring, as often as the original's numbers say. */
    @Test
    void springsAreAsRareAsInTheOriginal(MinecraftServer server) {
        double none = 1;
        Map<String, Double> chances = new HashMap<>();
        for (OriginalGenerator original : OriginalGenerator.of("GEN_GT")) {
            if (original.probability() == 0 || original.springFluid() == null) continue;
            chances.put(original.springFluid(), none / original.probability());
            none *= 1 - 1.0 / original.probability();
        }
        assertEquals(7, chances.size());
        assertEquals(1, OriginalGenerator.of("GEN_NETHER").stream().filter(original -> original.springFluid() != null).count());

        Map<String, Integer> found = new HashMap<>();
        int chunks = 20_000;
        for (int i = 0; i < chunks; i++) {
            for (OriginalGenerator original : SPRINGS) {
                if (NewChunk.random(1234, original.name(), NewChunk.OVERWORLD, new ChunkPos(i % 100, i / 100)).nextInt(original.probability()) != 0) continue;
                found.merge(original.springFluid(), 1, Integer::sum);
                break;
            }
        }
        chances.forEach((fluid, chance) -> assertEquals(chance * chunks, found.get(fluid), 4 * Math.sqrt(chance * chunks), fluid));
    }

    /** A real one, with all that belongs to it. */
    @Test
    void lakesLieOnTheBedrock(MinecraftServer server) {
        Terrain.inTerrain(server, "springs", level -> {
            Map<String, ChunkPos> springs = new HashMap<>();
            for (int i = 0; i < 40_000 && springs.size() < SPRINGS.size(); i++) {
                ChunkPos pos = new ChunkPos(i % 200, i / 200);
                String name = firstSpring(level.getSeed(), pos);
                SPRINGS.stream().filter(spring -> spring.name().equals(name)).forEach(spring -> springs.putIfAbsent(spring.springFluid().split(" ")[1], pos));
            }
            assertEquals(7, springs.size());
            for (String fluid : List.of("liquid_heavy_oil", "gas_natural_gas", "watergeothermal", "lava")) checkLake(level, springs.get(fluid), fluid);
        });
    }

    /** The generator of the spring in a chunk, or empty if there is none. */
    private static String firstSpring(long seed, ChunkPos pos) {
        if (OreDimension.OVERWORLD.hasOreInBedrock(seed, pos)) return "";
        for (OriginalGenerator original : SPRINGS) {
            if (NewChunk.random(seed, original.name(), NewChunk.OVERWORLD, pos).nextInt(original.probability()) == 0) return original.name();
        }
        return "";
    }

    private static void checkLake(ServerLevel level, ChunkPos pos, String fluid) {
        ChunkAccess chunk = level.getChunk(pos.x, pos.z);
        Block expected = WorldFluidKind.find(fluid).<Block>map(WorldFluidKind::block).orElse(Blocks.LAVA);
        int springs = 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int depth = Math.min(6, Math.min(Math.min(x, 15 - x), Math.min(z, 15 - z)));
                for (int y = 1; y <= depth; y++) {
                    BlockState state = chunk.getBlockState(pos.getBlockAt(x, -64 + y, z));
                    assertTrue(state.is(expected), fluid + " at " + x + " " + y + " " + z + " is " + state);
                    if (expected instanceof FiniteFluidBlock) assertEquals(16, FiniteFluidBlock.eighthsIn(state));
                }
                assertTrue(Surroundings.isFull(chunk.getBlockState(pos.getBlockAt(x, -63 + depth, z))), "There is a lid");
                BlockState bottom = chunk.getBlockState(pos.getBlockAt(x, -64, z));
                if (bottom.is(Blocks.BEDROCK)) continue;
                assertTrue(bottom.getBlock() instanceof FluidSpringBlock spring && spring.fluidName().equals(fluid), bottom.toString());
                assertTrue(level.getBlockEntity(pos.getBlockAt(x, -64, z)) instanceof FluidSpringBlockEntity entity && entity.interval() > 600 - 101);
                assertTrue(depth >= 3, "Springs are in the middle");
                springs++;
            }
        }
        assertTrue(springs > 0 && springs < 40, springs + " springs of " + fluid);
    }

    /** Oil under a meadow colours the grass. */
    @Test
    void witheredGrassShowsWhereSpringsAre(MinecraftServer server) {
        Terrain.inTerrain(server, "grass", level -> {
            for (int i = 0; i < 40_000; i++) {
                ChunkPos pos = new ChunkPos(i % 200, i / 200);
                String spring = firstSpring(level.getSeed(), pos);
                if (!spring.startsWith("overworld.fluid.oil") || !level.getUncachedNoiseBiome(QuartPos.fromSection(pos.x) + 2, 20, QuartPos.fromSection(pos.z) + 2).is(Biomes.PLAINS)) continue;
                int brown = Terrain.count(level.getChunk(pos.x, pos.z), 60, 140).getOrDefault(List.copyOf(GTGround.GRASSES.values()).get(5).block().get(), 0);
                assertTrue(brown >= 5 && brown <= 54, brown + " blocks of brown grass");
                return;
            }
            throw new AssertionError("No oil under plains");
        });
    }

    /** The shape is a circle of 48 blocks, and a pit has up to seven layers. */
    @Test
    void pitsAreRoundAndBelowTheGrass(MinecraftServer server) {
        int inside = 0;
        for (int row = 0; row < Patch.SIZE; row++) for (int column = 0; column < Patch.SIZE; column++) if (Patch.isInShape(row, column)) inside++;
        assertEquals(2032, inside);
        assertTrue(!Patch.isInShape(0, 15) && Patch.isInShape(0, 16) && Patch.isInShape(0, 31) && !Patch.isInShape(0, 32) && Patch.isInShape(20, 0));

        List<OriginalGenerator> pits = OriginalGenerator.of("GEN_GT").stream().filter(generator -> generator.className().equals(PitGenerator.ORIGINAL_CLASS)).toList();
        assertEquals(List.of(Blocks.CLAY, GTGround.BROWN_CLAY.block().get(), GTGround.YELLOW_CLAY.block().get(), GTGround.BLUE_CLAY.block().get(), GTGround.WHITE_CLAY.block().get()),
                pits.stream().map(pit -> pit.state().getBlock()).toList());
        Terrain.inTerrain(server, "pits", level -> {
            for (int i = 0; i < 40_000; i++) {
                ChunkPos pos = new ChunkPos(i % 200, i / 200);
                boolean isPlains = ChunkPos.rangeClosed(pos, 1).allMatch(chunk -> level.getUncachedNoiseBiome(
                        QuartPos.fromSection(chunk.x) + 1, QuartPos.fromBlock(70), QuartPos.fromSection(chunk.z) + 1).is(Biomes.PLAINS));
                if (!isPlains) continue;
                for (OriginalGenerator pit : pits.subList(1, pits.size())) {
                    if (NewChunk.random(level.getSeed(), pit.name(), NewChunk.OVERWORLD, pos).nextInt(pit.divider()) != 0) continue;
                    int clay = 0;
                    for (ChunkPos chunk : ChunkPos.rangeClosed(pos, 1).toList()) {
                        clay += Terrain.count(level.getChunk(chunk.x, chunk.z), Terrain.SEA_LEVEL - 8, Terrain.SEA_LEVEL + 16).getOrDefault(pit.state().getBlock(), 0);
                    }
                    assertTrue(clay > 4000 && clay <= 7 * 2032, clay + " blocks of " + pit.name());
                    return;
                }
            }
            throw new AssertionError("No pit far and wide");
        });
    }

    @Test
    void turfAndBlackSandAreInTheRightPlaces(MinecraftServer server) {
        Terrain.inTerrain(server, "turf", level -> {
            int turf = 0;
            int sand = 0;
            for (int i = 0; i < 160_000 && (turf == 0 || sand == 0); i++) {
                ChunkPos pos = new ChunkPos(i % 400 - 200, i / 400 - 200);
                boolean hasTurf = turf == 0 && NewChunk.random(level.getSeed(), "swamp.turf", NewChunk.OVERWORLD, pos).nextInt(32) == 0;
                boolean hasSand = sand == 0 && NewChunk.random(level.getSeed(), "river.magnetite", NewChunk.OVERWORLD, pos).nextInt(64) == 0;
                if (!hasTurf && !hasSand) continue;
                Holder<Biome> biome = level.getUncachedNoiseBiome(QuartPos.fromSection(pos.x) + 1, QuartPos.fromBlock(64), QuartPos.fromSection(pos.z) + 1);
                if (hasTurf && biome.is(Biomes.SWAMP)) turf += around(level, pos, state -> state.is(GTGround.TURF.block().get()));
                if (hasSand && biome.is(Biomes.RIVER)) {
                    sand += around(level, pos, state -> GTGround.BLACK_SANDS.stream().anyMatch(kind -> state.is(kind.block().get())));
                }
            }
            assertTrue(turf > 100, turf + " blocks of turf");
            assertTrue(sand > 100, sand + " blocks of black sand");
        });
    }

    private static int around(ServerLevel level, ChunkPos middle, Predicate<BlockState> predicate) {
        int found = 0;
        for (ChunkPos pos : ChunkPos.rangeClosed(middle, 1).toList()) {
            ChunkAccess chunk = level.getChunk(pos.x, pos.z);
            for (BlockPos block : BlockPos.betweenClosed(pos.getBlockAt(0, 45, 0), pos.getBlockAt(15, 70, 15))) if (predicate.test(chunk.getBlockState(block))) found++;
        }
        return found;
    }

    @Test
    void theNetherHasClayCrystalsAndLava(MinecraftServer server) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        int chunks = 0;
        int clay = 0;
        int withCrystals = 0;
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                ChunkAccess chunk = nether.getChunk(x, z);
                chunks++;
                int crystals = 0;
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getBlockAt(0, 0, 0), chunk.getPos().getBlockAt(15, 127, 15))) {
                    BlockState state = chunk.getBlockState(pos);
                    if (state.is(GTGround.RED_CLAY.block().get())) {
                        assertTrue(pos.getY() == 33 || pos.getY() == 34, pos.toString());
                        clay++;
                    }
                    if (GTGround.isCrystal(state)) {
                        assertTrue(pos.getY() > 27, pos.toString());
                        crystals++;
                    }
                    assertTrue(!(state.getBlock() instanceof WaterlikeBlock));
                }
                if (crystals > 0) withCrystals++;
            }
        }
        // Half of all chunks try, but only over the sea of lava and with a high ceiling.
        assertTrue(withCrystals > chunks / 20 && withCrystals < chunks / 2, withCrystals + " of " + chunks);
        // One in eight cells of the noise has clay, so a small area can have none.
        assertTrue(clay < chunks * 512, clay + " blocks of clay");
        assertTrue(BuiltInRegistries.BLOCK.getKey(GTGround.RED_CLAY.block().get()).equals(GregTech.id("ground/red_clay")));
    }

    @Test
    void coltanIsInOnePlace(MinecraftServer server) {
        Terrain.inTerrain(server, "coltan", level -> {
            BlockPos center = ColtanGenerator.center(level.getSeed());
            assertTrue(Math.abs(center.getX()) < 6000 && Math.abs(center.getZ()) < 6000);
            ChunkPos middle = new ChunkPos(center);
            Map<Boolean, Integer> near = tantalum(level, middle);
            assertTrue(near.getOrDefault(false, 0) >= 10 && near.getOrDefault(true, 0) >= 10, near.toString());
            Map<Boolean, Integer> farther = tantalum(level, new ChunkPos(middle.x + 15, middle.z));
            assertTrue(farther.getOrDefault(false, 0) >= 10 && !farther.containsKey(true), farther.toString());
            assertEquals(Map.of(), tantalum(level, new ChunkPos(middle.x + 40, middle.z)));
        });
    }

    /** Small and large ores of coltan and its relatives between the heights of the original. */
    private static Map<Boolean, Integer> tantalum(ServerLevel level, ChunkPos pos) {
        Map<Boolean, Integer> found = new HashMap<>();
        Terrain.count(level.getChunk(pos.x, pos.z), 20, 39).forEach((block, amount) -> {
            String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
            if (path.matches("(small_)?ore/.*/(coltan|columbite|tantalite)")) found.merge(!path.startsWith("small"), amount, Integer::sum);
        });
        return found;
    }

    @Test
    void rocksOfTheNetherDependOnTheGround(MinecraftServer server) {
        Random random = new Random(1);
        Map<String, Integer> onNetherrack = new HashMap<>();
        for (int i = 0; i < 24_000; i++) {
            ItemStack stack = NetherRockGenerator.choose(Blocks.NETHERRACK.defaultBlockState(), random);
            assertTrue(!stack.isEmpty());
            onNetherrack.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), 1, Integer::sum);
        }
        assertEquals(6000, onNetherrack.get("minecraft:flint"), 300, onNetherrack.toString());
        assertEquals(8000, onNetherrack.get("gregtech:rock_gt/blackstone"), 300, onNetherrack.toString());
        assertTrue(IntStream.range(0, 200).mapToObj(i -> NetherRockGenerator.choose(Blocks.GRAVEL.defaultBlockState(), random))
                .filter(stack -> stack.is(Items.FLINT)).count() > 80);
    }
}
