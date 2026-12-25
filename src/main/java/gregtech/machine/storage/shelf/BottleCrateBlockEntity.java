package gregtech.machine.storage.shelf;

import gregtech.registry.GTMassStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.state.BlockState;

import java.util.stream.IntStream;

/** Nine places for bottles. They stay in when the crate is picked up. */
public final class BottleCrateBlockEntity extends OpenShelfBlockEntity {
    public static final int SLOTS = 9;
    private static final int STACK = 64;

    public BottleCrateBlockEntity(BlockPos pos, BlockState state) {
        super(GTMassStorage.BOTTLE_CRATE_ENTITY.get(), pos, state, SLOTS, STACK);
    }

    /** Bottles, and whatever leaves one behind. */
    @Override
    protected boolean fits(ItemStack stack) {
        return stack.getItem() instanceof PotionItem || stack.is(Items.GLASS_BOTTLE) || stack.is(Items.EXPERIENCE_BOTTLE)
                || stack.is(Items.HONEY_BOTTLE) || stack.is(Items.DRAGON_BREATH) || stack.is(Items.OMINOUS_BOTTLE)
                || stack.getCraftingRemainingItem().is(Items.GLASS_BOTTLE);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (stacks().stream().anyMatch(stack -> !stack.isEmpty())) components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(stacks()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        ItemContainerContents contents = components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        IntStream.range(0, SLOTS).forEach(slot -> set(slot, slot < contents.getSlots() ? contents.getStackInSlot(slot) : ItemStack.EMPTY));
    }
}
