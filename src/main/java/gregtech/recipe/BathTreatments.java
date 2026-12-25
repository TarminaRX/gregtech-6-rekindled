package gregtech.recipe;

import gregtech.fluid.FluidContainers;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Soaking that keeps the item and changes something about it: dyes on leather armour, holy water or fiery blood on
 * arrows and bullets, and potions in food.
 *
 * <p>The original works these out while the machine runs. It does so only if nothing else in the machine is part of an
 * ordinary recipe, whether there is enough of it or not.
 */
final class BathTreatments implements FluidRecipeSource {
    private static final long DURATION = 512;
    private static final long PROJECTILE_DURATION = 16;
    private static final int FLUID_PER_PROJECTILE = 25;
    private static final int HOLY_LEVEL = 10;
    private static final int FIERY_LEVEL = 3;
    private static final Set<String> PROJECTILES = Set.of("arrowGtWood", "arrowGtPlastic", "bulletGtSmall", "bulletGtMedium", "bulletGtLarge");

    private final List<CandidateSource> ordinary;

    /** @param ordinary recipes that come first */
    BathTreatments(List<CandidateSource> ordinary) {
        this.ordinary = ordinary;
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        FluidStack fluid = inputs.fluids().isEmpty() ? FluidStack.EMPTY : inputs.fluids().getFirst();
        if (fluid.isEmpty() || ordinary.stream().anyMatch(source -> !source.candidates(inputs).isEmpty())) return Optional.empty();
        Optional<BathDyes> dye = BathDyes.of(fluid);
        for (ItemStack item : inputs.items()) {
            if (item.isEmpty()) continue;
            // Armour that takes no dye keeps the original from looking at the other slots.
            if (dye.isPresent() && item.getItem() instanceof ArmorItem) return dyed(item, dye.get()).filter(inputs::areEnoughFor);
            Optional<MachineRecipe> found = blessed(level, item, fluid).or(() -> spiked(item, fluid));
            if (found.isPresent()) return found.filter(inputs::areEnoughFor);
        }
        return Optional.empty();
    }

    /** Mixes the colour with the one that is there, like a crafting grid. */
    private static Optional<MachineRecipe> dyed(ItemStack armor, BathDyes dye) {
        ItemStack result = DyedItemColor.applyDyes(armor, List.of(DyeItem.byColor(dye.color())));
        return result.isEmpty() ? Optional.empty() : Optional.of(recipe(armor, result, dye.part(1, 1), DURATION));
    }

    private static Optional<MachineRecipe> blessed(@Nullable Level level, ItemStack projectile, FluidStack fluid) {
        if (level == null || !isProjectile(projectile)) return Optional.empty();
        if (fluid.is(GTFluids.get("holywater"))) return enchanted(level, projectile, fluid, Enchantments.SMITE, HOLY_LEVEL);
        boolean isFiery = fluid.is(GTFluids.get("fieryblood")) || fluid.is(GTFluids.get("fierytears"));
        return isFiery ? enchanted(level, projectile, fluid, Enchantments.FIRE_ASPECT, FIERY_LEVEL) : Optional.empty();
    }

    /** Only those of the original's own, which are made of a material. It never touched the arrows of vanilla. */
    private static boolean isProjectile(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack)
                .filter(content -> PROJECTILES.contains(content.form().name()) && !content.material().name().equals("Empty")).isPresent();
    }

    private static Optional<MachineRecipe> enchanted(Level level, ItemStack projectile, FluidStack fluid, ResourceKey<Enchantment> key, int strength) {
        Holder<Enchantment> enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        ItemEnchantments present = projectile.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (present.getLevel(enchantment) >= strength) return Optional.empty();
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(present);
        enchantments.set(enchantment, strength);
        ItemStack result = projectile.copyWithCount(1);
        result.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        return Optional.of(recipe(projectile, result, fluid.copyWithAmount(FLUID_PER_PROJECTILE), PROJECTILE_DURATION));
    }

    private static Optional<MachineRecipe> spiked(ItemStack food, FluidStack fluid) {
        Optional<BathPotions> potion = BathPotions.of(fluid);
        if (potion.isEmpty() || !food.has(DataComponents.FOOD) || BathPotions.isIn(food) || !FluidContainers.contentsOf(food).isEmpty()) return Optional.empty();
        return Optional.of(recipe(food, potion.get().addTo(food), fluid.copyWithAmount(BathPotions.AMOUNT), DURATION));
    }

    private static MachineRecipe recipe(ItemStack input, ItemStack output, FluidStack fluid, long duration) {
        return new MachineRecipe(List.of(RecipeInput.used(input.copyWithCount(1))), List.of(RecipeOutput.certain(output)),
                List.of(fluid), List.of(), 0, duration);
    }

    /** Like in the original, automation does not bring arrows, but it does bring armour that nothing can dye. */
    @Override
    public boolean accepts(Level level, ItemStack input) {
        FoodProperties food = input.get(DataComponents.FOOD);
        return input.getItem() instanceof ArmorItem || food != null && food.nutrition() > 0 && FluidContainers.contentsOf(input).isEmpty();
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return GTFluids.is(input.getFluid(), "BATH") || BathDyes.of(input).isPresent();
    }

    /** The original works these out in the machine, and NEI never listed them. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return Stream.empty();
    }
}
