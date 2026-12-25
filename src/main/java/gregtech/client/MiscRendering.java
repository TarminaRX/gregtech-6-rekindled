package gregtech.client;

import gregtech.GregTech;
import gregtech.block.misc.OfMaterial;
import gregtech.block.misc.portal.PortalKind;
import gregtech.material.MatterState;
import gregtech.registry.GTMiscBlocks;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/** Gives spikes, bars and portals their colours, and fills the models of coins and of what lies on the ground. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
final class MiscRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int NO_TINT = -1;
    private static final int BLACK_DYE = 0x202020;

    private MiscRendering() {}

    @SubscribeEvent
    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        colors().forEach((block, color) -> event.register((state, level, pos, layer) -> layer == 0 ? color : NO_TINT, block));
    }

    @SubscribeEvent
    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        colors().forEach((block, color) -> event.register((stack, layer) -> layer == 0 ? color : NO_TINT, block));
    }

    private static Map<Block, Integer> colors() {
        Map<Block, Integer> colors = new HashMap<>();
        Stream.concat(GTMiscBlocks.spikes().values().stream().flatMap(spikes -> spikes.all().stream()), GTMiscBlocks.bars().values().stream())
                .map(DeferredBlock::get).forEach(block -> colors.put(block, ((OfMaterial) block).material().colors().opaqueArgb(MatterState.SOLID)));
        colors.put(GTMiscBlocks.miniPortals().get(PortalKind.END).get(), OPAQUE | BLACK_DYE);
        colors.put(GTMiscBlocks.MAGIC_FIELD_ABSORBER.get(), OPAQUE | GTMiscBlocks.MAGIC_FIELD_ABSORBER.get().color());
        return colors;
    }

    @SubscribeEvent
    static void fillModels(ModelEvent.ModifyBakingResult event) {
        Function<ResourceLocation, TextureAtlasSprite> sprites = texture -> event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, texture));
        GTMiscBlocks.laidItems().forEach((kind, block) -> fill(event.getModels(), BlockModelShaper.stateToModelLocation(block.get().defaultBlockState()), new LaidItemsFilling(kind, sprites)));
        CoinFilling coins = new CoinFilling(sprites);
        fill(event.getModels(), BlockModelShaper.stateToModelLocation(GTMiscBlocks.COIN.get().defaultBlockState()), coins);
        // All coins share one model, which remembers what each kind looks like.
        FilledModel item = new FilledModel(event.getModels().get(BlockModelShaper.stateToModelLocation(GTMiscBlocks.COIN.get().defaultBlockState())), coins);
        GTMiscBlocks.coinItems().values().forEach(coin -> event.getModels().put(ModelResourceLocation.inventory(coin.getId()), item));
    }

    private static void fill(Map<ModelResourceLocation, BakedModel> models, ModelResourceLocation place, FilledModel.Filling filling) {
        models.computeIfPresent(place, (id, empty) -> new FilledModel(empty, filling));
    }
}
