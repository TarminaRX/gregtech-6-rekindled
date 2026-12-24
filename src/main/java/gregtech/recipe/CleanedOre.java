package gregtech.recipe;

import gregtech.material.Material;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;

/** Small pieces of ore after washing or spinning. Not every material has them, and then the next cleaner form takes over. */
final class CleanedOre {
    /** So many tiny pieces are one whole. */
    static final int TINY_PIECES = 9;

    private CleanedOre() {}

    static ItemStack purified(Material material, int count) {
        return first(material, count, "crushedPurified", "crushedCentrifuged", "dust");
    }

    static ItemStack purifiedTiny(Material material, int count) {
        return first(material, count, "crushedPurifiedTiny", "crushedCentrifugedTiny", "dustTiny");
    }

    static ItemStack centrifugedTiny(Material material, int count) {
        return first(material, count, "crushedCentrifugedTiny", "dustTiny");
    }

    static boolean exists(String form, Material material) {
        return !MaterialItemLookup.stack(form, material, 1).isEmpty();
    }

    private static ItemStack first(Material material, int count, String... forms) {
        for (String form : forms) {
            ItemStack stack = MaterialItemLookup.stack(form, material, count);
            if (!stack.isEmpty()) return stack;
        }
        return ItemStack.EMPTY;
    }
}
