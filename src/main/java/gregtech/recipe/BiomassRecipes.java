package gregtech.recipe;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lets any plant rot in nearly anything that can be drunk. How much biomass that gives depends on the fluid, and how much
 * of the plant is needed on its size.
 */
final class BiomassRecipes implements FluidRecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    /** The name of the result. */
    static final String BIOMASS = "ic2biomass";
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final String BALES_OF_GRASS = "gregtech:gt.block.bale.grass";
    private static final String BALES_OF_CROPS = "gregtech:gt.block.bale.crop";
    private static final int BUSH = 32_759;
    private static final int LANTERN = 32_758;
    /** So much of a fluid goes with a whole bale of plants. */
    private static final int FLUID_PER_BALE = 1080;

    /**
     * A plant.
     *
     * @param perBale how many of it are as much as a bale
     * @param speed   ticks for a bale in the quickest fluid
     */
    private record Plant(int perBale, int speed) {}

    /**
     * What a fluid does with a bale of plants.
     *
     * @param biomass  how much comes out
     * @param slowness how much longer it takes than in the quickest one
     */
    private record Yield(int biomass, int slowness) {}

    private volatile Map<Item, Plant> plants;

    BiomassRecipes() {}

    @Override
    public void prepare() {
        plants();
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        for (ItemStack item : inputs.items()) {
            Plant plant = plants().get(item.getItem());
            if (plant == null) continue;
            int needed = FLUID_PER_BALE / plant.perBale;
            for (FluidStack fluid : inputs.fluids()) {
                if (fluid.getAmount() < needed) continue;
                Optional<MachineRecipe> recipe = yieldOf(fluid.getFluid()).map(yield -> new MachineRecipe(
                        List.of(RecipeInput.used(item.copyWithCount(1))), List.of(), List.of(fluid.copyWithAmount(needed)),
                        List.of(new FluidStack(GTFluids.get(BIOMASS), yield.biomass / plant.perBale)),
                        ENERGY_PER_TICK, plant.speed * yield.slowness / plant.perBale));
                if (recipe.isPresent()) return recipe;
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return plants().containsKey(input.getItem());
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return yieldOf(input.getFluid()).isPresent();
    }

    private static Optional<Yield> yieldOf(Fluid fluid) {
        return GTFluids.definitionOf(fluid).map(definition -> switch (definition.name()) {
            case "potion.idunsapplejuice" -> new Yield(210_600, 1);
            case "potion.goldenapplejuice" -> new Yield(29_160, 1);
            case "goldencarrotjuice" -> new Yield(6480, 1);
            case "royaljelly" -> new Yield(12_560, 2);
            case "honeydew", "mushroomsoup", "rottendrink" -> new Yield(3240, 2);
            default -> definition.is("JUICE") || definition.is("HONEY") ? new Yield(3240, 3)
                    : definition.is("MILK") ? new Yield(2160, 3)
                    : definition.is("WATER") ? new Yield(1080, 4) : null;
        });
    }

    private Map<Item, Plant> plants() {
        if (plants == null) plants = Map.copyOf(findPlants());
        return plants;
    }

    private static Map<Item, Plant> findPlants() {
        Map<Item, Plant> plants = new HashMap<>();
        add(plants, new Plant(1, 64), "hay_block", "melon_block");
        add(plants, new Plant(2, 64), "pumpkin");
        add(plants, new Plant(8, 64), "brown_mushroom", "red_mushroom", "brown_mushroom_block", "red_mushroom_block",
                "red_flower", "yellow_flower", "double_plant", "cactus", "vine", "reeds");
        add(plants, new Plant(9, 64), "melon", "wheat", "carrot", "potato", "poisonous_potato");
        add(plants, new Plant(16, 64), "egg");
        plants.put(GTTrees.RUBBER_RESIN.get(), new Plant(6, 32));
        IndicatorPlants.forEachFlower(flower -> plants.put(flower, new Plant(IndicatorPlants.FLOWERS_PER_BALE, 64)));
        IndicatorPlants.forEachGlowtus(glowtus -> plants.put(glowtus, new Plant(IndicatorPlants.GLOWTUS_PER_BALE, 64)));
        plants.put(GTWoods.NUT_REMAINS.get(), new Plant(8, 64));
        addVariants(plants, new Plant(9, 64), "tallgrass", 1, 2);
        addIfPresent(plants, new Plant(1, 64), BALES_OF_GRASS, 0, 1);
        addIfPresent(plants, new Plant(1, 16), BALES_OF_GRASS, 2, 3);
        addIfPresent(plants, new Plant(1, 64), BALES_OF_CROPS, 0, 1, 2, 3);
        addIfPresent(plants, new Plant(1, 64), OldItems.MACHINES, BUSH, LANTERN);
        addIfPresent(plants, new Plant(9, 64), FOOD, 12000, 12001, 12004, 12005, 12006, 12007);
        // Moldy and rotten grass
        addIfPresent(plants, new Plant(9, 16), FOOD, 12002, 12003);
        // Remains of plants, fruit and vegetables, and the cores of four apples
        addIfPresent(plants, new Plant(8, 64), FOOD, 12100, 12101, 12102, 212, 222, 232, 242);
        addVariants(plants, new Plant(16, 64), "dye", 2, 3);
        for (String crop : List.of("Wheat", "Barley", "Rye", "Rice", "Oat", "AbyssalOat", "Corn", "Potato")) addDust(plants, crop, 64);
        for (String waste : List.of("MeatRotten", "FishRotten")) addDust(plants, waste, 16);
        return plants;
    }

    private static void add(Map<Item, Plant> plants, Plant plant, String... oldNames) {
        for (String name : oldNames) addVariants(plants, plant, name, OldItems.ANY_META);
    }

    private static void addVariants(Map<Item, Plant> plants, Plant plant, String oldName, int... metas) {
        for (int meta : metas) {
            var items = OldItems.find("minecraft:" + oldName, meta);
            if (items.isEmpty()) throw new IllegalStateException("There is no plant called " + oldName);
            items.forEach(item -> plants.putIfAbsent(item, plant));
        }
    }

    /** For what other classes may not have registered yet. */
    private static void addIfPresent(Map<Item, Plant> plants, Plant plant, String oldName, int... metas) {
        for (int meta : metas) OldItems.find(oldName, meta).forEach(item -> plants.putIfAbsent(item, plant));
    }

    private static void addDust(Map<Item, Plant> plants, String material, int speed) {
        plants.put(find("dust", material).orElseThrow(), new Plant(9, speed));
        plants.put(find("blockDust", material).orElseThrow(), new Plant(1, speed));
    }

    private static Optional<Item> find(String form, String material) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return MaterialItemLookup.find(catalog.form(form), catalog.material(material));
    }
}
