package gregtech.fluid;

import com.google.gson.reflect.TypeToken;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTFluids;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Connects materials with the fluids they become when they melt, boil or turn into plasma. */
public final class MaterialFluids {
    /** So much of a fluid holds so much of a material. */
    private record State(String fluid, int amount, long materialAmount) {}

    private record Entry(String material, @Nullable State liquid, @Nullable State gas, @Nullable State plasma) {
        @Nullable State in(MatterState state) {
            return switch (state) {
                case SOLID -> null;
                case LIQUID -> liquid;
                case GAS -> gas;
                case PLASMA -> plasma;
            };
        }
    }

    private static final Map<String, Entry> BY_MATERIAL = new HashMap<>();
    /** What a fluid is a state of. */
    private record Source(Material material, State state) {}

    /** Several materials can share a fluid. The first one in the export counts. */
    private static final Map<String, Source> SOURCES = new HashMap<>();
    private static final int BUCKET = 1000;

    static {
        for (Entry entry : ReferenceDataLoader.read("material-fluids.json", new TypeToken<List<Entry>>() {})) {
            Material material = MaterialCatalog.get().material(entry.material);
            BY_MATERIAL.put(entry.material, entry);
            for (MatterState matter : MatterState.values()) {
                State state = entry.in(matter);
                if (state == null) continue;
                GTFluids.get(state.fluid);
                SOURCES.putIfAbsent(state.fluid, new Source(material, state));
            }
        }
    }

    private MaterialFluids() {}

    /** Reads the data, if that has not happened yet. */
    public static void load() {}

    /** The fluid for an amount of material, or an empty stack if the material has none in that state. */
    public static FluidStack stack(Material material, MatterState matter, long amount, Rounding rounding) {
        Entry entry = BY_MATERIAL.get(material.name());
        State state = entry == null ? null : entry.in(matter);
        if (state == null) return FluidStack.EMPTY;
        int fluidAmount = Math.toIntExact(MaterialUnits.convert(amount, state.materialAmount, state.amount, rounding));
        return fluidAmount == 0 ? FluidStack.EMPTY : new FluidStack(GTFluids.get(state.fluid), fluidAmount);
    }

    /** Whether a material has a fluid in that state. */
    public static boolean exists(Material material, MatterState matter) {
        Entry entry = BY_MATERIAL.get(material.name());
        return entry != null && entry.in(matter) != null;
    }

    /** The other way round: the material that makes an amount of its fluid. */
    public static long materialIn(Material material, MatterState matter, int fluidAmount, Rounding rounding) {
        State state = BY_MATERIAL.get(material.name()).in(matter);
        if (state == null) throw new IllegalArgumentException(material.name() + " has no fluid as " + matter);
        return MaterialUnits.convert(fluidAmount, state.amount, state.materialAmount, rounding);
    }

    /** The material in 1000 units of a fluid, or empty if it is not a state of any material. */
    public static Optional<MaterialAmount> contentsOfBucket(Fluid fluid) {
        return contentsOf(fluid, BUCKET);
    }

    /** The material in an amount of a fluid, or empty if it is not a state of any material. */
    public static Optional<MaterialAmount> contentsOf(Fluid fluid, int amount) {
        return sourceOf(fluid).map(source -> new MaterialAmount(source.material.name(),
                MaterialUnits.convert(amount, source.state.amount, source.state.materialAmount, Rounding.DOWN)));
    }

    /** The other way round: how much of this very fluid holds an amount of its material, rounded up. */
    public static int amountHolding(Fluid fluid, long materialAmount) {
        State state = sourceOf(fluid).orElseThrow().state;
        return Math.toIntExact(MaterialUnits.convert(materialAmount, state.materialAmount, state.amount, Rounding.UP));
    }

    private static Optional<Source> sourceOf(Fluid fluid) {
        return GTFluids.definitionOf(fluid).map(definition -> SOURCES.get(definition.name()));
    }
}
