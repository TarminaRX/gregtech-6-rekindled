package gregtech.recipe.viewer;

import com.google.gson.reflect.TypeToken;
import gregtech.bee.BumblebeeItem;
import gregtech.item.FluidDisplayItem;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What the original kept out of NEI's list of items. */
public final class HiddenItems {
    /** Setting: Bumblebees (visibility). Off in the original, which only shows the bumblebees of a hive. */
    static final boolean SHOW_BUMBLEBEES = false;
    /** Setting: HiddenGTItems (visibility). Machines that the original registers but hides. */
    static final boolean SHOW_HIDDEN_ITEMS = false;

    private record Machine(int id, boolean hidden) {}

    private HiddenItems() {}

    /**
     * The original's own item for showing a fluid, which a viewer does not need as it shows the fluid itself, bumblebees,
     * and machines that the original hides.
     */
    public static List<ItemStack> all() {
        Set<Item> hidden = new LinkedHashSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof FluidDisplayItem || !SHOW_BUMBLEBEES && item instanceof BumblebeeItem) hidden.add(item);
        }
        if (!SHOW_HIDDEN_ITEMS) {
            for (Machine machine : ReferenceDataLoader.read("machines.json", new TypeToken<List<Machine>>() {})) {
                if (machine.hidden) hidden.addAll(OldItems.find(OldItems.MACHINES, machine.id));
            }
        }
        return hidden.stream().map(ItemStack::new).toList();
    }
}
