package gregtech.machine.reactor;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ticks all reactor cores of a level at the end of its tick, like the original: first all of them send neutrons, then all
 * of them react. So it does not matter which core was built first. Geiger counters measure after that.
 */
@EventBusSubscriber(modid = "gregtech")
public final class ReactorTicker {
    private static final Map<ServerLevel, ReactorTicker> BY_LEVEL = new HashMap<>();

    private final List<ReactorCoreBlockEntity> cores = new ArrayList<>();
    private final List<GeigerSensorBlockEntity> sensors = new ArrayList<>();

    private ReactorTicker() {}

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.tickRateManager().runsNormally()) tick(level, level.getGameTime());
    }

    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) BY_LEVEL.remove(level);
    }

    /** Adds a core that was loaded or built. It drops out by itself once it is gone. */
    static void add(ServerLevel level, ReactorCoreBlockEntity core) {
        BY_LEVEL.computeIfAbsent(level, key -> new ReactorTicker()).cores.add(core);
    }

    static void add(ServerLevel level, GeigerSensorBlockEntity sensor) {
        BY_LEVEL.computeIfAbsent(level, key -> new ReactorTicker()).sensors.add(sensor);
    }

    /** @param time in ticks. Neutrons only move once a second */
    public static void tick(ServerLevel level, long time) {
        ReactorTicker ticker = BY_LEVEL.get(level);
        if (ticker == null) return;
        ticker.cores.removeIf(ReactorCoreBlockEntity::isRemoved);
        ticker.sensors.removeIf(GeigerSensorBlockEntity::isRemoved);
        // Creatures that die of radiation can do anything, so the lists may change meanwhile.
        List<ReactorCoreBlockEntity> cores = ticker.cores.stream().filter(core -> level.shouldTickBlocksAt(core.getBlockPos())).toList();
        for (ReactorCoreBlockEntity core : cores) core.sendNeutrons(time);
        for (ReactorCoreBlockEntity core : cores) if (!core.isRemoved()) core.react(time);
        for (GeigerSensorBlockEntity sensor : List.copyOf(ticker.sensors)) if (level.shouldTickBlocksAt(sensor.getBlockPos())) sensor.measure();
    }
}
