package gregtech.client;

import gregtech.machine.crucible.CrucibleBlock;
import gregtech.registry.GTCrucibles;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Colours crucibles, molds and what connects them like their material and shows what is inside. */
final class CrucibleRendering {
    private static final int OPAQUE = 0xFF000000;

    private CrucibleRendering() {}

    static void addRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTCrucibles.CRUCIBLE_ENTITY.get(), context -> new CrucibleRenderer());
        event.registerBlockEntityRenderer(GTCrucibles.MOLD_ENTITY.get(), context -> new MoldRenderer());
        event.registerBlockEntityRenderer(GTCrucibles.BASIN_ENTITY.get(), context -> new BasinRenderer());
    }

    static void useMoldModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        // Molds of one texture share a model, and so do the squares in it.
        Map<BakedModel, BakedModel> molds = new HashMap<>();
        GTCrucibles.molds().forEach(block -> {
            models.computeIfPresent(BlockModelShaper.stateToModelLocation(block.get().defaultBlockState()),
                    (id, tray) -> molds.computeIfAbsent(tray, MoldModel::new));
            models.computeIfPresent(ModelResourceLocation.inventory(block.getId()),
                    (id, tray) -> molds.computeIfAbsent(tray, MoldModel::new));
        });
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        GTCrucibles.crucibles().forEach(block -> {
            int normal = block.get().color();
            int glowing = glowing(normal);
            event.register((state, level, pos, layer) -> state.getValue(CrucibleBlock.OVERHEATING) ? glowing : normal, block.get());
        });
        Stream.of(GTCrucibles.molds(), GTCrucibles.basins(), GTCrucibles.faucets(), GTCrucibles.crossings()).flatMap(List::stream).forEach(block -> {
            int color = block.get().color();
            event.register((state, level, pos, layer) -> color, block.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        GTCrucibles.all().forEach(block -> {
            int color = OPAQUE | block.get().color();
            event.register((stack, layer) -> color, block.get());
        });
    }

    /** Brighter and yellower. */
    private static int glowing(int color) {
        int red = Math.min(255, (color >> 16 & 255) * 2 + 50);
        int green = Math.min(255, (color >> 8 & 255) * 2 + 50);
        int blue = Math.min(255, (color & 255) / 2 + 50);
        return red << 16 | green << 8 | blue;
    }
}
