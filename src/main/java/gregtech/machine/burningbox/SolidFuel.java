package gregtech.machine.burningbox;

import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.registry.DustPiles;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.Optional;

/**
 * What burning an item gives.
 *
 * @param items   how many items burn at once; more than one if a single one leaves too little ash for an item
 * @param energy  energy of all of them together, before losses
 * @param residue ashes or an empty container, or an empty stack
 */
record SolidFuel(int items, long energy, ItemStack residue) {
    private static final long ENERGY_PER_BURN_TICK = 25;
    private static final int MOST_ITEMS_AT_ONCE = 63;

    /** The fuel value of an item, or empty if it does not burn here. Lava is left to other machines. */
    static Optional<SolidFuel> of(ItemStack stack) {
        long energy = stack.getBurnTime(RecipeType.SMELTING) * ENERGY_PER_BURN_TICK;
        if (energy <= 0 || containsLava(stack) || containsExplosives(stack)) return Optional.empty();
        if (stack.hasCraftingRemainingItem()) {
            return Optional.of(new SolidFuel(1, energy, stack.getCraftingRemainingItem()));
        }

        MaterialAmount ashes = ashesOf(stack);
        if (ashes == null) return Optional.of(new SolidFuel(1, energy, ItemStack.EMPTY));
        for (int items = 1; items <= MOST_ITEMS_AT_ONCE; items++) {
            ItemStack pile = DustPiles.of(MaterialCatalog.get().material(ashes.material()), ashes.amount() * items);
            if (!pile.isEmpty()) return Optional.of(new SolidFuel(items, energy * items, pile));
        }
        return Optional.empty();
    }

    /** Only one kind of ash comes out: that of the first ingredient which leaves any. */
    private static MaterialAmount ashesOf(ItemStack stack) {
        MaterialAmount ashes = null;
        for (MaterialAmount content : FuelContents.of(stack)) {
            MaterialAmount target = MaterialCatalog.get().material(content.material()).resultOf(ProcessingStep.BURNING);
            long amount = MaterialUnits.convert(content.amount(), MaterialUnits.UNIT, target.amount(), Rounding.DOWN);
            if (amount <= 0) continue;
            if (ashes == null) ashes = new MaterialAmount(target.material(), amount);
            else if (ashes.material().equals(target.material())) {
                ashes = new MaterialAmount(ashes.material(), ashes.amount() + amount);
            }
        }
        return ashes;
    }

    private static boolean containsLava(ItemStack stack) {
        return FluidUtil.getFluidContained(stack).filter(fluid -> fluid.is(FluidTags.LAVA)).isPresent();
    }

    private static boolean containsExplosives(ItemStack stack) {
        return FuelContents.of(stack).stream()
                .anyMatch(content -> MaterialCatalog.get().material(content.material()).hasTag("PROPERTIES.EXPLOSIVE"));
    }
}
