package gregtech.recipe;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.world.level.Level;

/** Stirs construction foam out of the dust of a rock, sand, clay and water. The rock decides about its colour. */
final class FoamRecipes implements CandidateSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long SMALL_DURATION = 128;
    private static final int INGREDIENTS = 3;
    private static final int SMALL_FOAM = 1000;
    private static final int SMALL_ROCK = 6;
    private static final int SMALL_SAND = 2;
    /** How much more a whole piece of clay makes than a small pile of it. */
    private static final int LARGE = 4;

    /** The names of the fluids by rock. */
    private static final Map<String, String> FOAMS = new HashMap<>();

    static {
        add("ic2constructionfoam", "Asbestos", "Chert", "Concrete", "Dolomite", "Gneiss", "OilShale", "Rhyolite", "Shale", "Stone", "Talc");
        add("cfoam.white", "Calcite", "Castlerock", "Chalk", "Diorite", "Endstone", "Holystone", "Livingrock", "Marble");
        add("cfoam.black", "Basalt", "Deepslate", "Gabbro", "GraniteBlack");
        add("cfoam.gray", "Cragrock", "Eclogite", "Migmatite", "Slate", "SpaceStone");
        add("cfoam.lightgray", "Andesite", "Dacite", "Deadrock", "Greywacke", "MoonStone", "MoonTurf");
        add("cfoam.lightblue", "Blueschist");
        add("cfoam.lime", "Betweenstone", "Greenschist", "Prismarine");
        add("cfoam.green", "Mazestone", "Pitstone", "PrismarineDark");
        add("cfoam.red", "Granite", "GraniteRed", "MarsSand", "MarsStone", "Netherrack", "Redrock");
        add("cfoam.yellow", "Komatiite", "Templerock");
        add("cfoam.orange", "Limestone");
        add("cfoam.pink", "Quartzite", "Siltstone");
        add("cfoam.brown", "Kimberlite", "Umber");
    }

    /** What the original counts as silicon dioxide. */
    private static final Set<String> SANDS = Set.of("BlackEndSand", "BlazeQuartz", "CertusQuartz", "ChargedCertusQuartz",
            "ElvenQuartz", "Flint", "Fluix", "Glass", "LavenderQuartz", "ManaQuartz", "MilkyQuartz", "NetherQuartz",
            "QuartzBlack", "Quartzite", "RedQuartz", "RedSand", "Sand", "SiliconDioxide", "SmokeyQuartz", "SunnyQuartz",
            "VoidQuartz", "WhiteEndSand");
    private static final Set<String> CLAYS = Set.of("Bentonite", "Clay", "ClayBrown", "ClayRed", "Kaolinite", "Palygorskite");

    /** A dust in one of the slots. Recipes are made of these stacks, because looking up items by material takes longer. */
    private record Dust(ItemStack stack, String material, boolean isWhole) {
        static Optional<Dust> of(ItemStack stack) {
            return MaterialItemLookup.contentOf(stack).filter(FoamRecipes::isIngredient)
                    .map(content -> new Dust(stack, content.material().name(), isDust(content)));
        }

        boolean isRock() {
            return isWhole && FOAMS.containsKey(material);
        }

        boolean isSand() {
            return isWhole && SANDS.contains(material);
        }

        boolean isClay() {
            return CLAYS.contains(material);
        }

        RecipeInput used(int count) {
            return RecipeInput.used(stack.copyWithCount(count));
        }
    }

    /** What tells two recipes apart. */
    private record Mixture(String rock, String sand, String clay, boolean isLarge, Fluid water) {}

    private static void add(String foam, String... rocks) {
        for (String rock : rocks) if (FOAMS.put(rock, foam) != null) throw new IllegalStateException("Two foams of " + rock);
    }

    /** Complains about typing errors. */
    @Override
    public void prepare() {
        FOAMS.forEach((rock, foam) -> {
            MaterialCatalog.get().material(rock);
            GTFluids.get(foam);
        });
        SANDS.forEach(MaterialCatalog.get()::material);
        CLAYS.forEach(MaterialCatalog.get()::material);
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        List<FluidStack> waters = inputs.fluids().stream().filter(Waters::contain).toList();
        if (waters.isEmpty()) return List.of();
        List<Dust> dusts = inputs.items().stream().flatMap(item -> Dust.of(item).stream()).toList();
        if (dusts.size() < INGREDIENTS) return List.of();

        List<MachineRecipe> recipes = new ArrayList<>();
        // The same dust can be in several slots.
        Set<Mixture> found = new HashSet<>();
        for (Dust rock : dusts) {
            if (!rock.isRock()) continue;
            for (Dust sand : dusts) {
                if (sand == rock || !sand.isSand()) continue;
                for (Dust clay : dusts) {
                    if (!clay.isClay()) continue;
                    for (FluidStack water : waters) {
                        if (found.add(new Mixture(rock.material, sand.material, clay.material, clay.isWhole, water.getFluid()))) {
                            recipes.add(mix(rock, sand, clay, water));
                        }
                    }
                }
            }
        }
        return recipes;
    }

    private static MachineRecipe mix(Dust rock, Dust sand, Dust clay, FluidStack water) {
        int size = clay.isWhole ? LARGE : 1;
        return new MachineRecipe(
                List.of(rock.used(SMALL_ROCK * size), sand.used(SMALL_SAND * size), clay.used(1)),
                List.of(), List.of(water.copyWithAmount(SMALL_FOAM * size)),
                List.of(new FluidStack(GTFluids.get(FOAMS.get(rock.material)), SMALL_FOAM * size)),
                ENERGY_PER_TICK, SMALL_DURATION * size);
    }

    private static boolean isIngredient(Content content) {
        String material = content.material().name();
        return CLAYS.contains(material) && content.form().name().equals("dustSmall")
                || isDust(content) && (FOAMS.containsKey(material) || SANDS.contains(material) || CLAYS.contains(material));
    }

    private static boolean isDust(Content content) {
        return content.form().name().equals("dust");
    }

    @Override
    public boolean accepts(ItemStack input) {
        return MaterialItemLookup.contentOf(input).filter(FoamRecipes::isIngredient).isPresent();
    }

    @Override
    public boolean accepts(FluidStack input) {
        return Waters.contain(input);
    }

    /** Every mixture at once: amounts do not matter here. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return RecipeExamples.allAtOnce(this);
    }
}
