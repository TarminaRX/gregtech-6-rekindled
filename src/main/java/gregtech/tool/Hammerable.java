package gregtech.tool;

import net.minecraft.world.item.context.UseOnContext;

/** A block that reacts to being hit with a hard hammer. */
public interface Hammerable {
    /** The effort of one ordinary hit. */
    long NORMAL_EFFORT = 10_000;

    /**
     * Called on the server only.
     *
     * @return how much effort it took, compared to {@link #NORMAL_EFFORT}, or 0 if the hammer did nothing
     */
    long hammer(UseOnContext context);
}
