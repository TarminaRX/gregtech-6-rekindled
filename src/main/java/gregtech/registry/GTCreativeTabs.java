package gregtech.registry;

import gregtech.GregTech;
import gregtech.item.MaterialItem;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;

/** One creative tab per material form, as in the original mod. */
public final class GTCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private GTCreativeTabs() {}

    public static void register(IEventBus modBus) {
        GTMaterialItems.all().keySet().stream()
                .filter(form -> !form.hasTag(MaterialTags.HIDDEN_FORM))
                .forEach(GTCreativeTabs::addTab);
        TABS.register(modBus);
    }

    /** Translation key for the title of a form's tab. */
    public static String titleKey(MaterialForm form) {
        return "itemGroup." + GregTech.MOD_ID + "." + ResourceNames.toSnakeCase(form.name());
    }

    private static void addTab(MaterialForm form) {
        List<DeferredItem<MaterialItem>> visibleItems = GTMaterialItems.all().get(form).entrySet().stream()
                .filter(entry -> !entry.getKey().hidden())
                .map(Map.Entry::getValue)
                .toList();
        if (visibleItems.isEmpty()) return;

        TABS.register(ResourceNames.toSnakeCase(form.name()), () -> CreativeModeTab.builder()
                .title(Component.translatable(titleKey(form)))
                .icon(() -> visibleItems.getFirst().toStack())
                .displayItems((parameters, output) -> visibleItems.forEach(output::accept))
                .build());
    }
}
