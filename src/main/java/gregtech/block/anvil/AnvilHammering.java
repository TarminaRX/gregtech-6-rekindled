package gregtech.block.anvil;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.ProcessingStep;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeMap;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.Hammerable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/** One blow with a hammer on an anvil: carries out a recipe and wears the anvil. */
record AnvilHammering(AnvilBlockEntity anvil, Player player) {
    private static final float ENERGY_PER_EXHAUSTION = 5000;
    private static final int ENERGY_PER_DURABILITY = 4;
    private static final int MINIMUM_SCRAP = 48;
    private static final int EXTRA_SCRAP = 16;

    /** @return the effort it took, as in {@link Hammerable#hammer} */
    long perform(RecipeMap recipes) {
        Optional<MachineRecipe> found = recipes.find(player.level(), anvil.items());
        if (found.isEmpty()) return 0;
        MachineRecipe recipe = found.get();

        useUp(recipe);
        recipe.roll(player.level().random, 1).forEach(output -> anvil.give(player, output));
        player.causeFoodExhaustion(recipe.totalEnergy() / ENERGY_PER_EXHAUSTION * strength(MobEffects.DIG_SLOWDOWN));

        long effort = effortFor(recipe);
        anvil.setDurability(anvil.durability() - effort);
        if (anvil.durability() <= 0) breakAnvil();
        return effort;
    }

    private void useUp(MachineRecipe recipe) {
        // Both inputs can be the same item, but each of them comes from its own half.
        Set<Integer> usedSlots = new HashSet<>();
        for (ItemStack input : recipe.inputs()) {
            for (int slot = 0; slot < AnvilBlockEntity.SLOTS; slot++) {
                ItemStack present = anvil.item(slot);
                if (usedSlots.contains(slot) || !present.is(input.getItem()) || present.getCount() < input.getCount()) continue;
                present.shrink(input.getCount());
                usedSlots.add(slot);
                break;
            }
        }
        anvil.itemsChanged();
    }

    /** Mining fatigue makes hammering harder and haste makes it easier. */
    private long effortFor(MachineRecipe recipe) {
        long effort = Math.max(Hammerable.NORMAL_EFFORT, Math.ceilDiv(recipe.totalEnergy(), ENERGY_PER_DURABILITY));
        return Math.ceilDiv(effort * strength(MobEffects.DIG_SLOWDOWN), strength(MobEffects.DIG_SPEED));
    }

    /** 1 without the effect, 2 for its first level and so on. */
    private int strength(Holder<MobEffect> effect) {
        MobEffectInstance active = player.getEffect(effect);
        return active == null ? 1 : active.getAmplifier() + 2;
    }

    private void breakAnvil() {
        Level level = player.level();
        BlockPos pos = anvil.getBlockPos();
        level.playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 1, 1);
        String scrapMaterial = anvil.type().material().resultOf(ProcessingStep.SMASHING).material();
        level.removeBlock(pos, false);
        Material material = MaterialCatalog.get().material(scrapMaterial);
        Block.popResource(level, pos,
                MaterialItemLookup.stack("scrapGt", material, MINIMUM_SCRAP + level.random.nextInt(EXTRA_SCRAP)));
    }
}
