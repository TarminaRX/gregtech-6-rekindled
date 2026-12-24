package gregtech.machine.rotation;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Locale;

/** What the rotor of a turbine or an electric motor looks like. */
public enum TurbineMotion implements StringRepresentable {
    STILL, CLOCKWISE_SLOW, CLOCKWISE_FAST, COUNTERCLOCKWISE_SLOW, COUNTERCLOCKWISE_FAST;

    /** How far someone who stands on the rotor is turned per tick, in degrees. */
    private static final float TURN_PER_TICK = 5;

    static TurbineMotion of(SteamTurbineProcess turbine) {
        return of(turbine.isCounterclockwise(), turbine.isFast());
    }

    public static TurbineMotion of(boolean counterclockwise, boolean fast) {
        if (counterclockwise) return fast ? COUNTERCLOCKWISE_FAST : COUNTERCLOCKWISE_SLOW;
        return fast ? CLOCKWISE_FAST : CLOCKWISE_SLOW;
    }

    /** Turns whoever stands on a rotor that points up. Clients do this for themselves. */
    public void turn(Entity rider) {
        if (this == STILL || !(rider instanceof LivingEntity living)) return;
        float turn = (isCounterclockwise() ? -TURN_PER_TICK : TURN_PER_TICK) * (isFast() ? 2 : 1);
        living.setYRot(living.getYRot() + turn);
        living.setYHeadRot(living.getYHeadRot() + turn);
    }

    boolean isCounterclockwise() {
        return this == COUNTERCLOCKWISE_SLOW || this == COUNTERCLOCKWISE_FAST;
    }

    boolean isFast() {
        return this == CLOCKWISE_FAST || this == COUNTERCLOCKWISE_FAST;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
