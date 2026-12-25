package gregtech.machine.handwork;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.ResourceNames;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Finds the coins that a mold makes. */
final class Coinage {
    private Coinage() {}

    /** One coin without a picture on it, or an empty stack if there is none of the material. */
    static ItemStack coinOf(Material material) {
        return BuiltInRegistries.ITEM.getOptional(GregTech.id("coin/" + ResourceNames.toSnakeCase(material.name())))
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }
}
