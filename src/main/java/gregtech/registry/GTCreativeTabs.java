package gregtech.registry;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** One creative tab per material form, as in the original mod. */
public final class GTCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    private GTCreativeTabs() {}

    public static void register(IEventBus modBus) {
        GTMaterialItems.all().keySet().stream()
                .filter(form -> !form.hasTag(MaterialTags.HIDDEN_FORM))
                .forEach(form -> addTab(form, List.of(GTMaterialItems.all().get(form))));
        GTOreBlocks.all().entrySet().stream()
                .collect(Collectors.groupingBy(entry -> entry.getKey().form(), LinkedHashMap::new,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())))
                .forEach(GTCreativeTabs::addTab);
        TABS.register(modBus);
    }

    /** Translation key for the title of a form's tab. */
    public static String titleKey(MaterialForm form) {
        return "itemGroup." + GregTech.MOD_ID + "." + ResourceNames.toSnakeCase(form.name());
    }

    /** @param contents one or more sets of items, which the tab shows one after the other */
    private static void addTab(MaterialForm form, List<? extends Map<Material, ? extends ItemLike>> contents) {
        List<? extends ItemLike> visibleItems = contents.stream()
                .flatMap(items -> items.entrySet().stream())
                .filter(entry -> !entry.getKey().hidden())
                .map(Map.Entry::getValue)
                .toList();
        if (visibleItems.isEmpty()) return;

        TABS.register(ResourceNames.toSnakeCase(form.name()), () -> CreativeModeTab.builder()
                .title(Component.translatable(titleKey(form)))
                .icon(() -> new ItemStack(visibleItems.getFirst()))
                .displayItems((parameters, output) -> visibleItems.forEach(output::accept))
                .build());
    }
}
