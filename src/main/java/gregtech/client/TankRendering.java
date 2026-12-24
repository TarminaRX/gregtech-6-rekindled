package gregtech.client;

import gregtech.registry.GTTanks;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.function.BiConsumer;

/** Colours barrels, taps, funnels and measuring pots like their material, and shows what is in the pots. */
final class TankRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;

    private TankRendering() {}

    static void addRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTTanks.MEASURING_POT_ENTITY.get(), context -> new MeasuringPotRenderer());
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        GTTanks.barrels().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
        GTTanks.fittings().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
        GTTanks.measuringPots().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
    }
}
