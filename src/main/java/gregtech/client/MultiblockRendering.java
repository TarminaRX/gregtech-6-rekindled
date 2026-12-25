package gregtech.client;

import gregtech.registry.GTMultiblocks;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.function.ObjIntConsumer;

/** Colours large machines and their parts like their material. */
final class MultiblockRendering {
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;

    private MultiblockRendering() {}

    private static void forEach(ObjIntConsumer<Block> action) {
        GTMultiblocks.mains().values().forEach(main -> action.accept(main.get(), main.get().color()));
        GTMultiblocks.parts().values().forEach(part -> action.accept(part.get(), part.get().color()));
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEach((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEach((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? OPAQUE | color : NO_TINT, block));
    }
}
