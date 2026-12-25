package gregtech.machine.handwork;

import gregtech.GregTech;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.SharpenerRecipes;
import gregtech.registry.GTHandwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Optional;

/** Counts the clicks on a grindstone. Like in the original, nobody remembers them when the world is saved. */
public final class GrindstoneBlockEntity extends BlockEntity {
    private static final int CLICKS = 10;
    private static final int RED_STONE = 8;
    private static final int SOFT_STONE = 4;
    private static final float ENERGY_PER_EXHAUSTION = 10_000;
    private static final float EXHAUSTION_FOR_ENCHANTMENTS = 0.5F;

    private final HandRecipes recipes = new HandRecipes(SharpenerRecipes.SHARPENER);
    private int clicks;

    public GrindstoneBlockEntity(BlockPos pos, BlockState state) {
        super(GTHandwork.GRINDSTONE_ENTITY.get(), pos, state);
    }

    private void setStone(int uses) {
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(GrindstoneBlock.STONE, uses));
    }

    void use(Hand hand) {
        ItemStack held = hand.held();
        boolean isCreative = hand.player().hasInfiniteMaterials();
        if (held.isEmpty() || !hand.isAlive()) {
            clicks = 0;
        } else if (getBlockState().getValue(GrindstoneBlock.STONE) == 0) {
            int uses = usesOf(held);
            if (uses == 0) return;
            if (!isCreative) held.shrink(1);
            clicks = 0;
            setStone(uses);
        } else if (isCreative || ++clicks >= CLICKS) {
            clicks = 0;
            int experience = experienceIn(held);
            if (experience > 0) grindOff(hand, held, experience, isCreative);
            else sharpen(hand, held, isCreative);
        }
    }

    /** How long a block lasts as a stone, or 0 if it is not one for this. Red sandstone is newer than the original, which only has that of other mods. */
    private static int usesOf(ItemStack stack) {
        if (stack.is(Tags.Items.SANDSTONE_RED_BLOCKS)) return RED_STONE;
        if (stack.is(Tags.Items.SANDSTONE_UNCOLORED_BLOCKS)) return SOFT_STONE;
        return 0;
    }

    private void sharpen(Hand hand, ItemStack held, boolean isFree) {
        ItemStack enough = isFree ? held.copyWithCount(held.getMaxStackSize()) : held;
        Optional<MachineRecipe> found = recipes.find(level, new MachineInputs(List.of(enough), List.of()));
        if (found.isEmpty()) return;
        MachineRecipe recipe = found.get();
        if (!isFree) held.shrink(recipe.inputs().getFirst().usedCount());
        recipe.roll(level.random, 1).forEach(made -> hand.give(made, false));
        if (isFree) return;
        hand.exhaust(Math.abs(recipe.totalEnergy()) / ENERGY_PER_EXHAUSTION);
        setStone(getBlockState().getValue(GrindstoneBlock.STONE) - 1);
    }

    /** This does not wear the stone. */
    private void grindOff(Hand hand, ItemStack held, int experience, boolean isFree) {
        ItemStack plain = held.copyWithCount(1);
        plain.remove(DataComponents.ENCHANTMENTS);
        if (!isFree) held.shrink(1);
        hand.give(plain, false);
        level.addFreshEntity(new ExperienceOrb(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.25, worldPosition.getZ() + 0.5, experience));
        if (!isFree) hand.exhaust(EXHAUSTION_FOR_ENCHANTMENTS);
    }

    /** Half of what the enchantments need at least on an enchanting table. Curses stay, and so does what belongs to a material. */
    private static int experienceIn(ItemStack stack) {
        ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty() || BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(GregTech.MOD_ID)) return 0;
        int sum = 0;
        for (var enchantment : enchantments.entrySet()) {
            if (enchantment.getKey().is(EnchantmentTags.CURSE)) return 0;
            sum += enchantment.getKey().value().getMinCost(enchantment.getIntValue());
        }
        return Math.ceilDiv(sum, 2);
    }
}
