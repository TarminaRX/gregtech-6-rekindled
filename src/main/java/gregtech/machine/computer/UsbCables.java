package gregtech.machine.computer;

import gregtech.item.UsbData;
import gregtech.machine.extender.Neighbour;
import gregtech.recipe.AutocrafterRecipes;
import gregtech.recipe.PrinterRecipes;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.ReplicatorRecipes;
import gregtech.registry.GTTechnology;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Lets machines find data on a USB cable as if it was a stick, if there is a {@link UsbPort} next to them. */
public final class UsbCables {
    private static final int NUMBER_BEFORE_FIRST_STICK = 32000;

    private UsbCables() {}

    /**
     * What a machine works with instead of what lies in one of its slots.
     *
     * @param isPlan whether the slot is only for plans
     * @return a stick with the data of a neighbour instead of a cable, or the stack itself
     */
    public static ItemStack read(Level level, BlockPos pos, RecipeMap recipes, ItemStack stack, boolean isPlan) {
        if (recipes == AutocrafterRecipes.AUTOCRAFTER) return isPlan ? read(level, pos, stack, 1, true) : stack;
        if (recipes == PrinterRecipes.PRINTER) return read(level, pos, stack, 1, false);
        return recipes == ReplicatorRecipes.REPLICATOR ? read(level, pos, stack, 3, false) : stack;
    }

    private static ItemStack read(Level level, BlockPos pos, ItemStack stack, int tier, boolean onlyBlueprints) {
        if (level == null || !UsbItems.CABLE.includes(stack, tier)) return stack;
        for (Direction direction : Direction.values()) {
            Neighbour neighbour = Neighbour.next(level, pos, direction);
            UsbData data = neighbour.block() instanceof UsbPort port ? port.readUsb(neighbour.side(), tier) : null;
            if (data == null || onlyBlueprints && !data.kind().equals(UsbData.BLUEPRINT)) continue;
            return data.writeTo(GTTechnology.get(NUMBER_BEFORE_FIRST_STICK + tier).toStack());
        }
        return stack;
    }
}
