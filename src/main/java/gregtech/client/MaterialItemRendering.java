package gregtech.client;

import gregtech.item.MaterialItem;
import gregtech.registry.GTMaterialItems;
import gregtech.resource.MaterialAssets;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Map;
import java.util.stream.Stream;

/** Gives material items their look: one model per form and texture set, tinted in the colour of the material. */
final class MaterialItemRendering {
    private static final int TINTED_LAYER = 0;
    private static final int NO_TINT = -1;

    private MaterialItemRendering() {}

    static void addSharedModels(ModelEvent.RegisterAdditional event) {
        GTMaterialItems.all().forEach((form, items) -> items.keySet().forEach(material ->
                event.register(ModelResourceLocation.standalone(MaterialAssets.sharedModel(form, material)))));
    }

    static void useSharedModels(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        GTMaterialItems.all().forEach((form, items) -> items.forEach((material, item) -> {
            BakedModel shared = models.get(ModelResourceLocation.standalone(MaterialAssets.sharedModel(form, material)));
            models.put(ModelResourceLocation.inventory(item.getId()), shared);
        }));
    }

    static void addTints(RegisterColorHandlersEvent.Item event) {
        allItems().forEach(entry -> {
            MaterialItem item = entry.get();
            int tint = item.material().colors().opaqueArgb(item.form().matterState());
            event.register((stack, layer) -> layer == TINTED_LAYER ? tint : NO_TINT, item);
        });
    }

    private static Stream<DeferredItem<MaterialItem>> allItems() {
        return GTMaterialItems.all().values().stream().flatMap(items -> items.values().stream());
    }
}
