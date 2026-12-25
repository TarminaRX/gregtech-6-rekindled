package gregtech.recipe;

import gregtech.book.LootBookItem;
import gregtech.drink.CloudedBottleItem;
import gregtech.item.gadget.LootBagItem;
import gregtech.machine.storage.DungeonLoot;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTStorage;
import gregtech.registry.GTStorageBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Unpacks them again, and opens crates and bags of random loot and clouded bottles. */
public final class UnboxinatorRecipes {
    private static final String MAP = "gt.recipe.unboxinator";
    private static final long ENERGY_PER_TICK = 16;
    private static final int DURATION = 16;

    public static final RecipeMap UNBOXINATOR = RecipeMap.of(MAP, List.of(UnboxinatorRecipes::openCrate, UnboxinatorRecipes::openBag,
            UnboxinatorRecipes::openBottle, UnboxinatorRecipes::openBook, ExportedRecipes.of(MAP), BoxingRules.unpacking()));

    private UnboxinatorRecipes() {}

    /** Whether the result is a matter of luck. It must not depend on what is in the output slots, so those have to be empty. */
    public static boolean isLuck(MachineRecipe recipe) {
        ItemStack opened = recipe.inputs().getFirst().item();
        return opened.is(GTStorage.LOOT_CRATE.asItem()) || opened.getItem() instanceof LootBagItem || opened.getItem() instanceof CloudedBottleItem
                || opened.getItem() instanceof LootBookItem;
    }

    /** Different every time. Without a world, as for a recipe viewer, it only shows that something is inside. */
    private static Optional<MachineRecipe> openCrate(Level level, List<ItemStack> inputs) {
        ItemStack crate = GTStorage.LOOT_CRATE.toStack();
        if (inputs.isEmpty() || !inputs.getFirst().is(crate.getItem())) return Optional.empty();
        ItemStack loot = level instanceof ServerLevel world ? DungeonLoot.rollAny(world, BlockPos.ZERO) : crate;
        if (loot.isEmpty()) return Optional.empty();
        return Optional.of(new MachineRecipe(List.of(RecipeInput.used(crate)),
                List.of(RecipeOutput.certain(loot), RecipeOutput.certain(GTStorageBlocks.EMPTY_CRATE.toStack())),
                List.of(), List.of(), ENERGY_PER_TICK, DURATION));
    }

    /** The same for bags, of which nothing is left. Without a world, it shows examples next to the bag. */
    private static Optional<MachineRecipe> openBag(Level level, List<ItemStack> inputs) {
        if (inputs.isEmpty() || !(inputs.getFirst().getItem() instanceof LootBagItem bag)) return Optional.empty();
        List<ItemStack> loot = level instanceof ServerLevel world ? bag.roll(world) : bag.examples();
        if (!(level instanceof ServerLevel) && !loot.isEmpty()) loot = Stream.concat(Stream.of(new ItemStack(bag)), loot.stream()).toList();
        if (loot.isEmpty()) return Optional.empty();
        return Optional.of(new MachineRecipe(List.of(RecipeInput.used(new ItemStack(bag))), loot.stream().map(RecipeOutput::certain).toList(),
                List.of(), List.of(), ENERGY_PER_TICK, DURATION));
    }

    /** Dusty books become one of their kind of treasure. Without a world it shows the books that may come out. */
    private static Optional<MachineRecipe> openBook(Level level, List<ItemStack> inputs) {
        if (inputs.isEmpty() || !(inputs.getFirst().getItem() instanceof LootBookItem book)) return Optional.empty();
        List<ItemStack> found = level instanceof ServerLevel world ? List.of(book.roll(world, BlockPos.ZERO)) : Stream.concat(Stream.of(new ItemStack(book)),
                book.examples().stream()).toList();
        if (found.getFirst().isEmpty()) return Optional.empty();
        return Optional.of(new MachineRecipe(List.of(RecipeInput.used(new ItemStack(book))), found.stream().map(RecipeOutput::certain).toList(),
                List.of(), List.of(), ENERGY_PER_TICK, DURATION));
    }

    /** Without a world it shows a few of the things that may be inside, the same ones as the original. */
    private static Optional<MachineRecipe> openBottle(Level level, List<ItemStack> inputs) {
        if (inputs.isEmpty() || !(inputs.getFirst().getItem() instanceof CloudedBottleItem)) return Optional.empty();
        ItemStack bottle = inputs.getFirst().copyWithCount(1);
        List<ItemStack> found = level == null ? CloudedBottleItem.examples() : List.of(CloudedBottleItem.draw(level.random));
        return Optional.of(new MachineRecipe(List.of(RecipeInput.used(bottle)), found.stream().map(RecipeOutput::certain).toList(),
                List.of(), List.of(), ENERGY_PER_TICK, DURATION));
    }
}
