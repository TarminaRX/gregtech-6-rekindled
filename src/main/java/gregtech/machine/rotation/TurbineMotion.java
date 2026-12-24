package gregtech.machine.rotation;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What the rotor of a turbine looks like. */
public enum TurbineMotion implements StringRepresentable {
    STILL, CLOCKWISE_SLOW, CLOCKWISE_FAST, COUNTERCLOCKWISE_SLOW, COUNTERCLOCKWISE_FAST;

    static TurbineMotion of(SteamTurbineProcess turbine) {
        if (turbine.isCounterclockwise()) return turbine.isFast() ? COUNTERCLOCKWISE_FAST : COUNTERCLOCKWISE_SLOW;
        return turbine.isFast() ? CLOCKWISE_FAST : CLOCKWISE_SLOW;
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
