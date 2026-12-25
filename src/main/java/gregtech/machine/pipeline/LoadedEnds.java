package gregtech.machine.pipeline;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Tells the ends of long distance pipelines when something on their way changes, however far away that is. */
@EventBusSubscriber(modid = "gregtech")
final class LoadedEnds {
    private static final Map<ServerLevel, Set<PipelineEndBlockEntity<?>>> BY_LEVEL = new HashMap<>();

    private LoadedEnds() {}

    static void add(ServerLevel level, PipelineEndBlockEntity<?> end) {
        BY_LEVEL.computeIfAbsent(level, key -> new LinkedHashSet<>()).add(end);
    }

    static void remove(ServerLevel level, PipelineEndBlockEntity<?> end) {
        Set<PipelineEndBlockEntity<?>> ends = BY_LEVEL.get(level);
        if (ends != null) ends.remove(end);
    }

    static void onPipelineChanged(ServerLevel level, BlockPos pos) {
        Set<PipelineEndBlockEntity<?>> ends = BY_LEVEL.get(level);
        if (ends != null) ends.forEach(end -> end.onPipelineChanged(pos));
    }

    @SubscribeEvent
    static void onLevelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) BY_LEVEL.remove(level);
    }
}
