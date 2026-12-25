package gregtech.fluid;

import gregtech.drink.Drinks;
import gregtech.drink.Drinks.Container;
import gregtech.registry.GTBottles;
import gregtech.registry.GTFluids;
import gregtech.registry.GTWoodenBuckets;
import gregtech.registry.OldItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Fills and empties the containers that players hold: buckets, bottles, and anything that offers NeoForge's capability.
 *
 * <p>Vanilla only knows water and lava as fluids. The original adds milk, mushroom stew and potions, and so does this.
 *
 * <p>All methods look at a single item, whatever the size of the stack, and never change the stack they are given.
 */
public final class FluidContainers {
    /** By the item, because there are hundreds of them and machines ask all the time. All potions are one item. */
    private static final Map<Item, List<FixedContainer>> FULL = new HashMap<>();
    private static final Map<Item, List<FixedContainer>> EMPTY = new HashMap<>();

    static {
        PotionFluids.addTo(FluidContainers::add);
        add(new FixedContainer(Items.BUCKET, new ItemStack(Items.MILK_BUCKET), GTFluids.get("milk"), 1000));
        add(new FixedContainer(Items.BOWL, new ItemStack(Items.MUSHROOM_STEW), GTFluids.get("mushroomsoup"), 1000));
        Drinks.bottles().forEach(bottle -> OldItems.find(GTBottles.ORIGINAL_ID, bottle.id()).forEach(full -> add(bottle, Items.GLASS_BOTTLE, full)));
        GTWoodenBuckets.byId().forEach((id, full) ->
                add(full.get().bucket(), GTWoodenBuckets.byId().get(id - id % GTWoodenBuckets.VARIANTS).get(), full.get()));
    }

    /** A container after something was put in. */
    public record Filled(ItemStack container, int amount) {}

    private FluidContainers() {}

    private static void add(FixedContainer container) {
        FULL.computeIfAbsent(container.full().getItem(), item -> new ArrayList<>()).add(container);
        EMPTY.computeIfAbsent(container.empty(), item -> new ArrayList<>()).add(container);
    }

    /** What comes out of it goes first. It can be filled with other fluids as well, and forgets which one that was. */
    private static void add(Container container, Item empty, Item full) {
        if (container.contents() == null) return;
        String main = container.contents().fluid();
        add(new FixedContainer(empty, new ItemStack(full), GTFluids.get(main), container.contents().amount()));
        container.filledFrom().forEach((fluid, amount) -> {
            if (!fluid.equals(main)) add(new FixedContainer(empty, new ItemStack(full), GTFluids.get(fluid), amount));
        });
    }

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
        for (FixedContainer fixed : EMPTY.getOrDefault(stack.getItem(), List.of())) {
            if (available.is(fixed.fluid())) {
                return available.getAmount() < fixed.amount() ? Optional.empty()
                        : Optional.of(new Filled(fixed.full().copy(), fixed.amount()));
            }
        }
        IFluidHandlerItem tank = tankOf(stack);
        int filled = tank == null ? 0 : tank.fill(available.copy(), FluidAction.EXECUTE);
        return filled <= 0 ? Optional.empty() : Optional.of(new Filled(tank.getContainer(), filled));
    }

    /** What fits into a bottle or bucket although something else comes out again, such as the honey of other mods. */
    public record Substitute(Item empty, ItemStack full, FluidStack fluid) {}

    public static Stream<Substitute> substitutes() {
        return FULL.values().stream().flatMap(List::stream).filter(fixed -> !findFull(fixed.full()).orElseThrow().equals(fixed))
                .map(fixed -> new Substitute(fixed.empty(), fixed.full().copy(), fixed.contents()));
    }

    /** Swaps one of the held items for another. The rest of the stack stays in the hand. */
    public static void replaceHeld(Player player, InteractionHand hand, ItemStack replacement) {
        player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, replacement));
    }

    private static Optional<FixedContainer> findFull(ItemStack stack) {
        return FULL.getOrDefault(stack.getItem(), List.of()).stream().filter(fixed -> ItemStack.isSameItemSameComponents(fixed.full(), stack)).findFirst();
    }

    private static IFluidHandlerItem tankOf(ItemStack stack) {
        return stack.isEmpty() ? null : stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
    }
}
