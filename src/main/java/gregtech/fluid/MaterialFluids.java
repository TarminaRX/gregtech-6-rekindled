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
    /** Several materials can share a fluid. The first one in the export counts. */
    private static final Map<String, MaterialAmount> CONTENTS_OF_ONE_BUCKET = new HashMap<>();
    private static final int BUCKET = 1000;

    static {
        for (Entry entry : ReferenceDataLoader.read("material-fluids.json", new TypeToken<List<Entry>>() {})) {
            MaterialCatalog.get().material(entry.material);
            BY_MATERIAL.put(entry.material, entry);
            for (MatterState matter : MatterState.values()) {
                State state = entry.in(matter);
                if (state == null) continue;
                GTFluids.get(state.fluid);
                long perBucket = MaterialUnits.convert(BUCKET, state.amount, state.materialAmount, Rounding.DOWN);
                CONTENTS_OF_ONE_BUCKET.putIfAbsent(state.fluid, new MaterialAmount(entry.material, perBucket));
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

    /** The material in 1000 units of a fluid, or empty if it is not a state of any material. */
    public static Optional<MaterialAmount> contentsOfBucket(Fluid fluid) {
        return GTFluids.definitionOf(fluid).map(definition -> CONTENTS_OF_ONE_BUCKET.get(definition.name()));
    }
}
