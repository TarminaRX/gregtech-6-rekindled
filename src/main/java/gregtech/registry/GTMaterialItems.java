package gregtech.registry;

import gregtech.GregTech;
import gregtech.item.MaterialItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.projectile.ProjectileForm;
import gregtech.projectile.ProjectileItem;
import gregtech.material.ResourceNames;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registers one item for every combination of material and form that the original mod has an item for. */
public final class GTMaterialItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<MaterialForm, Map<Material, DeferredItem<MaterialItem>>> BY_FORM = createAll();

    private GTMaterialItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    /** All items of one form, in the original order. Empty if the form has no items. */
    public static Collection<DeferredItem<MaterialItem>> ofForm(MaterialForm form) {
        return BY_FORM.getOrDefault(form, Map.of()).values();
    }

    /** The item for a combination, or empty if this mod has none (iron ingots, for example, are vanilla items). */
    public static Optional<DeferredItem<MaterialItem>> find(MaterialForm form, Material material) {
        return Optional.ofNullable(BY_FORM.getOrDefault(form, Map.of()).get(material));
    }

    public static Map<MaterialForm, Map<Material, DeferredItem<MaterialItem>>> all() {
        return BY_FORM;
    }

    private static Map<MaterialForm, Map<Material, DeferredItem<MaterialItem>>> createAll() {
        MaterialCatalog catalog = MaterialCatalog.get();
        Map<MaterialForm, Map<Material, DeferredItem<MaterialItem>>> byForm = new LinkedHashMap<>();
        for (MaterialForm form : catalog.forms()) {
            if (!form.hasItem()) continue;
            Map<Material, DeferredItem<MaterialItem>> byMaterial = new LinkedHashMap<>();
            catalog.materialsWithItem(form).forEach(material -> byMaterial.put(material, create(form, material)));
            byForm.put(form, Collections.unmodifiableMap(byMaterial));
        }
        return Collections.unmodifiableMap(byForm);
    }

    private static DeferredItem<MaterialItem> create(MaterialForm form, Material material) {
        return ITEMS.register(ResourceNames.itemPath(form, material), () -> ProjectileForm.of(form)
                .<MaterialItem>map(projectile -> new ProjectileItem(projectile, form, material)).orElseGet(() -> new MaterialItem(form, material)));
    }
}
