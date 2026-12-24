package gregtech.machine.rotation;

import net.minecraft.core.Direction;

/**
 * Everything about a gearbox that can be seen.
 *
 * @param turning see {@link GearboxProcess#turning}
 */
public record GearboxLook(GearSet parts, int turning) {
    /** One that stands still. */
    public static GearboxLook of(GearSet parts) {
        return new GearboxLook(parts, 0);
    }

    static GearboxLook of(GearboxProcess process) {
        return new GearboxLook(new GearSet(process.gears(), process.axle()), process.turning());
    }

    public boolean isMoving() {
        return turning >> GearboxProcess.SIDES != 0;
    }

    /** Whether the gear on a side turns clockwise for someone who looks at that side. */
    public boolean isClockwise(Direction side) {
        return (turning & 1 << side.ordinal()) != 0;
    }
}
