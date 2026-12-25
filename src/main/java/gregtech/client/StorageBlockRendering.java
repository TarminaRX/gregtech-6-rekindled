package gregtech.client;

import gregtech.block.StorageBlock;
import gregtech.block.StorageBlockType;
import gregtech.registry.GTStorageBlocks;
import gregtech.resource.StorageBlockAssets;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;

/** Gives storage blocks and crates their look. All of them share a few models and a single function for the tint. */
final class StorageBlockRendering {
    private StorageBlockRendering() {}

    static void addSharedModels(ModelEvent.RegisterAdditional event) {
        StorageBlockType.ALL.stream().filter(StorageBlockType::isCrate).map(StorageBlockRendering::crateModel).distinct().forEach(event::register);
    }

    /** The items borrow the model of their block, or of the crate with the picture of what is in it. */
    static void useSharedModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        GTStorageBlocks.stream().forEach(holder -> {
            StorageBlock block = holder.get();
            models.put(ModelResourceLocation.inventory(holder.getId()), models.get(block.type().isCrate()
                    ? crateModel(block.type()) : BlockModelShaper.stateToModelLocation(block.defaultBlockState())));
        });
    }

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, layer) -> tintOf(state.getBlock()), blocks());
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0 ? tintOf(((BlockItem) stack.getItem()).getBlock()) : -1, blocks());
    }

    private static int tintOf(Block block) {
        StorageBlock storage = (StorageBlock) block;
        return storage.material().colors().opaqueArgb(storage.type().form().matterState());
    }

    private static Block[] blocks() {
        return GTStorageBlocks.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static ModelResourceLocation crateModel(StorageBlockType type) {
        return ModelResourceLocation.standalone(StorageBlockAssets.crateItemModel(type));
    }
}
