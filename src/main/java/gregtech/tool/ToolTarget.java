package gregtech.tool;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.UseOnContext;

/** A block that tools do something to when they are used on it. */
public interface ToolTarget {
    /** The effort of just looking at something. */
    long LOOKING = 1;

    /**
     * Called on the server only, and only with a player.
     *
     * @return how much effort it took, compared to {@link Hammerable#NORMAL_EFFORT}, or 0 if this tool does nothing here
     */
    long useTool(ToolProperties tool, UseOnContext context);

    /** Tells the player what a tool found out or changed. The text is below {@code message.gregtech.} */
    static void tell(UseOnContext context, String key, Object... values) {
        tell(context, Component.translatable("message.gregtech." + key, values));
    }

    static void tell(UseOnContext context, Component message) {
        if (context.getPlayer() != null) context.getPlayer().displayClientMessage(message, false);
    }

    /** What a thermometer says. */
    static long tellTemperature(UseOnContext context, long kelvin) {
        tell(context, "temperature", kelvin);
        return Hammerable.NORMAL_EFFORT;
    }
}
