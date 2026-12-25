package gregtech.client;

import gregtech.machine.MachineBlock;
import gregtech.machine.storage.ChestBlock;
import gregtech.registry.GTStorage;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.BiConsumer;

/** Colours chests, safes, drawers and the like, and connects them to their screens. */
final class ContainerRendering {
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;
    private static final int OPAQUE = 0xFF000000;

    private ContainerRendering() {}

    static void addRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTStorage.CHEST_ENTITY.get(), ChestRenderer::new);
    }

    static void addChestShape(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ChestRenderer.SHAPE, ChestRenderer::createShape);
    }

    static void addChestItems(RegisterClientExtensionsEvent event) {
        event.registerItem(ChestItemRenderer.EXTENSIONS, GTStorage.chests().stream().map(DeferredBlock::asItem).toArray(Item[]::new));
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    /** Chests colour themselves, and what flies around when they break is only tinted if they are of metal. */
    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        GTStorage.byId().forEach((id, holder) -> {
            Block block = holder.get();
            if (block == GTStorage.LOOT_CRATE.get()) return;
            if (block instanceof ChestBlock chest && chest.look() != ChestBlock.Look.METALCHEST) return;
            consumer.accept(block, OPAQUE | (block instanceof MachineBlock machine ? machine.color() : GTStorage.definition(id).parameters().getInt("gt.color")));
        });
    }

    static void addScreens(RegisterMenuScreensEvent event) {
        event.register(GTStorage.SLOTS_MENU.get(), SlotsScreen::new);
        event.register(GTStorage.CRAFTING_TABLE_MENU.get(), CraftingTableScreen::new);
    }
}
