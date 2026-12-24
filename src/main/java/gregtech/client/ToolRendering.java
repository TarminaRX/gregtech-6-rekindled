package gregtech.client;

import gregtech.material.MaterialCatalog;
import gregtech.material.MatterState;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTTools;
import gregtech.resource.MaterialAssets;
import gregtech.resource.ToolAssets;
import gregtech.tool.ToolMaterials;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import java.util.Map;

/** Gives tools the shape and tint of the materials of their head and handle. */
final class ToolRendering {
    /** The original draws a tool without materials like this. The item model of the tool has to match. */
    private static final ToolMaterials FALLBACK = ToolMaterials.of("Steel", "Spruce");
    private static final int HANDLE_LAYER = 0;
    private static final int HEAD_LAYER = 2;
    private static final int NO_TINT = -1;

    private ToolRendering() {}

    static void addPartModels(ModelEvent.RegisterAdditional event) {
        ToolAssets.partForms().forEach(form -> MaterialCatalog.get().materials().forEach(material ->
                event.register(ModelResourceLocation.standalone(MaterialAssets.sharedModel(form, material)))));
    }

    static void useMaterialModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        models.computeIfPresent(ModelResourceLocation.inventory(GTTools.HARD_HAMMER.getId()),
                (id, model) -> new ToolModel(model, GTTools.HARD_HAMMER_HEAD, models));
    }

    static void addTints(RegisterColorHandlersEvent.Item event) {
        event.register(ToolRendering::tint, GTTools.HARD_HAMMER);
    }

    private static int tint(ItemStack tool, int layer) {
        ToolMaterials materials = tool.getOrDefault(GTDataComponents.TOOL_MATERIALS, FALLBACK);
        return switch (layer) {
            case HANDLE_LAYER -> materials.handle().colors().opaqueArgb(MatterState.SOLID);
            case HEAD_LAYER -> materials.head().colors().opaqueArgb(MatterState.SOLID);
            default -> NO_TINT;
        };
    }
}
