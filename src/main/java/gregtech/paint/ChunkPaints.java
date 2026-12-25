package gregtech.paint;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.registry.GTPaint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The paint on blocks of a chunk that have no block entity, such as faucets, taps and scaffolds. Everything in the original
 * had one. A chunk without such paint has no object of this kind.
 *
 * <p>Must not be modified.
 */
public record ChunkPaints(Map<Long, Entry> entries) {
    /** @param block what was painted, because nobody tells for sure when it is gone */
    record Entry(Block block, Paint paint) {}

    private record Saved(long pos, Block block, Paint paint) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("pos").forGetter(Saved::pos), BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Saved::block),
                Paint.CODEC.fieldOf("paint").forGetter(Saved::paint)).apply(instance, Saved::new));
    }

    public static final Codec<ChunkPaints> CODEC = Saved.CODEC.listOf().xmap(ChunkPaints::load, ChunkPaints::save);
    private static final ChunkPaints NONE = new ChunkPaints(Map.of());

    /** What clients know. The threads that draw chunks cannot see the chunk itself. */
    private static final Map<Long, Paint> SHOWN = new ConcurrentHashMap<>();
    private static volatile boolean isUsed;

    private static ChunkPaints load(List<Saved> saved) {
        isUsed = true;
        Map<Long, Entry> entries = new HashMap<>();
        for (Saved entry : saved) entries.put(entry.pos, new Entry(entry.block, entry.paint));
        return new ChunkPaints(entries);
    }

    private List<Saved> save() {
        return entries.entrySet().stream().map(entry -> new Saved(entry.getKey(), entry.getValue().block, entry.getValue().paint)).toList();
    }

    /** Whether this game has seen any yet. */
    static boolean isUsed() {
        return isUsed;
    }

    /** What clients see at a place. */
    static @Nullable Paint shownAt(BlockPos pos) {
        return SHOWN.isEmpty() ? null : SHOWN.get(pos.asLong());
    }

    static @Nullable Entry find(@Nullable LevelChunk chunk, BlockPos pos) {
        ChunkPaints paints = isUsed && chunk != null ? chunk.getExistingDataOrNull(GTPaint.CHUNK_PAINTS.get()) : null;
        return paints == null ? null : paints.entries.get(pos.asLong());
    }

    /** On the server only. */
    static void set(LevelChunk chunk, BlockPos pos, @Nullable Entry entry) {
        ChunkPaints before = chunk.getExistingDataOrNull(GTPaint.CHUNK_PAINTS.get());
        if (before == null && entry == null) return;
        isUsed = true;
        Map<Long, Entry> entries = new HashMap<>(before == null ? Map.of() : before.entries);
        if (entry == null) entries.remove(pos.asLong());
        else entries.put(pos.asLong(), entry);
        chunk.setData(GTPaint.CHUNK_PAINTS, entries.isEmpty() ? NONE : new ChunkPaints(entries));
        chunk.syncData(GTPaint.CHUNK_PAINTS);
        // Clients have to hear that nothing is left before it is gone, or they would go on drawing the last one.
        if (entries.isEmpty()) chunk.removeData(GTPaint.CHUNK_PAINTS);
        chunk.setUnsaved(true);
    }

    /** For clients that leave a chunk, or get it anew. Its paint always comes after the chunk itself. */
    static void forget(ChunkPos chunk) {
        if (!SHOWN.isEmpty()) SHOWN.keySet().removeIf(pos -> BlockPos.getX(pos) >> 4 == chunk.x && BlockPos.getZ(pos) >> 4 == chunk.z);
    }

    static void forgetAll() {
        SHOWN.clear();
    }

    /** Clients draw what has changed anew. */
    public static final class SyncHandler implements AttachmentSyncHandler<ChunkPaints> {
        @Override
        public void write(RegistryFriendlyByteBuf buffer, ChunkPaints paints, boolean initialSync) {
            buffer.writeMap(paints.entries, (out, pos) -> out.writeLong(pos), (out, entry) -> {
                out.writeVarInt(BuiltInRegistries.BLOCK.getId(entry.block));
                Paint.STREAM_CODEC.encode(out, entry.paint);
            });
        }

        @Override
        public @Nullable ChunkPaints read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable ChunkPaints previous) {
            isUsed = true;
            Map<Long, Entry> entries = buffer.readMap(in -> in.readLong(),
                    in -> new Entry(BuiltInRegistries.BLOCK.byId(in.readVarInt()), Paint.STREAM_CODEC.decode(in)));
            Map<Long, Entry> before = previous == null ? Map.of() : previous.entries;
            LevelChunk chunk = (LevelChunk) holder;
            before.keySet().stream().filter(pos -> !entries.containsKey(pos)).forEach(pos -> {
                SHOWN.remove(pos);
                Painting.redraw(chunk.getLevel(), BlockPos.of(pos));
            });
            entries.forEach((pos, entry) -> {
                if (!entry.paint.equals(SHOWN.put(pos, entry.paint))) Painting.redraw(chunk.getLevel(), BlockPos.of(pos));
            });
            return entries.isEmpty() ? null : new ChunkPaints(entries);
        }
    }
}
