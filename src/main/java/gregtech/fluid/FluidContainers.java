package gregtech.fluid;

import gregtech.registry.GTBottles;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTanks;
import gregtech.registry.GTWoods;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Fills and empties the containers that players hold: buckets, bottles, and anything that offers NeoForge's capability.
 *
 * <p>Vanilla only knows water and lava as fluids. The original adds milk, mushroom stew and potions, and so does this.
 *
 * <p>All methods look at a single item, whatever the size of the stack, and never change the stack they are given.
 */
public final class FluidContainers {
    private static final List<FixedContainer> FIXED = new ArrayList<>();

    static {
        PotionFluids.addTo(FIXED::add);
        FIXED.add(new FixedContainer(Items.BUCKET, new ItemStack(Items.MILK_BUCKET), GTFluids.get("milk"), 1000));
        FIXED.add(new FixedContainer(Items.BOWL, new ItemStack(Items.MUSHROOM_STEW), GTFluids.get("mushroomsoup"), 1000));
        FIXED.add(new FixedContainer(Items.GLASS_BOTTLE, GTTanks.MERCURY_BOTTLE.toStack(), GTFluids.get("mercury"), 144));
        FIXED.add(new FixedContainer(Items.GLASS_BOTTLE, GTWoods.GLUE_BOTTLE.toStack(), GTFluids.get("glue"), GTBottles.CAPACITY));
        GTBottles.byFluid().forEach((fluid, bottle) -> FIXED.add(
                new FixedContainer(Items.GLASS_BOTTLE, bottle.toStack(), GTFluids.get(fluid), GTBottles.CAPACITY)));
    }

    /** A container after something was put in. */
    public record Filled(ItemStack container, int amount) {}

    private FluidContainers() {}

    /** Creates the list, if that has not happened yet. Needs all items to be registered. */
    public static void load() {}

    /** What is in one of these, or an empty stack. */
    public static FluidStack contentsOf(ItemStack stack) {
        Optional<FixedContainer> fixed = findFull(stack);
        if (fixed.isPresent()) return fixed.get().contents();
        IFluidHandlerItem tank = tankOf(stack);
        return tank == null ? FluidStack.EMPTY : tank.drain(Integer.MAX_VALUE, FluidAction.SIMULATE);
    }

    /** One of these after taking exactly that much out of it, or empty if that is not possible. */
    public static Optional<ItemStack> drain(ItemStack stack, int amount) {
        if (amount <= 0) return Optional.empty();
        Optional<FixedContainer> fixed = findFull(stack);
        if (fixed.isPresent()) return fixed.filter(found -> found.amount() == amount).map(found -> new ItemStack(found.empty()));
        IFluidHandlerItem tank = tankOf(stack);
        if (tank == null || tank.drain(amount, FluidAction.SIMULATE).getAmount() != amount) return Optional.empty();
        tank.drain(amount, FluidAction.EXECUTE);
        return Optional.of(tank.getContainer());
    }

    /** One of these with as much as possible of a fluid in it, or empty if nothing goes in. */
    public static Optional<Filled> fill(ItemStack stack, FluidStack available) {
        if (stack.isEmpty() || available.isEmpty()) return Optional.empty();
        for (FixedContainer fixed : FIXED) {
            if (stack.is(fixed.empty()) && available.is(fixed.fluid())) {
                return available.getAmount() < fixed.amount() ? Optional.empty()
                        : Optional.of(new Filled(fixed.full().copy(), fixed.amount()));
            }
        }
        IFluidHandlerItem tank = tankOf(stack);
        int filled = tank == null ? 0 : tank.fill(available.copy(), FluidAction.EXECUTE);
        return filled <= 0 ? Optional.empty() : Optional.of(new Filled(tank.getContainer(), filled));
    }

    /** Swaps one of the held items for another. The rest of the stack stays in the hand. */
    public static void replaceHeld(Player player, InteractionHand hand, ItemStack replacement) {
        player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, replacement));
    }

    private static Optional<FixedContainer> findFull(ItemStack stack) {
        return FIXED.stream().filter(fixed -> ItemStack.isSameItemSameComponents(fixed.full(), stack)).findFirst();
    }

    private static IFluidHandlerItem tankOf(ItemStack stack) {
        return stack.isEmpty() ? null : stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
    }
}
