package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/** What sensors find out about the world and the server. The block that they hang on hardly matters. */
final class WorldReadings {
    static final int TICKS_PER_SECOND = 20;

    private static final int BRIGHTEST = 15;
    private static final int SUNRISE = 6_000;
    private static final int TICKS_PER_HOUR = 1_000;
    private static final int MINUTES_PER_HOUR = 60;
    private static final int MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR;
    /** So many hundredths of a tick pass in a second. */
    private static final int FULL_SPEED = 100 * TICKS_PER_SECOND;
    private static final long MILLIS_PER_SECOND = 1_000;

    private WorldReadings() {}

    /** As creatures see it, so nights are dark. */
    static Gauge light(SensorTarget target) {
        return new Gauge(target.level().getMaxLocalRawBrightness(target.pos()), BRIGHTEST);
    }

    /** In minutes since midnight. */
    static Gauge timeOfDay(SensorTarget target) {
        long time = (target.level().getDayTime() + SUNRISE) % Level.TICKS_PER_DAY;
        return new Gauge(time * MINUTES_PER_HOUR / TICKS_PER_HOUR, MINUTES_PER_DAY);
    }

    /** Only makes sense if exactly a second of the game has passed since the last reading. */
    static Gauge ticksPerSecond(SensorTarget target) {
        return new Gauge(target.elapsedMillis() > 0 ? FULL_SPEED * MILLIS_PER_SECOND / target.elapsedMillis() : FULL_SPEED, FULL_SPEED);
    }

    static Gauge players(SensorTarget target) {
        MinecraftServer server = target.level().getServer();
        return server == null ? SensorTarget.NOTHING : new Gauge(server.getPlayerCount(), server.getMaxPlayers());
    }
}
