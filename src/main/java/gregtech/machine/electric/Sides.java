package gregtech.machine.electric;

import net.minecraft.core.Direction;

/** Which sides of a machine something goes in or comes out, as seen from its front. */
public enum Sides {
    FRONT("front"),
    BACK("back"),
    ANY_BUT_FRONT("any_but_front"),
    ANY_BUT_FRONT_AND_BACK("any_but_front_and_back");

    private final String key;

    Sides(String key) {
        this.key = key;
    }

    public boolean contains(Direction facing, Direction side) {
        return switch (this) {
            case FRONT -> side == facing;
            case BACK -> side == facing.getOpposite();
            case ANY_BUT_FRONT -> side != facing;
            case ANY_BUT_FRONT_AND_BACK -> side.getAxis() != facing.getAxis();
        };
    }

    /** What tooltips call them. */
    String translationKey() {
        return "tooltip.gregtech.sides." + key;
    }
}
