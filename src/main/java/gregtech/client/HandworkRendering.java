package gregtech.client;

import gregtech.machine.handwork.DustFunnelBlock;
import gregtech.machine.handwork.GrindstoneBlock;
import gregtech.machine.handwork.HandworkBlock;
import gregtech.machine.handwork.StatefulDrops;
import gregtech.registry.GTHandwork;
import gregtech.resource.HandworkAssets;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

/** Colours the blocks for work by hand like their material and shows what is in them. */
final class HandworkRendering {
    private static final int OPAQUE = 0xFF000000;

    private HandworkRendering() {}

    static void register(IEventBus modBus) {
        modBus.addListener(HandworkRendering::addRenderers);
        modBus.addListener(HandworkRendering::addBlockTints);
        modBus.addListener(HandworkRendering::addItemTints);
        modBus.addListener(HandworkRendering::addItemProperties);
    }

    private static void addRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTHandwork.VESSEL_ENTITY.get(), context -> (vessel, partialTick, pose, buffers, light, overlay) ->
                SurfaceDrawing.drawTop(vessel.surface(), 2 / 16F, vessel.isTable() ? 15 / 16F : 7 / 16F, pose, buffers, light));
        event.registerBlockEntityRenderer(GTHandwork.JUICER_ENTITY.get(), context -> (juicer, partialTick, pose, buffers, light, overlay) ->
                SurfaceDrawing.drawTop(juicer.surface(), 4 / 16F, 3 / 16F, pose, buffers, light));
        event.registerBlockEntityRenderer(GTHandwork.DUST_FUNNEL_ENTITY.get(), context -> (funnel, partialTick, pose, buffers, light, overlay) ->
                SurfaceDrawing.drawTop(funnel.surface(), 3 / 16F, 1.001F, pose, buffers, light));
        event.registerBlockEntityRenderer(GTHandwork.COINAGE_MOLD_ENTITY.get(), context -> (mold, partialTick, pose, buffers, light, overlay) -> {
            if (mold.surface().material() != null) MetalSurface.drawSolid(mold.surface().material(), 5 / 16F, 13 / 16F, pose, buffers, light);
        });
        event.registerBlockEntityRenderer(GTHandwork.SIFTING_TABLE_ENTITY.get(), context -> (table, partialTick, pose, buffers, light, overlay) -> {
            // Soil is piled up higher than dust.
            SurfaceDrawing.drawBox(table.above(), 10 / 16F, table.above().ground() != null ? 1 : 14 / 16F, pose, buffers, light);
            SurfaceDrawing.drawBox(table.below(), 5 / 16F, 8 / 16F, pose, buffers, light);
        });
    }

    private static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTHandwork.all().forEach(block -> {
            int color = block.get().color();
            event.register((state, level, pos, layer) -> color, block.get());
        });
    }

    private static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTHandwork.all().forEach(block -> {
            int color = OPAQUE | block.get().color();
            event.register((stack, layer) -> color, block.get());
        });
    }

    private static void addItemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            addItemProperty(GTHandwork.GRINDSTONE, GrindstoneBlock.STONE);
            addItemProperty(GTHandwork.DUST_FUNNEL, DustFunnelBlock.SIZE);
        });
    }

    private static void addItemProperty(DeferredBlock<? extends HandworkBlock> block, IntegerProperty property) {
        ItemProperties.register(block.asItem(), HandworkAssets.SETTING,
                (stack, level, holder, seed) -> StatefulDrops.read(stack, property) / (float) HandworkAssets.SETTINGS);
    }
}
