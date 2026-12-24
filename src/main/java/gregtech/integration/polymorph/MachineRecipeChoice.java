package gregtech.integration.polymorph;

import com.illusivesoulworks.polymorph.api.PolymorphApi;
import com.illusivesoulworks.polymorph.api.common.base.IRecipePair;
import com.illusivesoulworks.polymorph.common.capability.AbstractBlockEntityRecipeData;
import com.illusivesoulworks.polymorph.common.util.RecipePair;
import gregtech.GregTech;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * What a player chose in one machine. Polymorph saves it with the block and sends the options to the screen.
 *
 * <p>Machine recipes have no ids, so the choice is remembered by what the recipe makes. The ids that Polymorph needs are
 * only positions in the current list of options.
 */
final class MachineRecipeChoice extends AbstractBlockEntityRecipeData<BasicMachineBlockEntity> {
    private static final String CHOSEN = "chosen";
    /** The options can also change without the inputs, when data packs are reloaded. */
    private static final int REFRESH_INTERVAL = 20;

    /** Icon of the chosen recipe, or empty before the first choice. */
    private ItemStack chosen = ItemStack.EMPTY;
    private MachineInputs shownInputs = new MachineInputs(List.of(), List.of());
    private List<ItemStack> options = List.of();
    private int ticksUntilRefresh;

    MachineRecipeChoice(BasicMachineBlockEntity machine) {
        super(machine);
    }

    static MachineRecipeChoice of(BasicMachineBlockEntity machine) {
        return (MachineRecipeChoice) PolymorphApi.getInstance().getBlockEntityRecipeData(machine);
    }

    /** The chosen recipe if the inputs allow it, otherwise the one that would run without Polymorph. */
    Optional<MachineRecipe> select(MachineInputs inputs) {
        BasicMachineBlockEntity machine = getOwner();
        if (!chosen.isEmpty()) {
            Optional<MachineRecipe> match = machine.recipes().findAll(machine.getLevel(), inputs).stream()
                    .filter(recipe -> ItemStack.matches(recipe.icon(), chosen))
                    .findFirst();
            if (match.isPresent()) {
                // So that it waits for more of this when something runs out, instead of making something else.
                machine.memory().remember(match.get());
                return match;
            }
        }
        return machine.usualRecipe(inputs);
    }

    /** Ignores anything that is not an option, because the inputs may have changed since the player clicked. */
    void choose(ItemStack icon) {
        refreshOptions();
        if (indexOf(icon) < 0) return;
        chosen = icon.copy();
        getOwner().setChanged();
        getOwner().onRecipeSelectionChanged();
        sendRecipesListToListeners();
    }

    /** Only called while a player has the machine open. */
    @Override
    public void tick() {
        if (--ticksUntilRefresh > 0 && getOwner().inputs().matches(shownInputs)) return;
        List<ItemStack> before = options;
        refreshOptions();
        if (!sameItems(before, options)) sendRecipesListToListeners();
    }

    private void refreshOptions() {
        BasicMachineBlockEntity machine = getOwner();
        ticksUntilRefresh = REFRESH_INTERVAL;
        shownInputs = machine.inputs().copy();
        options = shownInputs.isEmpty() ? List.of() : machine.recipes().findAll(machine.getLevel(), shownInputs).stream()
                .map(MachineRecipe::icon)
                .filter(icon -> !icon.isEmpty())
                .toList();
    }

    private int indexOf(ItemStack icon) {
        for (int i = 0; i < options.size(); i++) {
            if (ItemStack.matches(options.get(i), icon)) return i;
        }
        return -1;
    }

    private static boolean sameItems(List<ItemStack> first, List<ItemStack> second) {
        if (first.size() != second.size()) return false;
        for (int i = 0; i < first.size(); i++) {
            if (!ItemStack.matches(first.get(i), second.get(i))) return false;
        }
        return true;
    }

    private static ResourceLocation idOf(int option) {
        return GregTech.id("option/" + option);
    }

    // What Polymorph asks for

    @Override
    protected NonNullList<ItemStack> getInput() {
        return NonNullList.copyOf(getOwner().inputs().items());
    }

    @Override
    public SortedSet<IRecipePair> getRecipesList() {
        SortedSet<IRecipePair> list = new TreeSet<>();
        for (int i = 0; i < options.size(); i++) list.add(new RecipePair(idOf(i), options.get(i)));
        return list;
    }

    /** Polymorph only uses the id, so there is no need for a real recipe. */
    @Override
    public @Nullable RecipeHolder<?> getSelectedRecipe() {
        if (options.isEmpty()) return null;
        return new RecipeHolder<>(idOf(Math.max(0, indexOf(chosen))), null);
    }

    @Override
    public CompoundTag writeNBT(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!chosen.isEmpty()) tag.put(CHOSEN, chosen.save(registries));
        return tag;
    }

    @Override
    public void readNBT(HolderLookup.Provider registries, CompoundTag tag) {
        chosen = ItemStack.parseOptional(registries, tag.getCompound(CHOSEN));
    }
}
