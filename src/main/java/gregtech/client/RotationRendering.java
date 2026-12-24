package gregtech.client;

import gregtech.registry.GTRotation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.function.BiConsumer;

/** Colours everything that turns like its material. */
final class RotationRendering {
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;

    private RotationRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        GTRotation.axles().forEach(axle -> consumer.accept(axle.get(), OPAQUE | axle.get().type().color()));
        GTRotation.gearboxes().forEach(gearbox -> consumer.accept(gearbox.get(), OPAQUE | gearbox.get().color()));
        GTRotation.machines().forEach(machine -> consumer.accept(machine.get(), OPAQUE | machine.get().color()));
    }
}
