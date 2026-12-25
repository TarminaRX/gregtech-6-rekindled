package gregtech.pipe.item;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.Predicate;

/** How pipes and hoppers move items: with every call from one slot into one other. */
public final class StackTransfer {
    private static final int FULL_STACK = 64;

    /**
     * @param filter       what may be moved
     * @param largestStack how many may lie in the other slot afterwards
     * @param most         how many are moved at once
     * @param least        how many it takes to move anything
     */
    public record Rule(Predicate<ItemStack> filter, int largestStack, int most, int least) {
        public static final Rule ANYTHING = new Rule(stack -> true, FULL_STACK, FULL_STACK, 1);

        public Rule only(Predicate<ItemStack> filter) {
            return new Rule(filter, largestStack, most, least);
        }

        public static Rule amounts(int largestStack, int most, int least) {
            return new Rule(stack -> true, largestStack, most, least);
        }
    }

    private StackTransfer() {}

    /**
     * Moves the first stack that has a place on the other side.
     *
     * @param from takes back what the other side refuses after all
     * @return how many items were moved
     */
    public static int move(IItemHandler from, IItemHandler to, Rule rule) {
        for (int source = 0; source < from.getSlots(); source++) {
            ItemStack offered = offer(from, source, rule);
            if (offered.isEmpty()) continue;
            for (int target = 0; target < to.getSlots(); target++) {
                int fits = offered.getCount() - to.insertItem(target, offered, true).getCount();
                // Mass storage has far more in a slot, so only a limit below the usual one matters.
                if (rule.largestStack < FULL_STACK) fits = Math.min(fits, rule.largestStack - to.getStackInSlot(target).getCount());
                if (fits < Math.max(1, rule.least)) continue;
                ItemStack taken = from.extractItem(source, fits, false);
                ItemStack refused = to.insertItem(target, taken, false);
                if (!refused.isEmpty()) from.insertItem(source, refused, false);
                return taken.getCount() - refused.getCount();
            }
        }
        return 0;
    }

    /** What a slot would give, or nothing if that is too little or not wanted. */
    public static ItemStack offer(IItemHandler from, int slot, Rule rule) {
        if (from.getStackInSlot(slot).getCount() < rule.least) return ItemStack.EMPTY;
        ItemStack offered = from.extractItem(slot, rule.most, true);
        return offered.isEmpty() || !rule.filter.test(offered) ? ItemStack.EMPTY : offered;
    }
}
