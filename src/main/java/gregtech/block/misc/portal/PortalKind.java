package gregtech.block.misc.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Which dimension a small portal connects with the overworld, and how far apart its two ends may be. */
public enum PortalKind {
    NETHER("nether_portal", "Miniature Nether Portal", 32_766, Level.NETHER, 8, 128, 50, 1200),
    END("end_portal", "Miniature End Portal", 32_000, Level.END, 128, 512, 3, 9);

    private final String path;
    private final String displayName;
    private final int originalNumber;
    private final ResourceKey<Level> otherSide;
    private final int distanceFactor;
    private final int tolerance;
    final float hardness;
    final float resistance;

    PortalKind(String name, String displayName, int originalNumber, ResourceKey<Level> otherSide, int distanceFactor, int tolerance, float hardness, float resistance) {
        this.path = "mini_portal/" + name;
        this.displayName = displayName;
        this.originalNumber = originalNumber;
        this.otherSide = otherSide;
        this.distanceFactor = distanceFactor;
        this.tolerance = tolerance;
        this.hardness = hardness;
        this.resistance = resistance;
    }

    public String path() {
        return path;
    }

    public String displayName() {
        return displayName;
    }

    public int originalNumber() {
        return originalNumber;
    }

    boolean worksIn(ResourceKey<Level> dimension) {
        return dimension == Level.OVERWORLD || dimension == otherSide;
    }

    /** The square of the distance in the overworld, or -1 if they are too far apart or in the same dimension. */
    long distance(ResourceKey<Level> dimension, BlockPos pos, ResourceKey<Level> otherDimension, BlockPos other) {
        if (dimension == otherDimension || !worksIn(dimension) || !worksIn(otherDimension)) return -1;
        BlockPos above = dimension == Level.OVERWORLD ? pos : other;
        BlockPos beyond = dimension == Level.OVERWORLD ? other : pos;
        long x = above.getX() - (long) beyond.getX() * distanceFactor;
        long z = above.getZ() - (long) beyond.getZ() * distanceFactor;
        long distance = x * x + z * z;
        return distance < (long) tolerance * tolerance ? distance : -1;
    }
}
