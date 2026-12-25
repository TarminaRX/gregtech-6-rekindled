package gregtech.tool;

import gregtech.GregTech;
import gregtech.block.RockBlock;
import gregtech.recipe.HammerRecipes;
import gregtech.recipe.MachineRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What hammers and jackhammers do to ores and rock instead of harvesting them. */
public final class OreCrushing {
    private OreCrushing() {}

    /** @return how many things were crushed */
    public static int crush(BlockDropsEvent event, List<ItemStack> drops) {
        Level level = event.getLevel();
        BlockState state = event.getState();
        // A foreign block is crushed whole, whatever it would have dropped. In the original this does not apply to
        // blocks with a block entity, which included all of its own ores. Those crush what they drop.
        boolean dropsFirst = state.hasBlockEntity() || isOwnBlock(state) && !(state.getBlock() instanceof RockBlock);
        Optional<MachineRecipe> blockRecipe =
                dropsFirst ? Optional.empty() : findRecipe(level, HammerRecipes.itemFor(state));
        if (blockRecipe.isPresent()) {
            drops.clear();
            addResults(blockRecipe.get(), level, drops);
            return 1;
        }

        int conversions = 0;
        List<ItemStack> crushed = new ArrayList<>();
        for (ItemStack drop : List.copyOf(drops)) {
            Optional<MachineRecipe> recipe = findRecipe(level, drop);
            if (recipe.isEmpty()) continue;
            drops.remove(drop);
            conversions += drop.getCount();
            for (int i = 0; i < drop.getCount(); i++) addResults(recipe.get(), level, crushed);
        }
        drops.addAll(crushed);
        return conversions;
    }

    private static Optional<MachineRecipe> findRecipe(Level level, ItemStack stack) {
        return HammerRecipes.HAMMER.find(level, List.of(stack));
    }

    private static void addResults(MachineRecipe recipe, Level level, List<ItemStack> results) {
        recipe.roll(level.random, 1).stream().filter(result -> !result.isEmpty()).forEach(results::add);
    }

    private static boolean isOwnBlock(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(GregTech.MOD_ID);
    }
}
