package gregtech.client;

import gregtech.block.tree.SapBagBlock;
import gregtech.registry.GTTrees;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Colours the bag for resin like leather. The trees themselves need no colour. */
final class TreeRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int NO_TINT = -1;

    private TreeRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, layer) -> tint(layer), GTTrees.SAP_BAG.get());
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> tint(layer), GTTrees.SAP_BAG);
    }

    private static int tint(int layer) {
        return layer == 0 ? OPAQUE | SapBagBlock.COLOR : NO_TINT;
    }
}
