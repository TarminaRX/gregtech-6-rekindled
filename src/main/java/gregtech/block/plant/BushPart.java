package gregtech.block.plant;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Either the middle of a bush, or the twigs on one of its sides, named after the side on which they have the middle. */
public enum BushPart implements StringRepresentable {
    MIDDLE(null), DOWN(Direction.DOWN), UP(Direction.UP), NORTH(Direction.NORTH), SOUTH(Direction.SOUTH), WEST(Direction.WEST), EAST(Direction.EAST);

    private final @Nullable Direction side;

    BushPart(@Nullable Direction side) {
        this.side = side;
    }

    /** Where the middle of the bush is, or null if this is it. */
    public @Nullable Direction side() {
        return side;
    }

    public static BushPart withMiddleOn(Direction side) {
        return values()[side.ordinal() + 1];
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
