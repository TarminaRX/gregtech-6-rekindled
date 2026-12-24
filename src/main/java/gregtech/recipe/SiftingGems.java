package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Finds the gems in purified ore: large ones hardly ever, small ones often. */
final class SiftingGems implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final int TINY_PILES = 9;
    private static final long DURATION = 16;

    /**
     * One thing that can turn up.
     *
     * @param form       form of the gem
     * @param count      how many of them
     * @param usualGems  how many usual gems come instead, if the material does not have that form
     * @param chance     for a whole piece of purified ore
     * @param tinyChance for a tiny pile
     */
    private record Find(String form, int count, int usualGems, int chance, int tinyChance) {
        private RecipeOutput of(Material material, boolean isTiny) {
            ItemStack gem = MaterialItemLookup.stack(form, material, count);
            return new RecipeOutput(gem.isEmpty() ? MaterialItemLookup.stack("gem", material, usualGems) : gem,
                    isTiny ? tinyChance : chance);
        }
    }

    private static final List<Find> GEMS = List.of(
            new Find("gemLegendary", 1, 8, 9, 1),
            new Find("gemExquisite", 1, 4, 90, 10),
            new Find("gemFlawless", 1, 2, 360, 40),
            new Find("gem", 1, 1, 1350, 150),
            new Find("gemFlawed", 2, 1, 1800, 200),
            new Find("gemChipped", 4, 1, 3600, 400));
    private static final int DUST_CHANCE = 4500;
    private static final int TINY_DUST_CHANCE = 500;

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack ore = inputs.getFirst();
        return MaterialItemLookup.contentOf(ore)
                .filter(content -> !content.material().hasTag(MaterialTags.ANTIMATTER))
                .flatMap(content -> switch (content.form().name()) {
                    case "crushedPurified" -> sift(ore, content.material(), false);
                    case "crushedPurifiedTiny" -> sift(ore, content.material(), true);
                    default -> Optional.empty();
                });
    }

    private static Optional<MachineRecipe> sift(ItemStack ore, Material material, boolean isTiny) {
        if (MaterialItemLookup.stack("gem", material, 1).isEmpty()) return Optional.empty();
        RecipeOutput dust = new RecipeOutput(
                MaterialItemLookup.stack("dust", material, 1), isTiny ? TINY_DUST_CHANCE : DUST_CHANCE);
        List<RecipeOutput> outputs = Stream.concat(
                GEMS.stream().map(find -> find.of(material, isTiny)), Stream.of(dust)).toList();
        return Optional.of(new MachineRecipe(List.of(ore.copyWithCount(1)), outputs, List.of(),
                ENERGY_PER_TICK, isTiny ? DURATION : TINY_PILES * DURATION));
    }
}
