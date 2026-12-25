package gregtech.machine.electric;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tells long distance transformers when something about their wire changes, however far away that is. */
@EventBusSubscriber(modid = "gregtech")
final class LoadedTransformers {
    private static final Map<ServerLevel, Set<LongDistanceTransformerBlockEntity>> BY_LEVEL = new HashMap<>();

    private LoadedTransformers() {}

    static void add(ServerLevel level, LongDistanceTransformerBlockEntity transformer) {
        BY_LEVEL.computeIfAbsent(level, key -> new LinkedHashSet<>()).add(transformer);
    }

    static void remove(ServerLevel level, LongDistanceTransformerBlockEntity transformer) {
        Set<LongDistanceTransformerBlockEntity> transformers = BY_LEVEL.get(level);
        if (transformers != null) transformers.remove(transformer);
    }

    static void onWireChanged(ServerLevel level, BlockPos pos) {
        Set<LongDistanceTransformerBlockEntity> transformers = BY_LEVEL.get(level);
        if (transformers != null) List.copyOf(transformers).forEach(transformer -> transformer.onWireChanged(pos));
    }

    @SubscribeEvent
    static void onLevelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) BY_LEVEL.remove(level);
    }
}
