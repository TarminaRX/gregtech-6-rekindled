package gregtech.machine.basic;

import gregtech.item.FluidDisplayItem;
import gregtech.recipe.RecipeMapSettings;
import gregtech.registry.GTFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** The tanks of a machine: first the inputs, then the outputs. */
public final class MachineTanks {
    private static final int SMALLEST_CAPACITY = 1000;
    /** An output tank that has more than this is full, unless a single batch is even larger. */
    private static final int FULL_OUTPUT = 16_000;
    /** The original shows one piece per bucket, up to this many. */
    private static final int MOST_DISPLAYED = 127;

    private final List<FluidTank> inputs;
    private final List<FluidTank> outputs;

    /**
     * @param parallelRuns how often the machine can run a recipe at once
     * @param onChange     called whenever something goes in or out
     */
    MachineTanks(RecipeMapSettings settings, int smallestCapacity, int parallelRuns, Runnable onChange) {
        inputs = IntStream.range(0, settings.fluidInputSlots()).<FluidTank>mapToObj(i ->
                new InputTank(settings, Math.max(SMALLEST_CAPACITY, smallestCapacity), parallelRuns, onChange)).toList();
        outputs = IntStream.range(0, settings.fluidOutputSlots()).<FluidTank>mapToObj(i -> new FluidTank(Integer.MAX_VALUE) {
            @Override
            protected void onContentsChanged() {
                onChange.run();
            }
        }).toList();
    }

    /** Holds two batches of the largest recipe for its fluid. */
    private static final class InputTank extends FluidTank {
        private final RecipeMapSettings settings;
        private final int parallelRuns;
        private final Runnable onChange;

        InputTank(RecipeMapSettings settings, int smallestCapacity, int parallelRuns, Runnable onChange) {
            super(smallestCapacity);
            this.settings = settings;
            this.parallelRuns = parallelRuns;
            this.onChange = onChange;
        }

        private int capacityFor(FluidStack contents) {
            long largestRecipe = GTFluids.definitionOf(contents.getFluid())
                    .map(definition -> settings.fluidInputSizes().getOrDefault(definition.name(), 0L)).orElse(0L);
            return Math.clamp(largestRecipe * parallelRuns * 2, capacity, Integer.MAX_VALUE);
        }

        @Override
        public int getCapacity() {
            return capacityFor(fluid);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, resource)) return 0;
            int filled = Math.min(capacityFor(resource) - fluid.getAmount(), resource.getAmount());
            if (filled <= 0) return 0;
            if (action.execute()) {
                fluid = resource.copyWithAmount(fluid.getAmount() + filled);
                onContentsChanged();
            }
            return filled;
        }

        @Override
        protected void onContentsChanged() {
            onChange.run();
        }
    }

    List<FluidTank> inputs() {
        return inputs;
    }

    List<FluidTank> outputs() {
        return outputs;
    }

    /** What is in the input tanks. */
    List<FluidStack> inputContents() {
        return inputs.stream().map(FluidTank::getFluid).toList();
    }

    /** What is in the output tanks. */
    List<FluidStack> outputContents() {
        return outputs.stream().map(FluidTank::getFluid).toList();
    }

    /**
     * Fills one input tank: the one that has the same fluid already, or an empty one.
     *
     * @param isUseful whether any recipe needs a fluid that is not there yet
     */
    int fill(FluidStack fluid, Predicate<FluidStack> isUseful, FluidAction action) {
        for (FluidTank tank : inputs) if (contains(tank, fluid)) return tank.fill(fluid, action);
        if (inputs.isEmpty() || fluid.isEmpty() || !isUseful.test(fluid)) return 0;
        for (FluidTank tank : inputs) if (tank.isEmpty()) return tank.fill(fluid, action);
        return 0;
    }

    boolean hasInput(FluidStack fluid) {
        return hasInput(fluid, false);
    }

    void use(FluidStack fluid) {
        use(fluid, false);
    }

    /** @param fromOutputs whether to look at the output tanks instead */
    boolean hasInput(FluidStack fluid, boolean fromOutputs) {
        return (fromOutputs ? outputs : inputs).stream().anyMatch(tank -> contains(tank, fluid) && tank.getFluidAmount() >= fluid.getAmount());
    }

    /** Takes a fluid out of the inputs or outputs. Only allowed after {@link #hasInput}. */
    void use(FluidStack fluid, boolean fromOutputs) {
        for (FluidTank tank : fromOutputs ? outputs : inputs) {
            if (!contains(tank, fluid) || tank.getFluidAmount() < fluid.getAmount()) continue;
            tank.drain(fluid.getAmount(), FluidAction.EXECUTE);
            return;
        }
        throw new IllegalStateException("There is not enough " + fluid);
    }

    /** Whether the results of a recipe may be added. Every fluid needs a tank of its own that is not full yet. */
    boolean hasRoomFor(List<FluidStack> results, int parallelRuns) {
        int emptyTanks = (int) outputs.stream().filter(FluidTank::isEmpty).count();
        for (FluidStack result : results) {
            FluidTank present = outputs.stream().filter(tank -> contains(tank, result)).findFirst().orElse(null);
            if (present == null) {
                if (--emptyTanks < 0) return false;
            } else {
                long full = Math.max(FULL_OUTPUT, 1 + (long) result.getAmount() * parallelRuns);
                if (present.getFluidAmount() >= full && !GTFluids.is(result.getFluid(), "VOID_OVERFLOW")) return false;
            }
        }
        return true;
    }

    /** Adds a result to the outputs, and returns whether that worked. What is above the capacity is lost. */
    boolean deliver(FluidStack result) {
        for (boolean toEmptyTank : new boolean[] {false, true}) {
            for (FluidTank tank : outputs) {
                if (toEmptyTank ? !tank.isEmpty() : !contains(tank, result)) continue;
                tank.fill(result, FluidAction.EXECUTE);
                return true;
            }
        }
        return false;
    }

    private static boolean contains(FluidTank tank, FluidStack fluid) {
        return !tank.isEmpty() && FluidStack.isSameFluidSameComponents(tank.getFluid(), fluid);
    }

    /** Pictures of the contents for the screen. */
    List<ItemStack> display() {
        return Stream.concat(inputs.stream(), outputs.stream()).map(tank -> {
            ItemStack display = FluidDisplayItem.of(tank.getFluid());
            return display.isEmpty() ? display
                    : display.copyWithCount(Math.clamp(tank.getFluidAmount() / FluidDisplayItem.BUCKET, 1, MOST_DISPLAYED));
        }).toList();
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("input_tanks", saveAll(inputs, registries));
        tag.put("output_tanks", saveAll(outputs, registries));
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        loadAll(inputs, tag.getList("input_tanks", Tag.TAG_COMPOUND), registries);
        loadAll(outputs, tag.getList("output_tanks", Tag.TAG_COMPOUND), registries);
    }

    private static ListTag saveAll(List<FluidTank> tanks, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        tanks.forEach(tank -> list.add(tank.getFluid().saveOptional(registries)));
        return list;
    }

    private static void loadAll(List<FluidTank> tanks, ListTag list, HolderLookup.Provider registries) {
        for (int i = 0; i < tanks.size(); i++) {
            tanks.get(i).setFluid(i < list.size() ? FluidStack.parseOptional(registries, list.getCompound(i)) : FluidStack.EMPTY);
        }
    }
}
