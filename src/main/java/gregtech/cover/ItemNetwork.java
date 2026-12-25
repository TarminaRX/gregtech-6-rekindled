package gregtech.cover;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/** A piece of a network of item pipes, for covers that fetch items through it. */
public interface ItemNetwork {
    /**
     * An inventory at some pipe of the network.
     *
     * @param pipe  the pipe it is at
     * @param side  the side of that pipe
     * @param slots its slots as they are from there
     */
    record Stop(ItemNetwork pipe, Direction side, IItemHandler slots) {}

    /** Whether this pipe can carry anything more at the moment. */
    boolean hasCapacity();

    /**
     * All inventories that items could come from, the nearest first, by the resistance of the pipes in between. Only
     * sides on which items may come in count, and pipes that are full lead nowhere.
     */
    List<Stop> stops();

    /** Called when a stack has come here from one of the {@link #stops}, so that all pipes on the way count it. */
    void onRetrieved(Stop from);
}
