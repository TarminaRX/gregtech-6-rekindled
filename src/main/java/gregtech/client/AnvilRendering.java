package gregtech.client;

import gregtech.block.anvil.AnvilBlock;
import gregtech.material.Material;
import gregtech.material.MatterState;
import gregtech.registry.GTAnvils;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Tints anvils in the colour of their material and shows the items on them. */
final class AnvilRendering {
    private AnvilRendering() {}

    static void addRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTAnvils.BLOCK_ENTITY.get(), AnvilItemsRenderer::new);
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTAnvils.all().forEach(block -> {
            int tint = tintOf(block.get());
            event.register((state, level, pos, layer) -> tint, block.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTAnvils.all().forEach(block -> {
            int tint = tintOf(block.get());
            event.register((stack, layer) -> tint, block);
        });
    }

    private static int tintOf(AnvilBlock block) {
        Material material = block.type().material();
        return material.colors().opaqueArgb(MatterState.SOLID);
    }
}
