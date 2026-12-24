package gregtech.recipe;

import com.google.common.base.Suppliers;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialGroup;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Soaking that turns a material into another one and keeps the form: a steel plate in molten zinc becomes a galvanized
 * steel plate. This is the only way to galvanize steel, because no crucible makes it.
 */
final class BathSwaps implements CandidateSource {
    private static final long DURATION_PER_UNIT = 144;
    /** How much of an oil that comes from plants treats one unit of wood. */
    private static final int OIL = 100;
    private static final List<String> OILS = List.of("seedoil", "linoil", "hempoil", "nutoil", "binnie.juiceolive", "sunfloweroil", "creosote");
    /** They count as wood, but have been treated already, or are more like a metal, a leaf or a stone. */
    private static final Set<String> NO_UNTREATED_WOOD = Set.of("AnyWood", "AnyMagicalWood", "Bark", "Fireleaf", "Ironwood", "LiveRoot",
            "Marshmallow", "PetrifiedWood", "Steeleaf", "WoodPolished", "WoodTreated");
    /**
     * Ores and dusts have to be processed first. Scrap is not among these: the original means to leave it out as well, but
     * its condition never applies.
     */
    private static final List<String> EXCLUDED_FORM_TAGS = List.of("PREFIX.PREFIX_UNUSED", "PREFIX.PLANT_DROP", MaterialTags.CONTAINER_FORM,
            MaterialTags.DUST_BASED_FORM, MaterialTags.ORE_FORM, MaterialTags.ORE_PROCESSING_FORM);
    /** The original does not know what hot ingots are made of, so machines find nothing for them. */
    private static final String HOT_INGOT = "ingotHot";

    /** @param amount of the fluid for one unit of the material */
    private record Swap(Fluid fluid, int amount, Material product) {}

    /** By the name of the material that goes in. */
    private final Supplier<Map<String, List<Swap>>> swaps = Suppliers.memoize(BathSwaps::createAll);
    private final Supplier<Set<Fluid>> fluids = Suppliers.memoize(() -> {
        Set<Fluid> all = new HashSet<>();
        swaps.get().values().forEach(list -> list.forEach(swap -> all.add(swap.fluid)));
        return all;
    });

    private static Map<String, List<Swap>> createAll() {
        Map<String, List<Swap>> all = new HashMap<>();
        for (Material material : MaterialCatalog.get().materials()) {
            if (!material.hasTag(MaterialTags.WOOD) || NO_UNTREATED_WOOD.contains(material.name())) continue;
            for (String oil : OILS) add(all, material.name(), oil, OIL, "WoodTreated");
            add(all, material.name(), "fishoil", 1000, "WoodPolished");
            add(all, material.name(), "whaleoil", 500, "WoodPolished");
        }
        add(all, "Lead", "molten.midasium", 18, "Gold");
        add(all, "Oak", "holywater", 50, "Skyroot");
        add(all, "Amber", "holywater", 250, "GoldenAmber");
        add(all, "Tanzanite", "holywater", 250, "Zanite");
        addFiery(all, "Steeleaf", "Fireleaf");
        addFiery(all, "MeteoricSteel", "MeteoflameSteel");
        addFiery(all, "MeteoricBlackSteel", "MeteoflameBlackSteel");
        addFiery(all, "MeteoricBlueSteel", "MeteoflameBlueSteel");
        addFiery(all, "MeteoricRedSteel", "MeteoflameRedSteel");
        addFiery(all, "DamascusSteel", "FlamascusSteel");

        Collection<Material> steels = MaterialGroup.STEEL.members();
        for (Material steel : steels) add(all, steel.name(), "molten.zinc", 16, "SteelGalvanized");
        for (Material metal : MaterialGroup.IRON_OR_STEEL.members()) {
            if (!steels.contains(metal)) add(all, metal.name(), "molten.gold", 16, "GildedIron");
            if (!metal.name().equals("MeteoricSteel")) addFiery(all, metal.name(), "FierySteel");
        }
        for (Material diamond : MaterialGroup.DIAMOND.members()) add(all, diamond.name(), "molten.netherite", 36, "NetherizedDiamond");
        return all;
    }

    private static void addFiery(Map<String, List<Swap>> all, String material, String product) {
        add(all, material, "fieryblood", 144, product);
        add(all, material, "fierytears", 144, product);
    }

    private static void add(Map<String, List<Swap>> all, String material, String fluid, int amount, String product) {
        MaterialCatalog catalog = MaterialCatalog.get();
        all.computeIfAbsent(catalog.material(material).name(), name -> new ArrayList<>())
                .add(new Swap(GTFluids.get(fluid), amount, catalog.material(product)));
    }

    @Override
    public void prepare() {
        fluids.get();
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        if (inputs.fluids().stream().noneMatch(this::accepts)) return List.of();
        List<MachineRecipe> recipes = new ArrayList<>();
        for (ItemStack item : inputs.items()) {
            Optional<Content> content = swappable(item);
            if (content.isEmpty()) continue;
            for (Swap swap : swaps.get().get(content.get().material().name())) {
                for (FluidStack fluid : inputs.fluids()) {
                    if (fluid.is(swap.fluid)) recipe(item, content.get().form(), swap).ifPresent(recipes::add);
                }
            }
        }
        return recipes;
    }

    /** Empty if the product does not exist in this form. */
    private static Optional<MachineRecipe> recipe(ItemStack item, MaterialForm form, Swap swap) {
        ItemStack product = MaterialItemLookup.stack(form.name(), swap.product, 1);
        if (product.isEmpty()) return Optional.empty();
        int fluid = Math.toIntExact(MaterialUnits.convert(form.amount(), MaterialUnits.UNIT, swap.amount, Rounding.UP));
        long duration = Math.max(1, MaterialUnits.convert(form.amount(), MaterialUnits.UNIT, DURATION_PER_UNIT, Rounding.UP));
        return Optional.of(new MachineRecipe(List.of(RecipeInput.used(item.copyWithCount(1))), List.of(RecipeOutput.certain(product)),
                List.of(new FluidStack(swap.fluid, fluid)), List.of(), 0, duration));
    }

    private Optional<Content> swappable(ItemStack item) {
        return MaterialItemLookup.contentOf(item).filter(content -> swaps.get().containsKey(content.material().name()) && isSwappable(content.form()));
    }

    private static boolean isSwappable(MaterialForm form) {
        return form.amount() > 0 && !form.name().equals(HOT_INGOT) && EXCLUDED_FORM_TAGS.stream().noneMatch(form::hasTag);
    }

    @Override
    public boolean accepts(ItemStack input) {
        return swappable(input).filter(content -> swaps.get().get(content.material().name()).stream()
                .anyMatch(swap -> recipe(input, content.form(), swap).isPresent())).isPresent();
    }

    @Override
    public boolean accepts(FluidStack input) {
        return fluids.get().contains(input.getFluid());
    }
}
