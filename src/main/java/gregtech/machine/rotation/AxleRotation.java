package gregtech.machine.rotation;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** How an axle turns, seen by someone who looks at its lower, northern or western end. */
public enum AxleRotation implements StringRepresentable {
    NONE, CLOCKWISE, COUNTERCLOCKWISE;

    static AxleRotation of(AxleLoad load) {
        if (!load.isTurning()) return NONE;
        return load.isCounterclockwise() ? COUNTERCLOCKWISE : CLOCKWISE;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
