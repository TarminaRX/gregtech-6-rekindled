package gregtech.client;

import gregtech.registry.GTExtenders;
import gregtech.registry.GTLogistics;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.function.BiConsumer;

/** Colours the logistics drum, extenders, bridges and filters like their material. */
final class LogisticsRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;

    private LogisticsRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    static void addScreens(RegisterMenuScreensEvent event) {
        event.register(GTExtenders.ITEM_FILTER_MENU.get(), ItemFilterScreen::new);
        event.register(GTExtenders.FORM_FILTER_MENU.get(), FormFilterScreen::new);
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        consumer.accept(GTLogistics.DRUM.get(), OPAQUE | GTLogistics.DRUM.get().color());
        GTExtenders.all().values().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
    }
}
