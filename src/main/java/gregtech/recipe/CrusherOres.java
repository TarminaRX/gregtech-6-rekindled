package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static gregtech.material.MaterialUnits.UNIT;

/**
 * Crushes ore in a crusher, which gives twice as much as the hammer blows of {@link OreCrushing}, and the dust of the
 * stone around the ore as well.
 */
final class CrusherOres implements RecipeSource {
    /** The original leaves out bedrock ore on purpose and never finished the other three. */
    private static final Set<String> UNSUPPORTED_FORMS = Set.of("oreBedrock", "oreSmall", "oreRich", "oreNormal");
    private static final long ENERGY_PER_TICK = 16;
    private static final int OUTPUT_SLOTS = 12;
    private static final int MAXIMUM_COUNT = 64;

    /** How many piles of crushed ore come out. Those in a block of raw ore are twice as large as usual. */
    private static final int USUAL_PILES = 2;
    private static final int DENSE_PILES = 4;
    private static final int RAW_BLOCK_PILES = 9;

    /** Hexorium ore gives a different amount in the ground of some dimensions. */
    private static final Set<String> HEXORIUM_GROUNDS =
            Set.of("oreNetherrack", "oreNether", "oreBasalt", "oreKomatiite", "oreDeepslate");
    private static final Set<String> RICHER_HEXORIUM = Set.of("HexoriumBlack", "HexoriumWhite");
    private static final Set<String> POORER_HEXORIUM = Set.of("HexoriumRed", "HexoriumGreen", "HexoriumBlue");

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack ore = inputs.getFirst();
        return MaterialItemLookup.contentOf(ore)
                .filter(CrusherOres::isCrushable)
                .flatMap(content -> content.form().name().equals("orePoor") ? crushPoor(ore, content.material())
                        : crush(ore, content.form(), content.material()));
    }

    private static boolean isCrushable(Content content) {
        MaterialForm form = content.form();
        return form.hasTag(MaterialTags.ORE_FORM)
                && !form.hasTag(MaterialTags.DUST_ORE_FORM)
                && !form.hasTag(MaterialTags.CONTAINER_FORM)
                && !UNSUPPORTED_FORMS.contains(form.name())
                && !content.material().hasTag(MaterialTags.ANTIMATTER);
    }

    private static Optional<MachineRecipe> crushPoor(ItemStack ore, Material material) {
        int pieces = 3 * material.oreMultiplier() * material.oreProcessingMultiplier();
        return crushed(material, pieces, "crushedTiny", "dustTiny").map(result -> new MachineRecipe(
                List.of(ore.copyWithCount(1)), List.of(result), ENERGY_PER_TICK,
                16L * result.getCount() * (material.toolQuality() + 1)));
    }

    private static Optional<MachineRecipe> crush(ItemStack ore, MaterialForm form, Material material) {
        boolean isRawBlock = form.name().equals("blockRaw");
        boolean isDense = form.hasTag(MaterialTags.DENSE_ORE_FORM);
        int pieces = material.oreProcessingMultiplier() * oreMultiplier(form, material) * (isRawBlock ? 2 : 1);
        ItemStack pile = crushed(material, pieces, "crushed", "dust", "gem").orElse(ItemStack.EMPTY);
        if (pile.isEmpty()) return Optional.empty();

        int piles = isRawBlock ? RAW_BLOCK_PILES : isDense ? DENSE_PILES : USUAL_PILES;
        List<RecipeOutput> outputs = new ArrayList<>(Collections.nCopies(piles, RecipeOutput.certain(pile)));
        long duration = 64L * piles * pile.getCount() * (material.toolQuality() + 1);

        int chanceOfCinnabar = chanceOfCinnabar(material);
        if (chanceOfCinnabar > 0) {
            outputs.add(new RecipeOutput(MaterialItemLookup.stack("gem", MaterialCatalog.get().material("Cinnabar"),
                    isRawBlock ? 9 : isDense ? 2 : 1), chanceOfCinnabar));
        }
        for (MaterialAmount stone : form.byproducts()) {
            duration += durationForStone(stone);
            ItemStack dust = dustOf(stone);
            if (!dust.isEmpty() && outputs.size() < OUTPUT_SLOTS) outputs.add(RecipeOutput.certain(dust));
        }
        return Optional.of(new MachineRecipe(
                List.of(ore.copyWithCount(1)), outputs, List.of(), ENERGY_PER_TICK, Math.max(1, duration)));
    }

    private static int oreMultiplier(MaterialForm form, Material material) {
        if (!HEXORIUM_GROUNDS.contains(form.name())) return material.oreMultiplier();
        if (RICHER_HEXORIUM.contains(material.name())) return material.oreMultiplier() + 1;
        if (POORER_HEXORIUM.contains(material.name())) return material.oreMultiplier() - 1;
        return material.oreMultiplier();
    }

    /** What an ore becomes, in the first form that exists. It can be a different material: iron ore becomes hematite. */
    private static Optional<ItemStack> crushed(Material ore, int pieces, String... forms) {
        MaterialAmount result = ore.resultOf(ProcessingStep.CRUSHING);
        Material material = MaterialCatalog.get().material(result.material());
        int count = Math.clamp(MaterialUnits.convert(result.amount(), UNIT, pieces, Rounding.DOWN), 1, MAXIMUM_COUNT);
        return Stream.of(forms).map(form -> MaterialItemLookup.stack(form, material, count))
                .filter(stack -> !stack.isEmpty()).findFirst();
    }

    private static int chanceOfCinnabar(Material material) {
        int chance = material.hasTag(MaterialTags.GIVES_CINNABAR) ? 2500 : 0;
        if (material.byproducts().contains("Mercury")) chance += 1000;
        if (material.byproducts().contains("Cinnabar")) chance += 500;
        if (material.byproducts().contains("Redstone")) chance += 500;
        return chance;
    }

    private static ItemStack dustOf(MaterialAmount stone) {
        MaterialAmount result = MaterialCatalog.get().material(stone.material()).resultOf(ProcessingStep.CRUSHING);
        return DustAmounts.dust(MaterialCatalog.get().material(result.material()),
                MaterialUnits.convert(stone.amount(), UNIT, result.amount(), Rounding.DOWN));
    }

    private static long durationForStone(MaterialAmount stone) {
        int quality = MaterialCatalog.get().material(stone.material()).toolQuality();
        return MaterialUnits.convert(stone.amount(), UNIT, 64L * (quality + 1), Rounding.UP);
    }
}
