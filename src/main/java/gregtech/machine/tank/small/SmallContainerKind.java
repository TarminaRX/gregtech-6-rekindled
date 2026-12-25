package gregtech.machine.tank.small;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What sets these containers apart, besides what their numbers in the export say. */
public enum SmallContainerKind {
    CUP("MultiTileEntityCup", Block.box(5, 0, 5, 11, 5, 11)),
    JUG("MultiTileEntityJug", Block.box(3, 0, 3, 13, 14, 13)),
    THERMOS("MultiTileEntityThermos", Block.box(4, 0, 4, 12, 16, 12)),
    GAS_CYLINDER("MultiTileEntityBarometerGasCylinder", Block.box(4, 0, 4, 12, 16, 12));

    private final String originalClass;
    private final VoxelShape shape;

    SmallContainerKind(String originalClass, VoxelShape shape) {
        this.originalClass = originalClass;
        this.shape = shape;
    }

    public String originalClass() {
        return originalClass;
    }

    VoxelShape shape() {
        return shape;
    }

    /** Nobody drinks gas. */
    boolean isForDrinks() {
        return this != GAS_CYLINDER;
    }

    /** One that stands somewhere. In the hand it does not matter. */
    boolean canDrinkFrom(Direction side) {
        return isForDrinks() && (this != JUG || side == Direction.UP);
    }

    /** Whether it scoops up water and fills cauldrons with it. */
    boolean isForScooping() {
        return this == JUG;
    }

    boolean isOpen() {
        return this == CUP || this == JUG;
    }

    /** Whether players can choose how much goes in, by clicking its gauge. */
    boolean hasLimit() {
        return this == GAS_CYLINDER;
    }

    /** Whether a tap above fills it. */
    boolean worksWithTaps() {
        return this != GAS_CYLINDER;
    }

    /** Whether a funnel on top of it fills it. */
    boolean worksWithFunnels() {
        return this == THERMOS;
    }

    /** Small enough to be put down where somebody stands. */
    boolean fitsBetweenFeet() {
        return this == CUP;
    }
}
