package gregtech.recipe;

import gregtech.block.misc.CoinItem;
import gregtech.fluid.FluidDefinition;
import gregtech.fluid.MaterialFluids;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.material.ProcessingStep;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Melts whatever contains exactly one thing that melts, and loses the rest. The smelter takes everything and the melter
 * only what melts in a furnace.
 */
public final class SmelterRecipes implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long SHORTEST_DURATION = 16;
    /** The energy in a thousandth of a bucket of lava. Making it must not cost less. */
    private static final long LAVA_ENERGY = 80;
    private static final int HEAT_PER_TICK = 1600;
    private static final long ROOM_TEMPERATURE = 293;
    /** The one gas that things melt into. */
    private static final String AEROTHEUM = "Aerotheum";
    /** What the original calls the content of an empty container. */
    private static final String EMPTY = "Empty";
    private static final List<String> COOKING_OILS = List.of("sunfloweroil", "binnie.juiceolive", "nutoil", "hempoil", "linoil",
            "seedoil", "fishoil", "whaleoil");

    /** Unlike other materials, water takes up more room than a molten metal. */
    private static final Map<String, Integer> WATER_IN_ICE = Map.of("dustTiny", 111, "dustSmall", 250, "dust", 1000,
            "gemChipped", 250, "gemFlawed", 500, "gem", 1000);

    private static final Predicate<Material> FOR_FURNACES = material -> material.hasTag(MaterialTags.FURNACE)
            || material.resultOf(ProcessingStep.SMELTING).material().equals("Calcite");

    public static final RecipeMap SMELTER = RecipeMap.of("gt.recipe.smelter",
            List.of(new LazyRecipes(SmelterRecipes::forSmelter), new SmelterRecipes(material -> true)));
    public static final RecipeMap MELTER = RecipeMap.of("gt.recipe.melter",
            List.of(new LazyRecipes(SmelterRecipes::forMelter), new SmelterRecipes(FOR_FURNACES)));

    private final Predicate<Material> condition;

    private SmelterRecipes(Predicate<Material> condition) {
        this.condition = condition;
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return inputs.stream().filter(input -> !input.isEmpty()).findFirst().flatMap(this::melt);
    }

    private Optional<MachineRecipe> melt(ItemStack input) {
        if (!isMeltable(input)) return Optional.empty();
        Optional<List<MaterialAmount>> contents = ItemContents.of(input);
        if (contents.isEmpty()) return Optional.empty();

        Material molten = null;
        FluidStack result = FluidStack.EMPTY;
        for (Map.Entry<Material, Long> part : moltenParts(contents.get()).entrySet()) {
            MatterState state = part.getKey().name().equals(AEROTHEUM) ? MatterState.GAS : MatterState.LIQUID;
            if (!MaterialFluids.exists(part.getKey(), state)) continue;
            if (molten != null) return Optional.empty();
            molten = part.getKey();
            result = MaterialFluids.stack(part.getKey(), state, part.getValue(), Rounding.DOWN);
        }
        if (result.isEmpty() || !condition.test(molten)) return Optional.empty();
        return Optional.of(new MachineRecipe(List.of(RecipeInput.used(input.copyWithCount(1))), List.of(),
                List.of(), List.of(result), ENERGY_PER_TICK, duration(contents.get(), molten, result)));
    }

    /**
     * Ore has to be cleaned first, and worn tools are refused as in the original. Nothing that holds a fluid melts, except
     * empty buckets, and of all other containers only the empty ones do. Coins only melt in crucibles.
     */
    private static boolean isMeltable(ItemStack input) {
        boolean holdsFluid = input.getCapability(Capabilities.FluidHandler.ITEM) != null && !input.is(Items.BUCKET);
        if (holdsFluid || input.getItem() instanceof CoinItem || input.isDamaged() || input.hasCraftingRemainingItem()) return false;
        return ItemContents.formOf(input).map(SmelterRecipes::isMeltable).orElse(true);
    }

    private static boolean isMeltable(Content content) {
        MaterialForm form = content.form();
        if (form.hasTag(MaterialTags.CONTAINER_FORM) && !content.material().name().equals(EMPTY)) return false;
        return form.hasTag(MaterialTags.RECYCLABLE_FORM) && !form.hasTag(MaterialTags.ORE_FORM) && !form.hasTag(MaterialTags.DIRTY_ORE_FORM);
    }

    private static Map<Material, Long> moltenParts(List<MaterialAmount> contents) {
        Map<Material, Long> parts = new LinkedHashMap<>();
        for (MaterialAmount part : contents) {
            Material material = MaterialCatalog.get().material(part.material());
            MaterialAmount smelted = material.resultOf(ProcessingStep.SMELTING);
            if (smelted.amount() <= 0 || !material.hasTag(MaterialTags.MELTING) || material.hasTag(MaterialTags.NOT_FOR_SMELTERS)) continue;
            parts.merge(MaterialCatalog.get().material(smelted.material()),
                    MaterialUnits.convert(part.amount(), MaterialUnits.UNIT, smelted.amount(), Rounding.DOWN), Long::sum);
        }
        return parts;
    }

    private static long duration(List<MaterialAmount> contents, Material molten, FluidStack result) {
        double weight = contents.stream().mapToDouble(part ->
                MaterialCatalog.get().material(part.material()).weightOf(part.amount())).sum();
        long temperature = Math.max(molten.meltingPoint(),
                GTFluids.definitionOf(result.getFluid()).map(FluidDefinition::temperature).orElseThrow());
        long shortest = result.is(Fluids.LAVA)
                ? Math.ceilDiv(result.getAmount() * LAVA_ENERGY, ENERGY_PER_TICK) : SHORTEST_DURATION;
        return (long) Math.max(shortest, weight * (temperature - ROOM_TEMPERATURE) / HEAT_PER_TICK);
    }

    private static List<MachineRecipe> forBoth() {
        List<MachineRecipe> recipes = new ArrayList<>();
        COOKING_OILS.forEach(oil -> recipes.add(heating(oil, "hotfryingoil", 1)));
        recipes.add(heating("ice", "water", 1));
        return recipes;
    }

    /** Ice follows the rule in a smelter, where it is far quicker. */
    private static List<MachineRecipe> forMelter() {
        List<MachineRecipe> recipes = forBoth();
        WATER_IN_ICE.forEach((form, amount) -> {
            recipes.add(thawing(material(form, "Ice"), amount));
            if (form.startsWith("dust")) recipes.add(thawing(material(form, "Snow"), amount));
        });
        recipes.add(thawing(new ItemStack(Items.ICE), 1000));
        recipes.add(thawing(new ItemStack(Items.PACKED_ICE), 2000));
        recipes.add(thawing(new ItemStack(Items.SNOW_BLOCK), 1000));
        recipes.add(thawing(new ItemStack(Items.SNOWBALL), 250));
        return recipes;
    }

    private static MachineRecipe thawing(ItemStack ice, int water) {
        return new MachineRecipe(List.of(RecipeInput.used(ice)), List.of(), List.of(), List.of(new FluidStack(Fluids.WATER, water)),
                ENERGY_PER_TICK, 2L * water);
    }

    private static ItemStack material(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }

    private static List<MachineRecipe> forSmelter() {
        List<MachineRecipe> alloys = List.of(
                heating("molten.copper", "molten.annealedcopper", 16), heating("molten.iron", "molten.wroughtiron", 16),
                monazite("dust", 1440, 500), monazite("dustSmall", 360, 125), monazite("dustTiny", 160, 55));
        return Stream.concat(forBoth().stream(), alloys.stream()).toList();
    }

    private static MachineRecipe heating(String from, String to, long duration) {
        return new MachineRecipe(List.of(), List.of(), List.of(new FluidStack(GTFluids.get(from), 1)),
                List.of(new FluidStack(GTFluids.get(to), 1)), ENERGY_PER_TICK, duration);
    }

    /** Radioactive decay has left helium in it. */
    private static MachineRecipe monazite(String form, long duration, int helium) {
        return new MachineRecipe(List.of(RecipeInput.used(material(form, "Monazite"))),
                List.of(new RecipeOutput(material(form, "RareEarth"), RecipeOutput.CERTAIN / 2)),
                List.of(), List.of(new FluidStack(GTFluids.get("helium"), helium)), 4 * ENERGY_PER_TICK, duration);
    }
}
