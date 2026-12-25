package gregtech.machine.sensor;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lets sensors measure at the end of a tick, when all machines are done with it. So it does not matter what was built first. */
@EventBusSubscriber(modid = "gregtech")
public final class SensorTicker {
    private static final Map<ServerLevel, List<SensorBlockEntity>> BY_LEVEL = new HashMap<>();

    private SensorTicker() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.tickRateManager().runsNormally()) tick(level, level.getGameTime());
    }

    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) BY_LEVEL.remove(level);
    }

    /** Adds a sensor that was loaded or built. It drops out by itself once it is gone. */
    static void add(ServerLevel level, SensorBlockEntity sensor) {
        BY_LEVEL.computeIfAbsent(level, key -> new ArrayList<>()).add(sensor);
    }

    static void tick(ServerLevel level, long time) {
        List<SensorBlockEntity> sensors = BY_LEVEL.get(level);
        if (sensors == null) return;
        sensors.removeIf(SensorBlockEntity::isRemoved);
        // A signal can set off anything, so the list may change meanwhile.
        for (SensorBlockEntity sensor : List.copyOf(sensors)) {
            if (time % sensor.type().ticksBetweenReadings() == 0 && !sensor.isRemoved() && level.shouldTickBlocksAt(sensor.getBlockPos())) sensor.measure();
        }
    }
}
