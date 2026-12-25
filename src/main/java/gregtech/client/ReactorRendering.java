package gregtech.client;

import gregtech.registry.GTReactors;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.function.BiConsumer;

/** Colours reactor cores and rods like their material, and shows what is in a core and on a sensor. */
final class ReactorRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;

    private ReactorRendering() {}

    static void addRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTReactors.SMALL_CORE_ENTITY.get(), context -> new ReactorCoreRenderer());
        event.registerBlockEntityRenderer(GTReactors.LARGE_CORE_ENTITY.get(), context -> new ReactorCoreRenderer());
        event.registerBlockEntityRenderer(GTReactors.GEIGER_SENSOR_ENTITY.get(), context -> new SensorRenderer());
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        GTReactors.cores().forEach(core -> consumer.accept(core.get(), OPAQUE | core.get().color()));
        GTReactors.rods().values().forEach(rod -> consumer.accept(rod.get(), OPAQUE | rod.get().color()));
    }
}
