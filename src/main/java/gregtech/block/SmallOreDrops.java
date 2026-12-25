package gregtech.block;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.ProcessingStep;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * What a small ore gives when mined: mostly crushed ore or gems, and now and then some dust of the ground around it.
 *
 * <p>As in the original, the place of the block decides the result. Placing the ore again does not roll again.
 */
final class SmallOreDrops {
    /** These have neither gems nor crushed ore. */
    private static final Set<String> DROP_ROCKS = Set.of("Gneiss", "PetrifiedWood");
    /** Java's first few random numbers for similar seeds are too much alike. */
    private static final int NUMBERS_TO_SKIP = 16;

    private final Material material;
    private final Random random;
    private final int fortune;
    private final boolean silkTouch;

    private SmallOreDrops(Material material, Random random, int fortune, boolean silkTouch) {
        this.material = material;
        this.random = random;
        this.fortune = fortune;
        this.silkTouch = silkTouch;
    }

    /** @param ground null if its dust is not worth anything */
    static List<ItemStack> create(Material ore, @Nullable Material ground, int x, int y, int z, int fortune, boolean silkTouch) {
        Random random = new Random(x ^ y ^ z);
        for (int i = 0; i < NUMBERS_TO_SKIP; i++) random.nextInt(10000);

        List<ItemStack> drops = new SmallOreDrops(crushed(ore), random, fortune, silkTouch).oreDrops();
        if (ground != null && random.nextInt(3 + fortune) > 1) drops.add(stack("dust", crushed(ground), 1));
        drops.removeIf(ItemStack::isEmpty);
        return drops;
    }

    private static Material crushed(Material material) {
        return MaterialCatalog.get().material(material.resultOf(ProcessingStep.CRUSHING).material());
    }

    private List<ItemStack> oreDrops() {
        int pieces = material.oreMultiplier() * material.oreProcessingMultiplier();
        if (DROP_ROCKS.contains(material.name())) {
            int count = Math.max(1, pieces + bonus(pieces) + random.nextInt(2));
            return copies(count, stack("rockGt", material, 1));
        }

        ItemStack legendary = stack("gemLegendary", material, 1);
        if (!legendary.isEmpty() && random.nextInt(silkTouch ? 5000 : 10000) <= fortune) return copies(1, legendary);

        List<ItemStack> choices = choices();
        List<ItemStack> drops = new ArrayList<>();
        if (choices.isEmpty()) return drops;
        int count = Math.max(1, pieces + bonus(pieces));
        for (int i = 0; i < count; i++) drops.add(choices.get(random.nextInt(choices.size())).copy());
        return drops;
    }

    private int bonus(int pieces) {
        return fortune > 0 ? random.nextInt((1 + fortune) * pieces) / 2 : 0;
    }

    /** Every possible drop, as often as its share of the chance. Silk touch makes good gems more likely. */
    private List<ItemStack> choices() {
        List<ItemStack> choices = new ArrayList<>();
        ItemStack crushed = stack("crushed", material, 1);
        ItemStack flawed = stack("gemFlawed", material, 2);
        ItemStack chipped = stack("gemChipped", material, 4);

        add(choices, silkTouch ? 3 : 1, stackOr("gemExquisite", stack("gem", material, 4)));
        add(choices, silkTouch ? 6 : 2, stackOr("gemFlawless", stack("gem", material, 2)));
        add(choices, silkTouch ? 6 : 12, stack("gem", material, 1));
        addSmallGemsOrCrushed(choices, flawed, crushed, crushed);
        addSmallGemsOrCrushed(choices, chipped, crushed.isEmpty() ? stack("dust", material, 1) : crushed, crushed);
        return choices;
    }

    private void addSmallGemsOrCrushed(
            List<ItemStack> choices, ItemStack gems, ItemStack besidesGems, ItemStack withoutGems) {
        if (gems.isEmpty()) {
            add(choices, 15, withoutGems);
        } else {
            add(choices, silkTouch ? 10 : 5, gems);
            add(choices, silkTouch ? 5 : 10, besidesGems);
        }
    }

    private ItemStack stackOr(String form, ItemStack replacement) {
        ItemStack stack = stack(form, material, 1);
        return stack.isEmpty() ? replacement : stack;
    }

    private static void add(List<ItemStack> choices, int times, ItemStack stack) {
        if (!stack.isEmpty()) choices.addAll(Collections.nCopies(times, stack));
    }

    private static List<ItemStack> copies(int count, ItemStack stack) {
        List<ItemStack> copies = new ArrayList<>();
        for (int i = 0; i < count; i++) copies.add(stack.copy());
        return copies;
    }

    private static ItemStack stack(String form, Material material, int count) {
        return MaterialItemLookup.stack(form, material, count);
    }
}
