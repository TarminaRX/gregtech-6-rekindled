package gregtech.tool;

import net.minecraft.world.item.context.UseOnContext;

/** A block that tools do something to when they are used on it. */
public interface ToolTarget {
    /**
     * Called on the server only, and only with a player.
     *
     * @return how much effort it took, compared to {@link Hammerable#NORMAL_EFFORT}, or 0 if this tool does nothing here
     */
    long useTool(ToolProperties tool, UseOnContext context);
}
