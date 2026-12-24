package gregtech.block.mortar;

import gregtech.recipe.MachineRecipe;
import gregtech.recipe.MortarRecipes;
import gregtech.tool.EffectStrength;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** One click of a player on a mortar. */
record MortarGrinding(Player player, BlockPos pos) {
    private static final float ENERGY_PER_EXHAUSTION = 250;

    /** Uses up one piece of the held item and hands over what it turns into. */
    void grind(ItemStack held) {
        Level level = player.level();
        if (held.isEmpty()) return;
        Optional<MachineRecipe> found = MortarRecipes.MORTAR.find(level, List.of(held));
        if (found.isEmpty()) return;
        MachineRecipe recipe = found.get();

        held.shrink(recipe.inputs().getFirst().usedCount()); // Even in creative mode, as in the original.
        recipe.roll(level.random, 1).forEach(this::give);
        player.causeFoodExhaustion(
                recipe.totalEnergy() / ENERGY_PER_EXHAUSTION * EffectStrength.of(player, MobEffects.DIG_SLOWDOWN));
        level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1, pitch(level.random));
    }

    /**
     * Puts a stack into the inventory, or on the ground if it does not fit.
     *
     * <p>Unlike vanilla, the original never splits a stack. It looks for equal items everywhere else before it uses the
     * hand, and only then for empty slots.
     */
    private void give(ItemStack stack) {
        if (stack.isEmpty()) return;
        Inventory inventory = player.getInventory();
        int hand = inventory.selected;
        IntPredicate free = slot -> inventory.getItem(slot).isEmpty();
        IntPredicate joinable = slot -> !free.test(slot) && canJoin(inventory.getItem(slot), stack);

        Stream.of(
                        slotsExcept(hand).filter(joinable),
                        IntStream.of(hand).filter(free.or(joinable)),
                        slotsExcept(hand).filter(free))
                .flatMapToInt(slots -> slots)
                .findFirst()
                .ifPresentOrElse(
                        slot -> inventory.setItem(slot, stack.copyWithCount(inventory.getItem(slot).getCount() + stack.getCount())),
                        () -> dropAtFeet(stack));
    }

    private static IntStream slotsExcept(int hand) {
        return IntStream.range(0, Inventory.INVENTORY_SIZE).filter(slot -> slot != hand);
    }

    private static boolean canJoin(ItemStack present, ItemStack added) {
        return ItemStack.isSameItemSameComponents(present, added)
                && present.getCount() + added.getCount() <= present.getMaxStackSize();
    }

    private void dropAtFeet(ItemStack stack) {
        player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack, 0, 0, 0));
    }

    private static float pitch(RandomSource random) {
        return 0.7F + random.nextInt(4) * 0.1F;
    }
}
