package gregtech.worldgen.dungeon;

import gregtech.GregTech;
import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every kind of chunk of a dungeon by itself, placed into a world, with what it is made of. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
@Timeout(300)
class DungeonPiecesInWorldTest {
    /** Far away from everything else that tests build. */
    private static final int FAR = 3000;

    /** A plan of a dungeon with every kind of chunk, by kind, from the first seeds that have them. */
    private static Map<String, Pair> everyKind() {
        Map<String, Pair> kinds = new TreeMap<>();
        for (long seed = 1; kinds.size() < 15 && seed < 2000; seed++) {
            int chunk = FAR + (int) seed * DungeonLayout.GRID;
            DungeonBuilder.Plan plan = DungeonBuilder.plan(seed, chunk, FAR, DungeonPlans.OPTIONS);
            for (DungeonBuilder.Piece piece : plan.pieces()) kinds.putIfAbsent(piece.kindName(), new Pair(plan, piece));
        }
        assertEquals(15, kinds.size(), kinds.keySet().toString());
        return kinds;
    }

    private record Pair(DungeonBuilder.Plan plan, DungeonBuilder.Piece piece) {
        BlockPos corner() {
            Dungeon dungeon = plan.dungeon();
            return new BlockPos(dungeon.originX() + piece.roomX() * 16, dungeon.y(), dungeon.originZ() + piece.roomZ() * 16);
        }
    }

    /** Builds a piece chunk by chunk, as the game would, and says how long each chunk took. */
    private static long place(ServerLevel level, Pair pair) {
        int reach = pair.piece().reachesNeighbours() ? 1 : 0;
        BlockPos corner = pair.corner();
        long nanos = 0;
        for (int dx = -reach; dx <= reach; dx++) for (int dz = -reach; dz <= reach; dz++) {
            ChunkPos chunk = new ChunkPos((corner.getX() >> 4) + dx, (corner.getZ() >> 4) + dz);
            level.getChunk(chunk.x, chunk.z);
            BoundingBox box = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(), chunk.getMaxBlockX(),
                    level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
            long before = System.nanoTime();
            LevelCanvas canvas = new LevelCanvas(level, box, pair.plan().dungeon());
            DungeonBuilder.place(pair.plan().dungeon(), pair.piece(), canvas, DungeonPlans.OPTIONS);
            canvas.finish();
            nanos += System.nanoTime() - before;
        }
        return nanos / ((2L * reach + 1) * (2L * reach + 1));
    }

    @Test
    void everyKindOfChunkIsBuiltOfWhatItShouldBe(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Map<String, Long> times = new LinkedHashMap<>();
        Map<String, List<String>> missing = new TreeMap<>();
        for (Map.Entry<String, Pair> entry : everyKind().entrySet()) {
            Pair pair = entry.getValue();
            times.put(entry.getKey(), place(level, pair) / 1000);
            // What the plan put there, and what the world has.
            Recording recording = new Recording(level, pair.plan().dungeon());
            DungeonBuilder.place(pair.plan().dungeon(), pair.piece(), recording, DungeonPlans.OPTIONS);
            int machines = 0;
            for (Map.Entry<BlockPos, OldPlacement> placed : recording.placed.entrySet()) {
                BlockPos pos = placed.getKey();
                BlockState state = level.getBlockState(pos);
                switch (placed.getValue()) {
                    case OldPlacement.Block block -> {
                        BlockState wanted = OldBlockStates.of(block.name(), block.meta());
                        if (wanted == null) missing.computeIfAbsent(entry.getKey(), any -> new ArrayList<>()).add(block.name() + ":" + block.meta());
                    }
                    case OldPlacement.Machine machine -> {
                        if (machine.id() != 14999 && OldMachines.blockOf(machine.id()) == null) {
                            missing.computeIfAbsent(entry.getKey(), any -> new ArrayList<>()).add("machine " + machine.id());
                            continue;
                        }
                        machines++;
                        BlockEntity entity = level.getBlockEntity(pos);
                        if (entity != null) {
                            CompoundTag saved = entity.saveWithFullMetadata(level.registryAccess());
                            BlockEntity loaded = BlockEntity.loadStatic(pos, state, saved, level.registryAccess());
                            assertNotNull(loaded, pos.toString());
                            assertEquals(saved, loaded.saveWithFullMetadata(level.registryAccess()), entry.getKey() + " " + machine);
                        }
                    }
                    default -> {}
                }
            }
            if (entry.getKey().equals("Workshop") || entry.getKey().equals("StorageRoom")) assertTrue(machines > 10, entry.getKey() + " has no machines");
            if (entry.getKey().equals("BedrockMiningRoom")) {
                // The shaft goes down to the ore in the bedrock of today's world, with dynamite above it.
                BlockPos corner = pair.corner().atY(level.getMinBuildHeight());
                int ores = 0;
                for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(15, 0, 15))) if (level.getBlockState(pos).getBlock() instanceof gregtech.block.OreBlock) ores++;
                assertTrue(ores > 0, "No ore in the bedrock below the mining room");
                assertTrue(level.getBlockState(corner.offset(6, 3, 6)).getBlock() instanceof gregtech.block.explosive.DynamiteBlock, "No dynamite at the bottom");
                assertTrue(level.getBlockState(corner.offset(8, 10, 8)).isAir(), "The shaft is not open");
            }
        }
        Map<String, TreeSet<String>> unique = new TreeMap<>();
        missing.forEach((kind, list) -> unique.put(kind, new TreeSet<>(list)));
        GregTech.LOGGER.info("Microseconds per chunk: {}", times);
        assertEquals(Map.of(), unique, "Blocks that do not exist");
        assertEquals(Set.of(), DungeonStacks.missing(), "Items that do not exist");
        // Into a world that is running, with light and neighbours to update. In new chunks it is much cheaper, see DungeonGenerationTest.
        for (Map.Entry<String, Long> time : times.entrySet()) assertTrue(time.getValue() < 1_000_000, time.toString());
    }

    @Test
    void pistonDoorsOpenWithTheirCrank(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Pair vault = everyKind().get("StorageRoom");
        place(level, vault);
        BlockPos corner = vault.corner();
        TestLevels.loadEntities(level, corner);
        // The door is on the side where the vault is open.
        Dungeon dungeon = vault.plan().dungeon();
        int roomX = vault.piece().roomX(), roomZ = vault.piece().roomZ();
        byte[][] layout = dungeon.layout();
        BlockPos crank, door;
        if (layout[roomX + 1][roomZ] != 0) {crank = corner.offset(11, 2, 9); door = corner.offset(13, 1, 7);}
        else if (layout[roomX - 1][roomZ] != 0) {crank = corner.offset(4, 2, 6); door = corner.offset(2, 1, 7);}
        else if (layout[roomX][roomZ + 1] != 0) {crank = corner.offset(6, 2, 11); door = corner.offset(7, 1, 13);}
        else {crank = corner.offset(9, 2, 4); door = corner.offset(7, 1, 2);}
        BlockState closed = level.getBlockState(door);
        assertFalse(closed.isAir(), "No door at " + door);

        for (int tick = 0; tick < 20; tick++) level.tick(() -> true);
        assertEquals(closed.getBlock(), level.getBlockState(door).getBlock(), "The door opened by itself");
        int extended = 0;
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(0, 1, 0), corner.offset(15, 2, 15))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED)) extended++;
        }
        assertEquals(4, extended, "The pistons should hold the door, once the torches are lit");

        // Somebody turns the crank, from beside it.
        net.minecraft.server.level.ServerPlayer player = FakePlayerFactory.getMinecraft(level);
        player.setPos(Vec3.atCenterOf(crank));
        player.gameMode.useItemOn(player, level, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(crank), Direction.UP, crank, false));
        for (int tick = 0; tick < 10; tick++) level.tick(() -> true);
        assertFalse(level.getBlockState(door).is(closed.getBlock()), "The crank does not open the door");
        // Nobody turns it any more, and the door closes again.
        player.setPos(Vec3.atCenterOf(crank).add(0, 100, 0));
        for (int tick = 0; tick < 10; tick++) level.tick(() -> true);
        assertEquals(closed.getBlock(), level.getBlockState(door).getBlock(), "The door stays open");
    }

    /** Writes down what the plan puts where, and asks the world everything else. */
    private static final class Recording implements DungeonCanvas {
        final Map<BlockPos, OldPlacement> placed = new HashMap<>();
        private final LevelCanvas world;

        Recording(ServerLevel level, Dungeon dungeon) {
            world = new LevelCanvas(level, BoundingBox.infinite(), dungeon);
        }

        @Override public void set(int x, int y, int z, OldPlacement placement) {placed.put(new BlockPos(x, y, z), placement);}
        @Override public boolean isOpaque(int x, int y, int z) {return world.isOpaque(x, y, z);}
        @Override public boolean isWeak(int x, int y, int z) {return world.isWeak(x, y, z);}
        @Override public boolean isUnbreakable(int x, int y, int z) {return world.isUnbreakable(x, y, z);}
        @Override public boolean isLiquid(int x, int y, int z) {return world.isLiquid(x, y, z);}
        @Override public boolean canSeeSky(int x, int y, int z) {return world.canSeeSky(x, y, z);}
        @Override public boolean isOpenOrWood(int x, int y, int z) {return world.isOpenOrWood(x, y, z);}
        @Override public int bottom() {return world.bottom();}
        @Override public int top() {return world.top();}
    }
}
