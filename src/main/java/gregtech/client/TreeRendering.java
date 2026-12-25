package gregtech.client;

import gregtech.block.tree.SapBagBlock;
import gregtech.block.tree.TreeTypes;
import gregtech.registry.GTTrees;
import net.minecraft.Util;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Colours the bag for resin like leather, and the leaves of rainbowood in all colours. Other trees need no colour. */
final class TreeRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int NO_TINT = -1;
    /** The original's {@code RAINBOW_ARRAY}: once around the colour wheel. */
    private static final int COLORS = 24;
    /** How long leaves in an inventory keep a colour. */
    private static final int MILLISECONDS_PER_COLOR = 500;

    private TreeRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, layer) -> tint(layer), GTTrees.SAP_BAG.get());
        event.register((state, level, pos, layer) -> rainbow(pos == null ? 0 : Math.abs(pos.getX()) + Math.abs(pos.getY()) + Math.abs(pos.getZ())),
                GTTrees.get(TreeTypes.RAINBOWOOD).leaves().get());
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> tint(layer), GTTrees.SAP_BAG);
        event.register((stack, layer) -> rainbow((int) (Util.getMillis() / MILLISECONDS_PER_COLOR % COLORS)), GTTrees.get(TreeTypes.RAINBOWOOD).leaves());
    }

    /** Goes from red over yellow, green and blue back to red, in steps of 64 that start with a whole colour. */
    static int rainbow(int number) {
        int step = number % COLORS;
        int rising = Math.min(255, step % 4 * 64);
        int falling = step % 4 == 0 ? 255 : 256 - rising;
        return OPAQUE | switch (step / 4) {
            case 0 -> 0xFF0000 | rising << 8;
            case 1 -> falling << 16 | 0xFF00;
            case 2 -> 0xFF00 | rising;
            case 3 -> falling << 8 | 0xFF;
            case 4 -> rising << 16 | 0xFF;
            default -> 0xFF0000 | falling;
        };
    }

    private static int tint(int layer) {
        return layer == 0 ? OPAQUE | SapBagBlock.COLOR : NO_TINT;
    }
}
