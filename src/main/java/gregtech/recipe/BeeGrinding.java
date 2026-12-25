package gregtech.recipe;

import gregtech.bee.BeeStacks;
import gregtech.bee.BumblebeeItem;
import gregtech.bee.Comb;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTBees;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** All that a mortar leaves of a scanned bumblebee is the paper about it. Honeycombs give wax. */
final class BeeGrinding implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 16;
    private static final long DURATION_OF_COMBS = 64;

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack input = inputs.getFirst();
        BumblebeeItem bee = BeeStacks.itemOf(input);
        if (bee != null && bee.stage().isScanned()) return grind(input, "dustTiny", "Paper", DURATION);
        return input.is(GTBees.comb(Comb.HONEY)) ? grind(input, "dust", "WaxBee", DURATION_OF_COMBS) : Optional.empty();
    }

    /** The genes of the bee do not matter, but they are a part of what the mortar takes. */
    private static Optional<MachineRecipe> grind(ItemStack input, String form, String material, long duration) {
        return Optional.of(new MachineRecipe(List.of(input.copyWithCount(1)),
                List.of(MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1)), ENERGY_PER_TICK, duration));
    }
}
