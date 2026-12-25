package gregtech.client;

import gregtech.material.MatterState;
import gregtech.registry.GTDataComponents;
import gregtech.resource.ToolAssets;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolLayer;
import gregtech.tool.ToolMaterials;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.List;
import java.util.Map;

/** Gives tools the shape and tint of the materials of their head and handle. */
final class ToolRendering {
    private static final int NO_TINT = -1;

    private ToolRendering() {}

    static void addLayerModels(ModelEvent.RegisterAdditional event) {
        ToolAssets.layerModels().forEach(model -> event.register(ModelResourceLocation.standalone(model)));
    }

    static void useMaterialModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        ToolAssets.tools().forEach(tool -> models.computeIfPresent(ModelResourceLocation.inventory(tool.getId()),
                (id, model) -> new ToolModel(model, tool.get().properties().layers(), models)));
    }

    static void addTints(RegisterColorHandlersEvent.Item event) {
        ToolAssets.tools().forEach(tool -> event.register(ToolRendering::tint, tool));
    }

    /** Only the lower picture of each layer is tinted. The one above it keeps its own colours. */
    private static int tint(ItemStack tool, int tintIndex) {
        if (tintIndex % ToolModel.PICTURES_PER_LAYER != 0) return NO_TINT;
        MaterialToolItem item = (MaterialToolItem) tool.getItem();
        List<ToolLayer> layers = item.properties().layers();
        ToolMaterials materials = tool.getOrDefault(GTDataComponents.TOOL_MATERIALS, ToolAssets.fallbackOf(item));
        return layers.get(tintIndex / ToolModel.PICTURES_PER_LAYER).part().of(materials).colors().opaqueArgb(MatterState.SOLID);
    }
}
