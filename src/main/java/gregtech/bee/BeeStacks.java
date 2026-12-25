package gregtech.bee;

import gregtech.registry.GTBees;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Bees and combs as items. Everything else about a stack, such as a name, stays with it. */
public final class BeeStacks implements HiveProcess.Stacks<ItemStack> {
    static final BeeStacks INSTANCE = new BeeStacks();

    private BeeStacks() {}

    /** The bee, or null if it is something else. */
    public static @Nullable BumblebeeItem itemOf(ItemStack stack) {
        return stack.getItem() instanceof BumblebeeItem bee ? bee : null;
    }

    /** Whether it is a bee in this stage, scanned or not. */
    public static boolean is(ItemStack stack, BeeStage life) {
        BumblebeeItem bee = itemOf(stack);
        return bee != null && bee.stage().life() == life;
    }

    public static ItemStack with(ItemStack stack, BeeStage stage) {
        BumblebeeItem bee = itemOf(stack);
        return bee == null || bee.stage() == stage ? stack.copy() : stack.transmuteCopy(GTBees.bee(bee.kind(), stage), stack.getCount());
    }

    public static ItemStack create(BeeKind kind, BeeStage stage, int count, Genes genes) {
        ItemStack stack = new ItemStack(GTBees.bee(kind, stage), count);
        stack.set(GTBees.GENES, genes);
        return stack;
    }

    @Override
    public boolean isEmpty(ItemStack stack) {
        return stack.isEmpty();
    }

    @Override
    public ItemStack empty() {
        return ItemStack.EMPTY;
    }

    @Override
    public int count(ItemStack stack) {
        return stack.getCount();
    }

    @Override
    public ItemStack withCount(ItemStack stack, int count) {
        return stack.copyWithCount(count);
    }

    @Override
    public @Nullable BeeKind kind(ItemStack stack) {
        BumblebeeItem bee = itemOf(stack);
        return bee == null ? null : bee.kind();
    }

    @Override
    public BeeStage stage(ItemStack stack) {
        return ((BumblebeeItem) stack.getItem()).stage();
    }

    @Override
    public ItemStack withStage(ItemStack stack, BeeStage stage) {
        return with(stack, stage);
    }

    @Override
    public @Nullable Genes genes(ItemStack stack) {
        return stack.get(GTBees.GENES);
    }

    @Override
    public ItemStack withGenes(ItemStack stack, Genes genes) {
        ItemStack changed = stack.copy();
        changed.set(GTBees.GENES, genes);
        return changed;
    }

    @Override
    public ItemStack bee(BeeKind kind, BeeStage stage, Genes genes) {
        return create(kind, stage, 1, genes);
    }

    @Override
    public ItemStack comb(Comb comb) {
        return new ItemStack(GTBees.comb(comb));
    }

    @Override
    public boolean fitTogether(ItemStack present, ItemStack added) {
        return ItemStack.isSameItemSameComponents(present, added) && present.getCount() + added.getCount() <= present.getMaxStackSize();
    }
}
