package gregtech.recipe;

import com.google.common.collect.MapMaker;
import gregtech.GregTech;
import gregtech.item.UsbData;
import gregtech.recipe.pieces.PieceRule;
import gregtech.recipe.pieces.PieceRules;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import gregtech.tool.MaterialToolItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Turns the crafting grid on a USB stick into a recipe. The stick lies in the last slot, and the ingredients in the
 * others.
 *
 * <p>Finding a crafting recipe means trying thousands of them, and machines ask every tick. So each plan is worked out
 * only once, until the game loads its recipes again.
 */
final class BlueprintCrafting implements RecipeSource {
    /** Things that can be used again and again, such as the original's tips for robot arms. */
    static final TagKey<Item> ENDLESS = TagKey.create(Registries.ITEM, GregTech.id("autocrafter_endless"));

    private static final int GRID_WIDTH = 3;
    private static final int GRID_SIZE = GRID_WIDTH * GRID_WIDTH;
    private static final long ENERGY_PER_TICK = 16;
    private static final int DURATION = 1024;
    private static final int LARGEST_DIVISOR = DURATION / 16;
    private static final int FIRST_STICK = 32001;
    private static final int USB_VERSIONS = 4;
    /** The original has ordinary recipes for these. All others are splitting and joining, which is for boxinators. */
    private static final Set<Item> UNPACKED = Set.of(Items.IRON_BLOCK, Items.GOLD_BLOCK, Items.COAL_BLOCK, Items.DIAMOND_BLOCK,
            Items.EMERALD_BLOCK, Items.LAPIS_BLOCK, Items.REDSTONE_BLOCK);
    private static final int PIECES_IN_BLOCK = 9;

    /** By the game's list of recipes, which is a new one after every reload, and then by the data on the stick. Both are compared by identity. */
    private final Map<Collection<RecipeHolder<?>>, Map<CompoundTag, Optional<MachineRecipe>>> known = new MapMaker().weakKeys().makeMap();

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> slots) {
        if (level == null || slots.isEmpty()) return Optional.empty();
        MachineInputs ingredients = new MachineInputs(slots.subList(0, slots.size() - 1), List.of());
        return recipeOn(level, slots.getLast()).filter(ingredients::areEnoughFor);
    }

    /** What is accepted depends on the stick, see {@link #accepts(Level, ItemStack, MachineInputs)}. */
    @Override
    public boolean accepts(Level level, ItemStack input) {
        return false;
    }

    /** Automation may only insert what the plan needs, even if nothing can be made by that plan. */
    @Override
    public boolean accepts(Level level, ItemStack input, MachineInputs present) {
        return planOn(present.items().getLast()).filter(plan -> gridOf(level, plan).stream().anyMatch(stack -> ItemStack.isSameItemSameComponents(stack, input))).isPresent();
    }

    @Override
    public boolean isPlan(ItemStack stack) {
        return isStick(stack);
    }

    @Override
    public boolean needsPlan() {
        return true;
    }

    /** Whether an item can hold a plan. Cables could read one from a neighbour, but there are no such blocks yet. */
    private static boolean isStick(ItemStack stack) {
        return IntStream.range(0, USB_VERSIONS).anyMatch(version -> stack.is(GTTechnology.get(FIRST_STICK + version)));
    }

    private static Optional<CompoundTag> planOn(ItemStack stick) {
        return isStick(stick) ? UsbData.of(stick, UsbData.BLUEPRINT) : Optional.empty();
    }

    private Optional<MachineRecipe> recipeOn(Level level, ItemStack stick) {
        return planOn(stick).flatMap(plan -> known.computeIfAbsent(level.getRecipeManager().getRecipes(), recipes -> new MapMaker().weakKeys().makeMap())
                .computeIfAbsent(plan, content -> recipeFor(level, gridOf(level, content))));
    }

    /** Nine stacks of one piece each, or none if the data is something else. */
    private static List<ItemStack> gridOf(Level level, CompoundTag plan) {
        ListTag grid = plan.getList("grid", Tag.TAG_COMPOUND);
        if (grid.size() != GRID_SIZE) return List.of();
        return IntStream.range(0, GRID_SIZE).mapToObj(slot -> ItemStack.parseOptional(level.registryAccess(), grid.getCompound(slot)).copyWithCount(1)).toList();
    }

    private static Optional<MachineRecipe> recipeFor(Level level, List<ItemStack> grid) {
        // Tools need a hand.
        if (grid.stream().allMatch(ItemStack::isEmpty) || grid.stream().anyMatch(stack -> stack.getItem() instanceof MaterialToolItem)) return Optional.empty();
        ItemStack result = craft(level, grid);
        return result.isEmpty() ? Optional.empty() : Optional.of(recipeFor(grid.stream().filter(stack -> !stack.isEmpty()).toList(), result));
    }

    private static ItemStack craft(Level level, List<ItemStack> grid) {
        List<ItemStack> pieces = piecesOf(grid);
        if (grid.stream().anyMatch(stack -> UNPACKED.contains(stack.getItem()))) {
            Optional<ItemStack> unpacked = pieces.stream().filter(piece -> piece.getCount() == PIECES_IN_BLOCK).findFirst();
            if (unpacked.isPresent()) return unpacked.get();
        }
        CraftingInput input = CraftingInput.of(GRID_WIDTH, GRID_WIDTH, grid);
        return level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream().map(RecipeHolder::value)
                .filter(recipe -> recipe.matches(input, level)).map(recipe -> recipe.assemble(input, level.registryAccess()))
                .filter(made -> pieces.stream().noneMatch(piece -> ItemStack.isSameItem(piece, made))).findFirst().orElse(ItemStack.EMPTY);
    }

    /** What joining or splitting would make of these, wherever they lie. */
    private static List<ItemStack> piecesOf(List<ItemStack> grid) {
        List<ItemStack> pieces = grid.stream().filter(stack -> !stack.isEmpty()).toList();
        List<Content> contents = pieces.stream().flatMap(stack -> MaterialItemLookup.contentOf(stack).stream()).toList();
        if (contents.size() != pieces.size() || contents.stream().distinct().count() != 1) return List.of();
        Content content = contents.getFirst();
        return PieceRules.all().stream().filter(rule -> rule.input().equals(content.form()) && rule.inputCount() == pieces.size())
                .map(rule -> rule.resultFor(content.material())).filter(made -> !made.isEmpty()).toList();
    }

    /** One slot for each kind of ingredient, and one for each container that comes back. */
    private static MachineRecipe recipeFor(List<ItemStack> ingredients, ItemStack result) {
        List<ItemStack> kinds = new ArrayList<>();
        List<Integer> inputCounts = new ArrayList<>();
        List<ItemStack> outputs = new ArrayList<>(List.of(result));
        for (ItemStack ingredient : ingredients) {
            int kind = 0;
            while (kind < kinds.size() && !ItemStack.isSameItemSameComponents(kinds.get(kind), ingredient)) kind++;
            if (kind == kinds.size()) {
                kinds.add(ingredient);
                inputCounts.add(0);
            }
            inputCounts.set(kind, inputCounts.get(kind) + 1);
            if (ingredient.hasCraftingRemainingItem()) outputs.add(ingredient.getCraftingRemainingItem());
        }
        int[] used = IntStream.range(0, kinds.size()).map(kind -> kinds.get(kind).is(ENDLESS) ? 0 : inputCounts.get(kind)).toArray();
        int[] made = outputs.stream().mapToInt(ItemStack::getCount).toArray();
        int divisor = Math.min(LARGEST_DIVISOR, IntStream.concat(IntStream.of(used), IntStream.of(made)).filter(count -> count > 0).min().orElse(1));

        // What goes in and comes out again is not touched at all.
        for (int kind = 0; kind < used.length; kind++) {
            for (int output = 0; output < made.length; output++) {
                if (made[output] == 0 || !ItemStack.isSameItemSameComponents(kinds.get(kind), outputs.get(output))) continue;
                if (used[kind] >= made[output]) {
                    used[kind] -= made[output];
                    divisor = Math.min(divisor, used[kind]);
                    made[output] = 0;
                } else {
                    // The original forgets to take it off the ingredients as well.
                    made[output] -= used[kind];
                }
            }
        }
        // Four planks for four of something become one for one, in a quarter of the time.
        while (divisor > 1 && !isDivisible(divisor, used, made)) divisor--;
        int parts = Math.max(1, divisor);
        return new MachineRecipe(
                IntStream.range(0, used.length).mapToObj(kind -> used[kind] == 0 ? RecipeInput.kept(kinds.get(kind))
                        : RecipeInput.used(kinds.get(kind).copyWithCount(used[kind] / parts))).toList(),
                IntStream.range(0, made.length).filter(output -> made[output] > 0)
                        .mapToObj(output -> RecipeOutput.certain(outputs.get(output).copyWithCount(made[output] / parts))).toList(),
                List.of(), List.of(), ENERGY_PER_TICK, DURATION / parts);
    }

    private static boolean isDivisible(int divisor, int[] used, int[] made) {
        return IntStream.concat(IntStream.of(used), IntStream.of(made)).allMatch(count -> count % divisor == 0);
    }
}
