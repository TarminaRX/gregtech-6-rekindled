package gregtech.config;

import gregtech.GregTech;
import gregtech.block.OreBlockType;
import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCasings;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTStorageBlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The client settings HiddenGTMaterials and OreBlocks, which add to the creative tabs of forms. */
@EventBusSubscriber(modid = GregTech.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class CreativeTabSettings {
    private CreativeTabSettings() {}

    @SubscribeEvent
    static void fill(BuildCreativeModeTabContentsEvent event) {
        ResourceLocation tab = event.getTabKey().location();
        if (!tab.getNamespace().equals(GregTech.MOD_ID)) return;
        extra(tab.getPath()).forEach(item -> event.accept(new ItemStack(item)));
    }

    /** What the settings add to the tab of this name. */
    static List<ItemLike> extra(String tab) {
        List<ItemLike> extra = new ArrayList<>();
        if (GTConfig.Client.HIDDEN_MATERIALS.get()) {
            for (Map<MaterialForm, ? extends Map<Material, ? extends Supplier<? extends ItemLike>>> all
                    : List.of(GTMaterialItems.all(), GTCasings.all(), GTStorageBlocks.all())) {
                all.forEach((form, items) -> {
                    if (ResourceNames.toSnakeCase(form.name()).equals(tab)) addHidden(extra, items);
                });
            }
        }
        OreBlockType stone = OreBlockTypes.all().getFirst();
        OreBlockType small = OreBlockTypes.get(stone.host(), OreKind.SMALL);
        for (OreBlockType shown : List.of(stone, small)) {
            if (ResourceNames.toSnakeCase(shown.form().name()).equals(tab) && GTConfig.Client.HIDDEN_MATERIALS.get()) addHidden(extra, GTOreBlocks.all().get(shown));
        }
        // As the original, which gave every kind of ore block a tab of its own, in the order of the grounds.
        if (GTConfig.Client.ORE_BLOCKS.get() && ResourceNames.toSnakeCase(stone.form().name()).equals(tab)) {
            for (OreBlockType type : OreBlockTypes.all()) {
                if (type == stone || type == small) continue;
                GTOreBlocks.all().get(type).forEach((material, block) -> {
                    if (!material.hidden() || GTConfig.Client.HIDDEN_MATERIALS.get()) extra.add(block.get());
                });
            }
        }
        return extra;
    }

    private static void addHidden(List<ItemLike> extra, Map<Material, ? extends Supplier<? extends ItemLike>> items) {
        items.forEach((material, item) -> {
            if (material.hidden()) extra.add(item.get());
        });
    }
}
