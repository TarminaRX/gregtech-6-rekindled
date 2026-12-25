package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.world.level.Level;

/**
 * Washes crushed ore with chemicals, which brings out one byproduct for certain: with mercury, or with a persulfate or a
 * firestone in water. Ore and dust can be whole or in tiny pieces.
 */
final class BathOreWashing implements CandidateSource {
    private static final String MERCURY = "PROCESSING.WASHING_MERCURY";
    private static final String PERSULFATE = "PROCESSING.WASHING_PERSULFATE";
    private static final String FIRESTONE = "PROCESSING.WASHING_FIRESTONE";
    /** What dusts do, by their material. */
    private static final Map<String, String> CHEMICALS = Map.of(
            "SodiumPersulfate", PERSULFATE, "PotassiumPersulfate", PERSULFATE,
            "Firestone", FIRESTONE, "Pyrotheum", FIRESTONE, "Octine", FIRESTONE);

    private static final long DURATION_PER_PIECE = 16;
    private static final int MERCURY_PER_PIECE = 16;
    private static final int WATER_PER_PIECE = 100;
    /** The heat of a firestone boils all of the water. */
    private static final int STEAM_PER_PIECE = WATER_PER_PIECE * 160;
    /** A whole piece of ore gives nine tiny pieces of the byproduct, which are spread over all slots that are left. */
    private static final List<Integer> SPREAD = List.of(2, 2, 2, 2, 1);

    /** @param pieces how many tiny pieces one of these is */
    private record Part(ItemStack stack, Material material, int pieces) {
        /** As many as it takes for a number of tiny pieces. */
        RecipeInput used(int tinyPieces) {
            return RecipeInput.used(stack.copyWithCount(tinyPieces / pieces));
        }
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        List<MachineRecipe> recipes = new ArrayList<>();
        for (FluidStack fluid : inputs.fluids()) {
            if (!accepts(fluid)) continue;
            List<Part> ores = inputs.items().stream().flatMap(BathOreWashing::ore).toList();
            if (ores.isEmpty()) continue;
            if (isMercury(fluid)) {
                for (Part ore : ores) addWashing(recipes, ore, ore.pieces, List.of(), MERCURY, fluid.copyWithAmount(MERCURY_PER_PIECE * ore.pieces), List.of());
                continue;
            }
            for (Part chemical : inputs.items().stream().flatMap(BathOreWashing::chemical).toList()) {
                String method = CHEMICALS.get(chemical.material.name());
                for (Part ore : ores) {
                    int pieces = Math.max(ore.pieces, chemical.pieces);
                    addWashing(recipes, ore, pieces, List.of(chemical.used(pieces)), method, fluid.copyWithAmount(WATER_PER_PIECE * pieces),
                            method.equals(FIRESTONE) ? List.of(new FluidStack(GTFluids.get("steam"), STEAM_PER_PIECE * pieces)) : List.of());
                }
            }
        }
        return recipes;
    }

    private static void addWashing(List<MachineRecipe> recipes, Part ore, int pieces, List<RecipeInput> chemical, String method,
                                   FluidStack fluid, List<FluidStack> fluidOutputs) {
        Material byproduct = byproductOf(ore.material, method);
        if (byproduct == null) return;
        List<RecipeOutput> outputs = new ArrayList<>();
        if (pieces == 1) {
            outputs.add(RecipeOutput.certain(CleanedOre.purifiedTiny(ore.material, 1)));
            outputs.add(RecipeOutput.certain(CleanedOre.purifiedTiny(byproduct, 1)));
        } else {
            outputs.add(RecipeOutput.certain(CleanedOre.purified(ore.material, 1)));
            for (int count : SPREAD) outputs.add(RecipeOutput.certain(CleanedOre.purifiedTiny(byproduct, count)));
        }
        List<RecipeInput> inputs = Stream.concat(Stream.of(ore.used(pieces)), chemical.stream()).toList();
        recipes.add(new MachineRecipe(inputs, outputs, List.of(fluid), fluidOutputs, 0, DURATION_PER_PIECE * pieces));
    }

    /** The first byproduct that can be washed out like that, or else the ore itself. Null if it is no use. */
    private static Material byproductOf(Material ore, String method) {
        return Stream.concat(ore.byproducts().stream().map(MaterialCatalog.get()::material), Stream.of(ore))
                .filter(material -> material.hasTag(method) && !CleanedOre.purifiedTiny(material, 1).isEmpty())
                .findFirst().orElse(null);
    }

    private static Stream<Part> ore(ItemStack stack) {
        return part(stack, "crushed", "crushedTiny").filter(part -> isWashable(part.material));
    }

    private static Stream<Part> chemical(ItemStack stack) {
        return part(stack, "dust", "dustTiny").filter(part -> CHEMICALS.containsKey(part.material.name()));
    }

    private static Stream<Part> part(ItemStack stack, String whole, String tiny) {
        Content content = MaterialItemLookup.contentOf(stack).orElse(null);
        if (content == null) return Stream.empty();
        String form = content.form().name();
        if (form.equals(whole)) return Stream.of(new Part(stack, content.material(), CleanedOre.TINY_PIECES));
        return form.equals(tiny) ? Stream.of(new Part(stack, content.material(), 1)) : Stream.empty();
    }

    private static boolean isWashable(Material material) {
        return !material.hasTag(MaterialTags.ANTIMATTER) && !material.name().equals("Bedrock") && CleanedOre.exists("dust", material)
                && CleanedOre.exists("crushed", material) && CleanedOre.exists("crushedTiny", material);
    }

    private static boolean isMercury(FluidStack fluid) {
        return fluid.is(GTFluids.get("mercury"));
    }

    @Override
    public boolean accepts(ItemStack input) {
        return chemical(input).findAny().isPresent() || ore(input).anyMatch(ore -> Stream.of(MERCURY, PERSULFATE, FIRESTONE)
                .anyMatch(method -> byproductOf(ore.material, method) != null));
    }

    @Override
    public boolean accepts(FluidStack input) {
        return Waters.contain(input) || isMercury(input);
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        List<ItemStack> chemicals = RecipeExamples.allItems().filter(item -> chemical(item).findAny().isPresent()).toList();
        List<FluidStack> fluids = RecipeExamples.allFluids().filter(this::accepts).toList();
        return RecipeExamples.allItems().filter(item -> ore(item).findAny().isPresent()).flatMap(ore -> fluids.stream().flatMap(fluid ->
                candidates(new MachineInputs(Stream.concat(Stream.of(ore), chemicals.stream()).toList(), List.of(fluid))).stream()));
    }
}
