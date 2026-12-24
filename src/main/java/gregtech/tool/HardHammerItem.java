package gregtech.tool;

import gregtech.GregTech;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.recipe.HammerRecipes;
import gregtech.recipe.MachineRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Crushes ores and smashes stone instead of harvesting them, and does the work on an anvil. */
public final class HardHammerItem extends MaterialToolItem {
    public HardHammerItem() {
        super(ToolTypes.HARD_HAMMER);
    }

    @Override
    protected boolean isMineable(BlockState state) {
        return super.isMineable(state) || HammerRecipes.canSmash(state);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        Level level = event.getLevel();
        BlockState state = event.getState();
        // A foreign block is crushed whole, whatever it would have dropped. In the original this does not apply to
        // blocks with a block entity, which included all of its own ores. Those crush what they drop.
        boolean dropsFirst = state.hasBlockEntity() || isOwnBlock(state);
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

    /** Goes before the block's own reaction, so hammering an anvil does not put the hammer onto it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (level.isClientSide || context.getPlayer() == null || !(state.getBlock() instanceof Hammerable block)) {
            return InteractionResult.PASS;
        }
        long effort = block.hammer(context);
        if (effort <= 0) return InteractionResult.PASS;

        long wear = MaterialUnits.convert(effort, Hammerable.NORMAL_EFFORT, properties().wear().perUse(), Rounding.UP);
        ToolWear.addAndBreak(tool, wear, context.getPlayer());
        float randomPitch = 0.9F + level.random.nextFloat() * 0.2F;
        level.playSound(null, context.getClickedPos(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1, randomPitch);
        return InteractionResult.SUCCESS;
    }
}
