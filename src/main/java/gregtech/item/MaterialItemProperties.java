package gregtech.item;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import net.minecraft.world.item.Item;

/** What all items of a material share, whether they are blocks or not. */
final class MaterialItemProperties {
    private MaterialItemProperties() {}

    /** Items that contain anything unburnable survive fire and lava, as in the original's world tick. */
    static Item.Properties of(MaterialForm form, Material material, Item.Properties properties) {
        return unburnable(form, material) ? properties.fireResistant() : properties;
    }

    static boolean unburnable(MaterialForm form, Material material) {
        if (material.hasTag(MaterialTags.UNBURNABLE)) return true;
        MaterialCatalog catalog = MaterialCatalog.get();
        for (MaterialAmount byproduct : form.byproducts()) if (catalog.material(byproduct.material()).hasTag(MaterialTags.UNBURNABLE)) return true;
        return false;
    }
}
