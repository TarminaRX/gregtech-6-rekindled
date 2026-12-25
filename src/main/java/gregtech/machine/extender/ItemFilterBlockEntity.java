package gregtech.machine.extender;

import gregtech.item.FluidDisplayItem;
import gregtech.registry.GTExtenders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/** A filter with a sample of everything it lets through. */
public final class ItemFilterBlockEntity extends FilterBlockEntity<ItemFilterSettings> {
    public ItemFilterBlockEntity(BlockPos pos, BlockState state) {
        super(GTExtenders.ITEM_FILTER_ENTITY.get(), pos, state, GTExtenders.ITEM_FILTER_SETTINGS, ItemFilterSettings.EMPTY);
    }

    @Override
    boolean isInverted(ItemFilterSettings settings) {
        return settings.inverted();
    }

    @Override
    ItemFilterSettings inverted(ItemFilterSettings settings) {
        return new ItemFilterSettings(settings.samples(), !settings.inverted());
    }

    void setSlots(List<ItemStack> slots) {
        setSettings(settings().withSlots(slots));
    }

    /** A sample without any data stands for its item with whatever data. */
    private boolean isListed(ItemStack stack) {
        return settings().samples().nonEmptyStream().anyMatch(sample -> matches(sample, stack));
    }

    private static boolean matches(ItemStack sample, ItemStack stack) {
        return sample.isComponentsPatchEmpty() ? ItemStack.isSameItem(sample, stack) : ItemStack.isSameItemSameComponents(sample, stack);
    }

    @Override
    boolean allows(ItemStack stack) {
        return isListed(stack) != isInverted();
    }

    @Override
    boolean allows(FluidStack fluid) {
        return !fluid.isEmpty() && settings().samples().nonEmptyStream()
                .anyMatch(sample -> FluidDisplayItem.fluidIn(sample).is(fluid.getFluid())) != isInverted();
    }

    /** What an inverted one prefers cannot be told. */
    @Override
    public @Nullable Predicate<ItemStack> logisticsFilter(@Nullable Direction side) {
        return isInverted() ? null : this::isListed;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ItemFilterMenu(id, inventory, this);
    }
}
