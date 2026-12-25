package gregtech.recipe;

import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.world.level.Level;

/** Mixes the dust of any rock with lime and ash to dry concrete, in piles or in whole blocks. */
final class ConcreteRecipes implements CandidateSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final int CONCRETE = 11;
    private static final String DUST = "dust";
    private static final String BLOCK = "blockDust";

    /** What the original counts as stone, without concrete itself and the kinds of lime. */
    private static final Set<String> ROCKS = Set.of("Andesite", "Basalt", "Betweenstone", "Blackstone", "Blueschist",
            "Bluestone", "CallistoRock", "Castlerock", "CeresRock", "Chert", "Cragrock", "Dacite", "Deadrock", "Deepslate",
            "DeimosRock", "Diorite", "Eclogite", "Endstone", "Epidote", "ErisRock", "EuropaRock", "Gabbro", "GanymedeRock",
            "Gneiss", "Granite", "GraniteBlack", "GraniteRed", "Grayschist", "Greenschist", "Greenstone", "Greywacke",
            "Holystone", "IapetusRock", "IoRock", "JupiterRock", "Kepler22bRock", "Kimberlite", "Komatiite", "Livingrock",
            "MarsSand", "MarsStone", "Mazestone", "MercuryRock", "Migmatite", "MoonStone", "MoonTurf", "NeptuneRock",
            "NetherBrick", "Netherrack", "OberonRock", "PhobosRock", "Pinkschist", "Pitstone", "PlutoRock", "Prismarine",
            "PrismarineDark", "Pumice", "Quartzite", "Redrock", "RheaRock", "Rhyolite", "SaturnRock", "Shale", "Siltstone",
            "SkyStone", "Slate", "SpaceStone", "Stone", "Templerock", "TitanRock", "TitaniaRock", "TritonRock", "Umber",
            "UranusRock", "VenusRock");
    private static final Set<String> LIMES = Set.of("Calcite", "Chalk", "Dolomite", "Limestone", "Marble");
    private static final Set<String> ASHES = Set.of("Ashes", "DarkAshes", "VolcanicAshes");

    /** What is in one of the slots. */
    private record Dust(ItemStack stack, String form) {}

    /** Which forms go together. */
    private record Batch(String rock, int rocks, String lime, int limes, String ash, int ashes, String result, long duration) {}

    private static final List<Batch> BATCHES = List.of(
            new Batch(DUST, 9, DUST, 1, DUST, 1, DUST, 16),
            new Batch(BLOCK, 1, DUST, 1, DUST, 1, DUST, 144),
            new Batch(BLOCK, 9, BLOCK, 1, BLOCK, 1, BLOCK, 1296),
            new Batch(BLOCK, 9, BLOCK, 1, DUST, 9, BLOCK, 1296),
            new Batch(BLOCK, 9, DUST, 9, BLOCK, 1, BLOCK, 1296));

    /** The results of those that exist. Blocks of concrete dust do not yet. */
    private final Map<Batch, ItemStack> results = new LinkedHashMap<>();

    /** Also complains about typing errors. */
    @Override
    public void prepare() {
        ROCKS.forEach(MaterialCatalog.get()::material);
        LIMES.forEach(MaterialCatalog.get()::material);
        ASHES.forEach(MaterialCatalog.get()::material);
        for (Batch batch : BATCHES) {
            ItemStack result = MaterialItemLookup.stack(batch.result, MaterialCatalog.get().material("Concrete"), CONCRETE);
            if (!result.isEmpty()) results.put(batch, result);
        }
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        List<Dust> rocks = dustsOf(ROCKS, inputs);
        if (rocks.isEmpty()) return List.of();
        List<Dust> limes = dustsOf(LIMES, inputs);
        List<Dust> ashes = dustsOf(ASHES, inputs);
        List<MachineRecipe> recipes = new ArrayList<>();
        for (Dust rock : rocks) {
            for (Dust lime : limes) {
                for (Dust ash : ashes) batchOf(rock, lime, ash).ifPresent(batch -> recipes.add(mix(batch, rock, lime, ash)));
            }
        }
        return recipes;
    }

    /** Without those that are in several slots. */
    private static List<Dust> dustsOf(Set<String> materials, MachineInputs inputs) {
        List<Dust> dusts = new ArrayList<>();
        for (ItemStack item : inputs.items()) {
            Optional<Content> content = MaterialItemLookup.contentOf(item);
            if (content.isEmpty() || !materials.contains(content.get().material().name()) || !isDust(content.get())) continue;
            if (dusts.stream().noneMatch(dust -> dust.stack.is(item.getItem()))) dusts.add(new Dust(item, content.get().form().name()));
        }
        return dusts;
    }

    private Optional<Batch> batchOf(Dust rock, Dust lime, Dust ash) {
        return results.keySet().stream().filter(batch -> batch.rock.equals(rock.form) && batch.lime.equals(lime.form)
                && batch.ash.equals(ash.form)).findFirst();
    }

    private MachineRecipe mix(Batch batch, Dust rock, Dust lime, Dust ash) {
        return new MachineRecipe(List.of(rock.stack.copyWithCount(batch.rocks), lime.stack.copyWithCount(batch.limes),
                ash.stack.copyWithCount(batch.ashes)), List.of(results.get(batch)), ENERGY_PER_TICK, batch.duration);
    }

    private static boolean isDust(Content content) {
        return content.form().name().equals(DUST) || content.form().name().equals(BLOCK);
    }

    @Override
    public boolean accepts(ItemStack input) {
        return MaterialItemLookup.contentOf(input).filter(content -> results.keySet().stream().anyMatch(batch ->
                isIn(content, batch.rock, ROCKS) || isIn(content, batch.lime, LIMES) || isIn(content, batch.ash, ASHES))).isPresent();
    }

    private static boolean isIn(Content content, String form, Set<String> materials) {
        return content.form().name().equals(form) && materials.contains(content.material().name());
    }

    @Override
    public boolean accepts(FluidStack input) {
        return false;
    }

    /** Every mixture at once: amounts do not matter here. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return RecipeExamples.allAtOnce(this);
    }
}
