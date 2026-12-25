package gregtech.machine.extender;

import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.GTExtenders;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import gregtech.resource.MaterialItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Lets all items of one form through, such as plates of every material. Fluids always pass, and items only once it is set. */
public final class FormFilterBlockEntity extends FilterBlockEntity<FormFilterSettings> {
    private String knownName = "";
    private @Nullable MaterialForm known;

    public FormFilterBlockEntity(BlockPos pos, BlockState state) {
        super(GTExtenders.FORM_FILTER_ENTITY.get(), pos, state, GTExtenders.FORM_FILTER_SETTINGS, FormFilterSettings.EMPTY);
    }

    @Override
    boolean isInverted(FormFilterSettings settings) {
        return settings.inverted();
    }

    @Override
    FormFilterSettings inverted(FormFilterSettings settings) {
        return new FormFilterSettings(settings.formName(), !settings.inverted());
    }

    public @Nullable MaterialForm form() {
        if (!knownName.equals(settings().formName())) {
            knownName = settings().formName();
            known = settings().form();
        }
        return known;
    }

    private void setForm(@Nullable MaterialForm form) {
        setSettings(new FormFilterSettings(form == null ? "" : form.name(), isInverted()));
    }

    private static TagKey<Item> tagOf(MaterialForm form) {
        return TagKey.create(Registries.ITEM, MaterialItemTags.tagOf(form));
    }

    private static boolean contains(MaterialForm form, ItemStack stack) {
        return stack.is(tagOf(form)) || MaterialItemLookup.contentsOf(stack).stream().anyMatch(content -> content.form().equals(form));
    }

    /** Takes the form of an item. If it has that already, it goes on to the next one that fits. */
    void setTo(ItemStack stack) {
        if (stack.isEmpty()) {
            setForm(null);
            return;
        }
        MaterialForm current = form();
        Optional<MaterialForm> main = MaterialItemLookup.contentOf(stack).map(Content::form);
        if (main.isPresent() && !main.get().equals(current)) {
            setForm(main.get());
            return;
        }
        // Long names say more than short ones.
        MaterialCatalog.get().forms().stream().sorted(Comparator.comparingInt((MaterialForm form) -> form.name().length()).reversed())
                .filter(form -> !form.equals(current) && !form.hasTag("PREFIX.UNIFICATABLE") && !form.hasTag("PREFIX.NO_PREFIX_FILTERING") && contains(form, stack))
                .findFirst().ifPresent(this::setForm);
    }

    @Override
    boolean allows(ItemStack stack) {
        MaterialForm form = form();
        return form != null && contains(form, stack) != isInverted();
    }

    @Override
    boolean allows(FluidStack fluid) {
        return true;
    }

    @Override
    public @Nullable Predicate<ItemStack> logisticsFilter(@Nullable Direction side) {
        MaterialForm form = form();
        return isInverted() || form == null ? null : stack -> contains(form, stack);
    }

    /** Any item of its form, to show what it is for. */
    ItemStack example(RandomSource random) {
        MaterialForm form = form();
        if (form == null) return ItemStack.EMPTY;
        List<Item> items = BuiltInRegistries.ITEM.getTag(tagOf(form)).map(tag -> tag.stream().map(holder -> holder.value()).toList()).orElse(List.of());
        return items.isEmpty() ? ItemStack.EMPTY : new ItemStack(items.get(random.nextInt(items.size())));
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new FormFilterMenu(id, inventory, this);
    }
}
