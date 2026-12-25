package gregtech.machine.handwork;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.ResourceNames;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.function.Function;

/**
 * Where the coins come from that a mold makes. They are a block of their own, which this package knows nothing about.
 *
 * <p>Without any other word it is the item {@code gregtech:coin/<material>}, if there is one.
 */
public final class Coinage {
    private static volatile Function<Material, ItemStack> mint = Coinage::ordinaryCoin;

    private Coinage() {}

    /** @param newMint makes one coin without a picture on it, or an empty stack if there is none of the material */
    public static void use(Function<Material, ItemStack> newMint) {
        mint = newMint;
    }

    static ItemStack coinOf(Material material) {
        return mint.apply(material);
    }

    private static ItemStack ordinaryCoin(Material material) {
        return BuiltInRegistries.ITEM.getOptional(GregTech.id("coin/" + ResourceNames.toSnakeCase(material.name())))
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }
}
