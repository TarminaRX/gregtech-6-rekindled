package gregtech.client;

import gregtech.registry.GTMassStorage;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Stream;

/** Colours mass storage and metal shelves like their material, and shows what is in them. */
final class MassStorageRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;

    private MassStorageRendering() {}

    static void addRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GTMassStorage.MASS_STORAGE_ENTITY.get(), context -> new MassStorageRenderer(context.getItemRenderer()));
    }

    static void fillModels(ModelEvent.ModifyBakingResult event) {
        Function<ResourceLocation, TextureAtlasSprite> sprites =
                texture -> event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, texture));
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        fill(models, GTMassStorage.bookshelves(), new BookFilling(sprites), true);
        fill(models, GTMassStorage.bottleCrates(), new BottleFilling(sprites), true);
        fill(models, GTMassStorage.massStorages(), new StorageFilling(sprites), false);
    }

    /** Blocks that share a model go on sharing it. */
    private static void fill(Map<ModelResourceLocation, BakedModel> models, List<? extends DeferredBlock<? extends Block>> blocks,
                             FilledModel.Filling filling, boolean isShownInWorld) {
        Map<BakedModel, BakedModel> filled = new HashMap<>();
        for (DeferredBlock<? extends Block> block : blocks) {
            Stream<ModelResourceLocation> inWorld = isShownInWorld
                    ? block.get().getStateDefinition().getPossibleStates().stream().map(BlockModelShaper::stateToModelLocation) : Stream.empty();
            Stream.concat(inWorld, Stream.of(ModelResourceLocation.inventory(block.getId()))).forEach(location ->
                    models.computeIfPresent(location, (id, empty) -> filled.computeIfAbsent(empty, model -> new FilledModel(model, filling))));
        }
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        forEachColor((block, color) -> event.register((state, level, pos, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        forEachColor((block, color) -> event.register((stack, layer) -> layer == TINTED_LAYER ? color : NO_TINT, block));
    }

    private static void forEachColor(BiConsumer<Block, Integer> consumer) {
        GTMassStorage.massStorages().forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
        consumer.accept(GTMassStorage.STORAGE_INSERTER.get(), OPAQUE | GTMassStorage.STORAGE_INSERTER.get().color());
        Stream.of(GTMassStorage.bookshelves(), GTMassStorage.bottleCrates()).flatMap(List::stream)
                .forEach(block -> consumer.accept(block.get(), OPAQUE | block.get().color()));
    }
}
