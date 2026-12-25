package gregtech.recipe;

import gregtech.fluid.FluidContainers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Fills and empties whatever holds a fluid.
 *
 * <p>Bottles, buckets and bowls are either empty or full, so there is a recipe for each. Drums, measuring pots and the
 * containers of other mods can hold any amount. As in the original, they are always emptied if there is anything in them,
 * and only filled if there is enough to make them completely full.
 */
final class CannerContainers {
    private static final long ENERGY_PER_TICK = 16;
    private static final int FLUID_PER_TICK = 64;
    private static final int SHORTEST = 16;

    private CannerContainers() {}

    /** For everything that turns into another item when it is filled. */
    static List<MachineRecipe> recipes() {
        List<MachineRecipe> recipes = new ArrayList<>();
        Stream<ItemStack> items = BuiltInRegistries.ITEM.stream().filter(item -> !(item instanceof PotionItem)).map(ItemStack::new);
        Stream<ItemStack> potions = BuiltInRegistries.POTION.holders().flatMap(potion -> Stream.of(
                PotionContents.createItemStack(Items.POTION, potion), PotionContents.createItemStack(Items.SPLASH_POTION, potion)));
        Stream.concat(items, potions).forEach(full -> {
            FluidStack contents = FluidContainers.contentsOf(full);
            if (contents.isEmpty()) return;
            ItemStack empty = FluidContainers.drain(full, contents.getAmount()).orElse(ItemStack.EMPTY);
            // The cells of batteries break, which is in the exported recipes.
            if (empty.isEmpty()) return;
            recipes.add(empty(full, empty, isWaterBottle(full) ? FluidStack.EMPTY : contents));
            FluidContainers.fill(empty, contents).filter(filled -> ItemStack.matches(filled.container(), full))
                    .ifPresent(filled -> recipes.add(fill(empty, full, contents)));
        });
        FluidContainers.substitutes().forEach(other -> recipes.add(fill(new ItemStack(other.empty()), other.full(), other.fluid())));
        return recipes;
    }

    /** The original gives nothing back for those, because water is free. */
    private static boolean isWaterBottle(ItemStack stack) {
        return stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
    }

    /** Works out what to do with the first slot that has a tank in it. */
    static Optional<MachineRecipe> find(MachineInputs inputs) {
        for (ItemStack stack : inputs.items()) {
            ItemStack container = stack.copyWithCount(1);
            FluidStack contents = FluidContainers.contentsOf(container);
            if (!contents.isEmpty()) {
                return FluidContainers.drain(container, contents.getAmount()).map(empty -> empty(container, empty, contents));
            }
            ItemStack full = fillUp(container, inputs.fluids().isEmpty() ? FluidStack.EMPTY : inputs.fluids().getFirst());
            if (!full.isEmpty()) return Optional.of(fill(container, full, FluidContainers.contentsOf(full)));
        }
        return Optional.empty();
    }

    /** An empty stack if that is not possible. */
    private static ItemStack fillUp(ItemStack container, FluidStack available) {
        IFluidHandlerItem tank = tankOf(container.copy());
        if (tank == null || available.isEmpty() || capacityOf(tank) <= 0 || capacityOf(tank) > available.getAmount()) return ItemStack.EMPTY;
        return tank.fill(available.copy(), FluidAction.EXECUTE) > 0 ? tank.getContainer() : ItemStack.EMPTY;
    }

    static boolean isTank(ItemStack stack) {
        IFluidHandlerItem tank = tankOf(stack);
        return tank != null && capacityOf(tank) > 0;
    }

    private static int capacityOf(IFluidHandlerItem tank) {
        return tank.getTanks() == 0 ? 0 : tank.getTankCapacity(0);
    }

    private static @Nullable IFluidHandlerItem tankOf(ItemStack stack) {
        return stack.isEmpty() ? null : stack.getCapability(Capabilities.FluidHandler.ITEM);
    }

    private static MachineRecipe fill(ItemStack empty, ItemStack full, FluidStack fluid) {
        return new MachineRecipe(List.of(RecipeInput.used(empty)), List.of(RecipeOutput.certain(full)),
                List.of(fluid), List.of(), ENERGY_PER_TICK, durationFor(fluid));
    }

    private static MachineRecipe empty(ItemStack full, ItemStack empty, FluidStack fluid) {
        return new MachineRecipe(List.of(RecipeInput.used(full)), empty.isEmpty() ? List.of() : List.of(RecipeOutput.certain(empty)),
                List.of(), fluid.isEmpty() ? List.of() : List.of(fluid), ENERGY_PER_TICK, durationFor(fluid));
    }

    private static long durationFor(FluidStack fluid) {
        return Math.max(fluid.getAmount() / FLUID_PER_TICK, SHORTEST);
    }
}
