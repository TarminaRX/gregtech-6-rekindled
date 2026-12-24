package gregtech.client;

import gregtech.item.MaterialBlockItem;
import gregtech.registry.GTCasings;
import gregtech.registry.GTOreBlocks;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;
import java.util.stream.Stream;

/** Gives ore blocks and machine casings their look. Only one layer of their models asks for a tint. */
final class OreBlockRendering {
    private OreBlockRendering() {}

    /** Block states share their baked models already. The items would each bake a copy, so they borrow the block's. */
    static void useBlockModelsForItems(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        allBlocks().forEach(block -> models.put(
                ModelResourceLocation.inventory(block.getId()),
                models.get(BlockModelShaper.stateToModelLocation(block.get().defaultBlockState()))));
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        allBlocks().forEach(block -> {
            int tint = tintOf(block);
            event.register((state, level, position, layer) -> tint, block.get());
        });
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        allBlocks().forEach(block -> {
            int tint = tintOf(block);
            event.register((stack, layer) -> tint, block.get());
        });
    }

    private static int tintOf(DeferredBlock<Block> block) {
        MaterialBlockItem item = (MaterialBlockItem) block.asItem();
        return item.material().colors().opaqueArgb(item.form().matterState());
    }

    private static Stream<DeferredBlock<Block>> allBlocks() {
        return Stream.concat(GTOreBlocks.all().values().stream(), GTCasings.all().values().stream())
                .flatMap(blocks -> blocks.values().stream());
    }
}
