package gregtech.recipe;

import gregtech.fluid.MaterialFluids;
import gregtech.item.UsbData;
import gregtech.machine.computer.UsbItems;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Turns matter into a material that a molecular scanner wrote on a USB stick, and biomass into plants and food.
 *
 * <p>The data can also come through a USB cable from a switch next to the machine.
 */
public final class ReplicatorRecipes {
    private static final String MAP = "gt.recipe.replicator";
    private static final String REPLICABLE = "PROCESSING.UUM_SYNTHESISABLE";
    private static final long ENERGY_PER_TICK = 1;
    private static final long DURATION_PER_PARTICLE = 256;
    /** In Kelvin, as in the original. */
    private static final long ROOM_TEMPERATURE = 293;

    /** A form and how many pieces are one unit. */
    private record Pieces(String form, int count) {}

    /** The first one that exists is what comes out. */
    private static final List<Pieces> FORMS = List.of(new Pieces("gem", 1), new Pieces("plateGem", 1), new Pieces("ingot", 1),
            new Pieces("plate", 1), new Pieces("nugget", 9), new Pieces("chunkGt", 4), new Pieces("dust", 1),
            new Pieces("dustTiny", 9), new Pieces("dustSmall", 4), new Pieces("stick", 2));
    /**
     * Those that prefer to be dust although they also exist as something else. The original calls that their priority
     * prefix, which matters nowhere else.
     */
    private static final Set<String> RATHER_DUST = Set.of("AluminiumFluoride", "Ceramic", "FerrousChloride", "Gloomstone", "Glowstone",
            "GlowstoneCeres", "GlowstoneEnceladus", "GlowstoneIo", "GlowstonePluto", "GlowstoneProteus", "LithiumChlorate",
            "LithiumChloride", "LithiumPerchlorate", "ManganeseChloride", "Nikolite", "Porcelain", "PotassiumCarbonate", "Redstone",
            "Salt", "SodiumCarbonate", "Sulfur", "Sylvite");

    public static final RecipeMap REPLICATOR = RecipeMap.of(MAP, List.of(new ClashingRecipes(ExportedRecipes.of(MAP)), new Scanned()));

    private ReplicatorRecipes() {}

    /** What a stick with this material on it does, or empty if the material cannot be made of matter. */
    static Optional<MachineRecipe> recipe(Material material, ItemStack stick) {
        if (!material.hasTag(REPLICABLE) || material.hasTag(MaterialTags.ANTIMATTER)) return Optional.empty();
        FluidStack fluid = MaterialFluids.stack(material, stateAtRoomTemperature(material), MaterialUnits.UNIT, Rounding.DOWN);
        ItemStack item = fluid.isEmpty() ? itemOf(material) : ItemStack.EMPTY;
        if (item.isEmpty() && fluid.isEmpty()) {
            // A plate of planks that do not exist yet must not turn into anything else.
            if (MolecularScannerRecipes.PLANKS.containsValue(material.name())) return Optional.empty();
            fluid = Stream.of(MatterState.LIQUID, MatterState.GAS, MatterState.PLASMA)
                    .map(state -> MaterialFluids.stack(material, state, MaterialUnits.UNIT, Rounding.DOWN))
                    .filter(found -> !found.isEmpty()).findFirst().orElse(FluidStack.EMPTY);
            if (fluid.isEmpty()) return Optional.empty();
        }
        List<FluidStack> matter = Stream.of(MatterFabricatorRecipes.matter(MatterFabricatorRecipes.NEUTRAL_MATTER, material.neutrons()),
                MatterFabricatorRecipes.matter(MatterFabricatorRecipes.CHARGED_MATTER, material.protons())).filter(kind -> !kind.isEmpty()).toList();
        return Optional.of(new MachineRecipe(List.of(RecipeInput.kept(stick)),
                item.isEmpty() ? List.of() : List.of(RecipeOutput.certain(item)), matter, fluid.isEmpty() ? List.of() : List.of(fluid),
                ENERGY_PER_TICK, (material.protons() + material.neutrons()) * DURATION_PER_PARTICLE));
    }

    /** Solid if it stays an item, which has no fluid. */
    private static MatterState stateAtRoomTemperature(Material material) {
        if (material.meltingPoint() > ROOM_TEMPERATURE) return MatterState.SOLID;
        if (material.plasmaPoint() <= ROOM_TEMPERATURE) return MatterState.PLASMA;
        return material.boilingPoint() <= ROOM_TEMPERATURE ? MatterState.GAS : MatterState.LIQUID;
    }

    private static ItemStack itemOf(Material material) {
        for (Map.Entry<Integer, String> planks : MolecularScannerRecipes.PLANKS.entrySet()) {
            if (planks.getValue().equals(material.name())) {
                return OldItems.find(MolecularScannerRecipes.ORIGINAL_PLANKS, planks.getKey()).stream().map(ItemStack::new).findFirst().orElse(ItemStack.EMPTY);
            }
        }
        if (RATHER_DUST.contains(material.name())) return MaterialItemLookup.stack("dust", material, 1);
        return FORMS.stream().map(pieces -> MaterialItemLookup.stack(pieces.form, material, pieces.count))
                .filter(stack -> !stack.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
    }

    /** Reads the first stick that is good enough, even if another one has something more useful on it. */
    private static final class Scanned implements FluidRecipeSource {
        @Override
        public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
            return inputs.items().stream().filter(MolecularScannerRecipes::isStick).findFirst()
                    .flatMap(stick -> materialOn(stick).flatMap(material -> recipe(material, stick))).filter(inputs::areEnoughFor);
        }

        /** Nothing if a material has been removed since. */
        private static Optional<Material> materialOn(ItemStack stick) {
            return UsbData.of(stick, UsbData.MATERIAL).map(content -> content.getString(MolecularScannerRecipes.MATERIAL))
                    .flatMap(name -> MaterialCatalog.get().materials().stream().filter(material -> material.name().equals(name)).findFirst());
        }

        @Override
        public boolean accepts(Level level, ItemStack input) {
            return MolecularScannerRecipes.isStick(input) || UsbItems.CABLE.includes(input, MolecularScannerRecipes.USB_TIER);
        }

        @Override
        public boolean accepts(Level level, FluidStack input) {
            return input.is(GTFluids.get(MatterFabricatorRecipes.CHARGED_MATTER)) || input.is(GTFluids.get(MatterFabricatorRecipes.NEUTRAL_MATTER));
        }
    }
}
