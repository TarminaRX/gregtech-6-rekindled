package gregtech.worldgen.dungeon;

import com.mojang.datafixers.util.Pair;
import gregtech.GregTech;
import gregtech.ServerWorldExtension;
import gregtech.TerrainLevel;
import gregtech.machine.storage.ChestBlockEntity;
import gregtech.machine.storage.SafeBlockEntity;
import gregtech.machine.storage.shelf.BookshelfBlockEntity;
import gregtech.registry.GTPaint;
import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Dungeons in chunks that the game generates itself. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
@Timeout(600)
class DungeonGenerationTest {
    private static final ResourceKey<Structure> DUNGEON = ResourceKey.create(Registries.STRUCTURE, GregTech.id("dungeon"));

    /** A dungeon near the origin, with all its chunks generated in the given order of cells. */
    private record Generated(ServerLevel level, DungeonBuilder.Plan plan, ChunkPos start, long nanos, int chunks) {
        Dungeon dungeon() {
            return plan.dungeon();
        }

        BlockPos corner(int roomX, int roomZ) {
            return new BlockPos(dungeon().originX() + roomX * 16, dungeon().y(), dungeon().originZ() + roomZ * 16);
        }
    }

    /**
     * The test server generates no structures. This turns them on while a test runs, and off again for all other tests.
     */
    private static AutoCloseable structures(MinecraftServer server) throws ReflectiveOperationException {
        java.lang.reflect.Field options = net.minecraft.world.level.storage.PrimaryLevelData.class.getDeclaredField("worldOptions");
        options.setAccessible(true);
        Object data = server.getWorldData();
        net.minecraft.world.level.levelgen.WorldOptions before = (net.minecraft.world.level.levelgen.WorldOptions) options.get(data);
        options.set(data, before.withStructures(true));
        return () -> options.set(data, before);
    }

    private static ChunkPos nearestStart(ServerLevel level) {
        Holder<Structure> dungeon = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(DUNGEON);
        Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(dungeon), BlockPos.ZERO, 100, false);
        assertNotNull(found, "No dungeon found");
        return new ChunkPos(found.getFirst());
    }

    private static Generated generate(ServerLevel level, boolean reversed) {
        ChunkPos start = nearestStart(level);
        DungeonBuilder.Plan plan = DungeonPlans.get(level.getSeed(), start.x, start.z);
        Dungeon dungeon = plan.dungeon();
        List<ChunkPos> chunks = new ArrayList<>();
        for (int i = 0; i < dungeon.width(); i++) for (int j = 0; j < dungeon.depth(); j++) chunks.add(new ChunkPos(dungeon.chunkX(i), dungeon.chunkZ(j)));
        if (reversed) Collections.reverse(chunks);
        long before = System.nanoTime();
        for (ChunkPos chunk : chunks) level.getChunk(chunk.x, chunk.z);
        return new Generated(level, plan, start, System.nanoTime() - before, chunks.size());
    }

    /** What the plan puts where, read against the finished world. */
    private static Map<BlockPos, OldPlacement> expected(Generated generated) {
        Recording recording = new Recording(generated.level(), generated.dungeon());
        for (DungeonBuilder.Piece piece : generated.plan().pieces()) DungeonBuilder.place(generated.dungeon(), piece, recording, DungeonPlans.OPTIONS);
        return recording.placed;
    }

    @Test
    void dungeonsAreWhereTheOriginalPutsThemAndLocateFindsThem(MinecraftServer server) throws Exception {
        AutoCloseable on = structures(server);
        ServerLevel level = TerrainLevel.create(server, "dungeon_locate");
        try (on) {
            ChunkPos start = nearestStart(level);
            assertTrue(DungeonLayout.isCandidate(start.x, start.z), start.toString());
            level.getChunk(start.x, start.z);
            Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(DUNGEON);
            StructureStart found = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(start, 0), structure,
                    level.getChunk(start.x, start.z));
            assertNotNull(found);
            assertTrue(found.isValid());
            assertEquals(DungeonPlans.get(level.getSeed(), start.x, start.z).pieces().size(), found.getPieces().size());
            // Saved with its chunk, it comes back with every piece where it was.
            var context = net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(level);
            CompoundTag saved = found.createTag(context, start);
            StructureStart loaded = StructureStart.loadStaticStart(context, saved, level.getSeed());
            assertNotNull(loaded);
            assertEquals(found.getPieces().size(), loaded.getPieces().size());
            for (int i = 0; i < found.getPieces().size(); i++) {
                assertEquals(found.getPieces().get(i).getBoundingBox(), loaded.getPieces().get(i).getBoundingBox());
                CompoundTag piece = loaded.getPieces().get(i).createTag(context);
                assertEquals(found.getPieces().get(i).createTag(context), piece);
            }
            // Close to the origin there are none, as in the original.
            assertFalse(DungeonLayout.isCandidate(5, 5));
            assertFalse(DungeonLayout.isCandidate(-6, 16));
            assertTrue(DungeonLayout.isCandidate(27, 5));
        } finally {
            TerrainLevel.close(level);
        }
    }

    @Test
    void theWorldHoldsWhatThePlanSays(MinecraftServer server) throws Exception {
        List<String> warnings = new ArrayList<>();
        AbstractAppender appender = new AbstractAppender("dungeon-warnings", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                if (event.getLevel().isMoreSpecificThan(Level.WARN) && event.getMessage().getFormattedMessage().toLowerCase().contains("block entit")) {
                    warnings.add(event.getMessage().getFormattedMessage());
                }
            }
        };
        appender.start();
        Logger root = (Logger) LogManager.getRootLogger();
        root.addAppender(appender);
        AutoCloseable on = structures(server);
        ServerLevel level = TerrainLevel.create(server, "dungeon_contents");
        try (on) {
            Generated generated = generate(level, false);
            root.removeAppender(appender);
            assertEquals(List.of(), warnings);
            // As many chunks near the origin, where there are no dungeons, for comparison.
            long before = System.nanoTime();
            for (int i = 0; i < generated.chunks(); i++) level.getChunk(i % 8, i / 8);
            long plain = System.nanoTime() - before;
            GregTech.LOGGER.info("Dungeon of {} pieces at {}: {} ms for {} chunks, {} ms for as many without", generated.plan().pieces().size(),
                    generated.start(), generated.nanos() / 1_000_000, generated.chunks(), plain / 1_000_000);

            Map<BlockPos, OldPlacement> expected = expected(generated);
            int blocks = 0, wrongBlocks = 0;
            List<String> problems = new ArrayList<>();
            for (Map.Entry<BlockPos, OldPlacement> entry : expected.entrySet()) {
                BlockPos pos = entry.getKey();
                BlockState state = level.getBlockState(pos);
                switch (entry.getValue()) {
                    case OldPlacement.Machine machine -> {
                        Block block = machine.id() == 14999 ? gregtech.registry.GTPowerItems.zpm().getBlock() : OldMachines.blockOf(machine.id());
                        if (block == null) continue;
                        if (!state.is(block)) {
                            problems.add(pos + " " + machine + " but " + state);
                            continue;
                        }
                        checkMachine(level, pos, machine, generated.dungeon(), problems);
                    }
                    case OldPlacement.Block old -> {
                        BlockState wanted = OldBlockStates.of(old.name(), old.meta());
                        if (wanted == null || isLater(state) || pos.getY() > generated.dungeon().y() + 8 || pos.getY() < generated.dungeon().y() - 3) continue;
                        blocks++;
                        if (!state.is(wanted.getBlock())) {
                            wrongBlocks++;
                            if (wrongBlocks < 20) problems.add(pos + " " + old + " but " + state);
                        }
                    }
                    default -> {}
                }
            }
            assertTrue(wrongBlocks * 100 <= blocks, wrongBlocks + " of " + blocks + " blocks differ");
            assertEquals(List.of(), problems.stream().filter(problem -> !problem.contains("OldPlacement$Block")).toList());

            checkKeys(generated);
            checkWays(generated);
            checkSaving(generated);
        } finally {
            root.removeAppender(appender);
            TerrainLevel.close(level);
        }
    }

    private static void checkMachine(ServerLevel level, BlockPos pos, OldPlacement.Machine machine, Dungeon dungeon, List<String> problems) {
        BlockEntity entity = level.getBlockEntity(pos);
        OldTag data = machine.data();
        if (data.getInt(DungeonRoom.NBT_PAINTED) != 0 && gregtech.paint.Paintables.contains(level.getBlockState(pos).getBlock())) {
            if (entity == null || !entity.hasData(GTPaint.PAINT) || entity.getData(GTPaint.PAINT).color() != (data.getInt(DungeonRoom.NBT_COLOR) & 0xFFFFFF)) {
                problems.add(pos + " has no paint: " + machine);
            }
        }
        if (data.has(DungeonRoom.LOOT) && entity instanceof gregtech.machine.storage.ContainerBlockEntity container && !container.hasLoot()) {
            problems.add(pos + " has no treasure: " + machine);
        }
        if (data.get(DungeonRoom.NBT_KEY) instanceof OldTag.KeyNumber key && entity instanceof SafeBlockEntity safe) {
            CompoundTag saved = safe.saveWithoutMetadata(level.registryAccess());
            if (saved.getLong("key") != dungeon.keyNumbers()[key.index()]) problems.add(pos + " has the wrong key: " + saved);
        }
        if ((data.has(DungeonRoom.LOOT_FRONT) || data.has(DungeonRoom.LOOT_BACK)) && entity instanceof BookshelfBlockEntity shelf && !shelf.hasLoot()) {
            problems.add(pos + " has no books to come: " + machine);
        }
        if (data.has(DungeonRoom.NBT_INV_LIST) && entity != null && !data.getList(DungeonRoom.NBT_INV_LIST).isEmpty() && stacks(level, entity).isEmpty()) {
            problems.add(pos + " is empty: " + machine);
        }
    }

    /** Everything in the inventory that a block entity saves. */
    private static List<ItemStack> stacks(ServerLevel level, BlockEntity entity) {
        CompoundTag saved = entity.saveWithoutMetadata(level.registryAccess());
        List<ItemStack> stacks = new ArrayList<>();
        for (String name : new String[] {"inventory", "slots"}) {
            if (!saved.contains(name)) continue;
            ItemStackHandler handler = new ItemStackHandler(saved.getCompound(name).getInt("Size"));
            handler.deserializeNBT(level.registryAccess(), saved.getCompound(name));
            for (int slot = 0; slot < handler.getSlots(); slot++) if (!handler.getStackInSlot(slot).isEmpty()) stacks.add(handler.getStackInSlot(slot));
        }
        if (saved.contains("contents")) stacks.add(new ItemStack(Blocks.STONE));
        return stacks;
    }

    /** Every locked safe has its key somewhere in the dungeon, and only that key opens it. */
    private static void checkKeys(Generated generated) {
        ServerLevel level = generated.level();
        Map<Long, ItemStack> keys = new HashMap<>();
        List<SafeBlockEntity> safes = new ArrayList<>();
        for (BlockEntity entity : entities(generated)) {
            for (ItemStack stack : stacks(level, entity)) {
                Long number = stack.get(GTStorage.KEY_NUMBER.get());
                if (number != null) keys.put(number, stack);
            }
            if (entity instanceof SafeBlockEntity safe && safe.saveWithoutMetadata(level.registryAccess()).contains("key")) safes.add(safe);
        }
        assertFalse(safes.isEmpty(), "No locked safes");
        for (SafeBlockEntity safe : safes) {
            long number = safe.saveWithoutMetadata(level.registryAccess()).getLong("key");
            ItemStack key = keys.get(number);
            assertNotNull(key, "No key for the safe at " + safe.getBlockPos());
            for (ItemStack other : keys.values()) {
                if (other == key) continue;
                turn(level, safe, other.copy());
                assertFalse(safe.getBlockState().getValue(gregtech.machine.storage.SafeBlock.OPEN), "Another key opened " + safe.getBlockPos());
            }
            turn(level, safe, key.copy());
            assertTrue(level.getBlockState(safe.getBlockPos()).getValue(gregtech.machine.storage.SafeBlock.OPEN), "Its key did not open " + safe.getBlockPos());
            turn(level, safe, key.copy());
        }
    }

    private static void turn(ServerLevel level, SafeBlockEntity safe, ItemStack key) {
        BlockPos pos = safe.getBlockPos();
        key.getItem().onItemUseFirst(key, new UseOnContext(level, null, InteractionHand.MAIN_HAND, key,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    /** Those of the dungeon's chunks, also of other structures. */
    private static List<BlockEntity> entities(Generated generated) {
        List<BlockEntity> entities = new ArrayList<>();
        Dungeon dungeon = generated.dungeon();
        for (int i = 0; i < dungeon.width(); i++) for (int j = 0; j < dungeon.depth(); j++) {
            entities.addAll(generated.level().getChunk(dungeon.chunkX(i), dungeon.chunkZ(j)).getBlockEntities().values());
        }
        return entities;
    }

    /** From the entrance through doorways, doors and corridors to every chunk of the dungeon. */
    private static void checkWays(Generated generated) {
        ServerLevel level = generated.level();
        Dungeon dungeon = generated.dungeon();
        int y = dungeon.y() + 1;
        BlockPos entrance = null;
        for (DungeonBuilder.Piece piece : generated.plan().pieces()) if (piece.kind() instanceof Entrance) entrance = generated.corner(piece.roomX(), piece.roomZ()).offset(7, 1, 7);
        assertNotNull(entrance);
        // Up the stairs to the open sky.
        assertTrue(level.canSeeSky(entrance.offset(0, 1, 2)) || reachesSky(level, entrance), "The entrance does not lead up");

        Set<BlockPos> seen = new HashSet<>();
        Queue<BlockPos> next = new ArrayDeque<>();
        next.add(entrance.atY(y));
        BoundingBox area = new BoundingBox(dungeon.originX(), y, dungeon.originZ(), dungeon.originX() + dungeon.width() * 16 - 1, y, dungeon.originZ() + dungeon.depth() * 16 - 1);
        while (!next.isEmpty()) {
            BlockPos pos = next.remove();
            if (!area.isInside(pos) || !seen.add(pos) || !isWalkable(level, pos, dungeon)) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) next.add(pos.relative(side));
        }
        for (DungeonBuilder.Piece piece : generated.plan().pieces()) {
            BlockPos corner = generated.corner(piece.roomX(), piece.roomZ()).atY(y);
            boolean reached = false;
            for (int x = 0; x < 16 && !reached; x++) for (int z = 0; z < 16 && !reached; z++) reached = seen.contains(corner.offset(x, 0, z));
            assertTrue(reached, piece.kindName() + " at " + corner + " cannot be reached");
        }
    }

    private static boolean reachesSky(ServerLevel level, BlockPos entrance) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (level.canSeeSky(entrance.offset(x, 0, z))) return true;
        for (int y = 0; y < 200; y++) {
            BlockPos pos = entrance.offset(-3, y, 0);
            if (level.getBlockState(pos).isAir() && level.canSeeSky(pos)) return true;
        }
        return false;
    }

    /** Where somebody can stand or walk through: open at both heights, or a door. Piston doors count as open. */
    private static boolean isWalkable(ServerLevel level, BlockPos feet, Dungeon dungeon) {
        for (BlockPos pos : List.of(feet, feet.above())) {
            BlockState state = level.getBlockState(pos);
            if (state.getCollisionShape(level, pos).isEmpty() || state.getBlock() instanceof DoorBlock) continue;
            if (state.is(gregtech.worldgen.dungeon.OldBlockStates.of(Originals.CONCRETE, dungeon.color()).getBlock())) continue;
            if (pos == feet && state.getCollisionShape(level, pos).max(Direction.Axis.Y) <= 0.5) continue;
            return false;
        }
        return true;
    }

    /** Everything that a block entity has arrives as it was after saving and loading. */
    private static void checkSaving(Generated generated) {
        ServerLevel level = generated.level();
        int checked = 0;
        for (BlockEntity entity : entities(generated)) {
            CompoundTag saved = entity.saveWithFullMetadata(level.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), saved, level.registryAccess());
            assertNotNull(loaded, entity.getBlockPos().toString());
            assertEquals(saved, loaded.saveWithFullMetadata(level.registryAccess()), entity.getBlockPos().toString());
            if (entity.hasData(GTPaint.PAINT)) {
                assertTrue(loaded.hasData(GTPaint.PAINT), "Paint is lost at " + entity.getBlockPos());
                checked++;
            }
        }
        assertTrue(checked > 0, "No paint anywhere");
    }

    @Test
    void chunksInAnotherOrderGiveTheSameDungeon(MinecraftServer server) throws Exception {
        AutoCloseable on = structures(server);
        ServerLevel one = TerrainLevel.create(server, "dungeon_forwards");
        ServerLevel other = TerrainLevel.create(server, "dungeon_backwards");
        try (on) {
            Generated forwards = generate(one, false);
            Generated backwards = generate(other, true);
            Map<BlockPos, OldPlacement> expected = expected(forwards);
            int compared = 0;
            List<String> problems = new ArrayList<>();
            for (Map.Entry<BlockPos, OldPlacement> entry : expected.entrySet()) {
                BlockPos pos = entry.getKey();
                BlockState a = one.getBlockState(pos), b = other.getBlockState(pos);
                // Ores and rocks of other generators come after the dungeon, wherever they find stone.
                if (isLater(a) || isLater(b)) continue;
                if (!a.equals(b)) problems.add(pos + " " + entry.getValue() + ": " + a + " but " + b);
                BlockEntity first = one.getBlockEntity(pos), second = other.getBlockEntity(pos);
                if (first != null && (second == null || !first.saveWithoutMetadata(one.registryAccess()).equals(second.saveWithoutMetadata(other.registryAccess())))) {
                    problems.add(pos + " " + entry.getValue() + ": " + first.saveWithoutMetadata(one.registryAccess()) + " but "
                            + (second == null ? null : second.saveWithoutMetadata(other.registryAccess())));
                }
                compared++;
            }
            assertEquals(List.of(), problems.subList(0, Math.min(30, problems.size())), problems.size() + " differences");
            assertTrue(compared > 10000, compared + " blocks");
        } finally {
            TerrainLevel.close(one);
            TerrainLevel.close(other);
        }
    }

    /** What other generators put into the dungeon after it was built: ores in its rock, and rocks on its floors, as in the original. */
    private static boolean isLater(BlockState state) {
        return state.getBlock() instanceof gregtech.block.OreBlock || state.is(gregtech.registry.GTPlacedRocks.ROCK.get());
    }

    @Test
    void chestsOfDungeonsStayTheOriginals(MinecraftServer server) throws Exception {
        AutoCloseable on = structures(server);
        ServerLevel level = TerrainLevel.create(server, "dungeon_chests");
        try (on) {
            Generated generated = generate(level, false);
            int chests = 0;
            Map<BlockPos, OldPlacement> planned = expected(generated);
            for (BlockEntity entity : entities(generated)) {
                if (!planned.containsKey(entity.getBlockPos())) continue;
                assertFalse(entity instanceof net.minecraft.world.level.block.entity.ChestBlockEntity, "A chest of vanilla at " + entity.getBlockPos());
                if (entity instanceof ChestBlockEntity) chests++;
            }
            assertTrue(chests > 0 || generated.plan().pieces().stream().noneMatch(piece -> piece.kind() instanceof Workshop || piece.kind() instanceof FishFarm),
                    "No chests");
        } finally {
            TerrainLevel.close(level);
        }
    }

    /** Writes down what the plan puts where, and asks the finished world everything else. */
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
