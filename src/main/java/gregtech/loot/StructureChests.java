package gregtech.loot;

import gregtech.GregTech;
import gregtech.machine.storage.ChestBlock;
import gregtech.machine.storage.DungeonLoot;
import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

/**
 * The original puts a chest of its own, trapped, in the place of every vanilla chest of dungeons, temples, strongholds and
 * village smithies, with the same treasure. Mineshafts keep their minecarts, and bonus chests and dispensers stay as
 * they are. Structures newer than 1.7.10 have none of these kinds of chests, so nothing changes in them.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class StructureChests {
    /** Which chest of the original takes the place of a vanilla chest with this treasure. */
    private static final Map<ResourceKey<LootTable>, Integer> REPLACED = DungeonLoot.VANILLA.stream()
            .filter(kind -> OldChests.named(kind.oldName()).map(OldChests.Kind::replacedByChest).isPresent())
            .collect(Collectors.toUnmodifiableMap(DungeonLoot.Kind::table, kind -> OldChests.named(kind.oldName()).orElseThrow().replacedByChest()));
    private static final Map<ServerLevel, Queue<BlockPos>> WAITING = new WeakHashMap<>();

    private StructureChests() {}


    /** The chest that takes the place of a vanilla one with this treasure, if any does. */
    public static Optional<ChestBlock> replacementFor(ResourceKey<LootTable> table) {
        Integer id = REPLACED.get(table);
        if (id == null) return Optional.empty();
        return GTStorage.chests().stream().map(chest -> chest.get()).filter(chest -> chest.definition().id() == id).findFirst();
    }

    /** Only new chunks have chests that nobody has opened. Blocks change at the end of the tick, when it is safe. */
    @SubscribeEvent
    static void onLoad(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (BlockEntity found : chunk.getBlockEntities().values()) {
            if (isReplaced(found)) {
                synchronized (WAITING) {
                    WAITING.computeIfAbsent(level, any -> new ArrayDeque<>()).add(found.getBlockPos());
                }
            }
        }
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Queue<BlockPos> waiting;
        synchronized (WAITING) {
            waiting = WAITING.remove(level);
        }
        if (waiting != null) waiting.forEach(pos -> replace(level, pos));
    }

    /** Only chests of vanilla itself that nobody has opened yet. */
    private static boolean isReplaced(BlockEntity found) {
        return found.getClass() == ChestBlockEntity.class && found.getBlockState().is(Blocks.CHEST)
                && ((ChestBlockEntity) found).getLootTable() != null && REPLACED.containsKey(((ChestBlockEntity) found).getLootTable());
    }

    /** @return whether a chest of the original is there now */
    public static boolean replace(ServerLevel level, BlockPos pos) {
        BlockEntity found = level.getBlockEntity(pos);
        if (found == null || !isReplaced(found)) return false;
        ChestBlockEntity vanilla = (ChestBlockEntity) found;
        ResourceKey<LootTable> table = vanilla.getLootTable();
        long seed = vanilla.getLootTableSeed();
        Optional<ChestBlock> chest = replacementFor(table);
        if (chest.isEmpty()) return false;
        Direction facing = found.getBlockState().getValue(net.minecraft.world.level.block.ChestBlock.FACING);
        // Nothing may fall out of the old one.
        vanilla.setLootTable(null);
        BlockState state = chest.get().defaultBlockState().setValue(chest.get().facingProperty(), facing);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (!(level.getBlockEntity(pos) instanceof gregtech.machine.storage.ChestBlockEntity replacement)) return false;
        replacement.setLoot(new SeededContainerLoot(table, seed));
        replacement.setTrapped(true);
        return true;
    }
}
