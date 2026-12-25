package gregtech.machine.handwork;

import gregtech.fluid.FluidContainers;
import gregtech.registry.GTFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The tanks of a bowl, pot or juicer: first those that something goes into, then those that something comes out of.
 *
 * <p>For pipes, funnels and taps it is an ordinary fluid handler. They fill the former and empty the latter.
 */
public final class HandTanks implements IFluidHandler {
    /** From here on, a recipe has to wait until somebody takes some of the result away. */
    private static final int FULL = 1000;
    private static final int TICKS_PER_TANK = 20;

    private final List<FluidStack> inputs;
    private final List<FluidStack> outputs;
    private final int capacity;
    private final Predicate<FluidStack> accepts;
    private final HandworkBlockEntity owner;

    /** @param accepts what may go into an empty tank */
    HandTanks(int inputs, int outputs, int capacity, Predicate<FluidStack> accepts, HandworkBlockEntity owner) {
        this.inputs = emptyTanks(inputs);
        this.outputs = emptyTanks(outputs);
        this.capacity = capacity;
        this.accepts = accepts;
        this.owner = owner;
    }

    private static List<FluidStack> emptyTanks(int count) {
        List<FluidStack> tanks = new ArrayList<>();
        for (int i = 0; i < count; i++) tanks.add(FluidStack.EMPTY);
        return tanks;
    }

    /** The original's idea of what stays in an open bowl by itself. */
    static boolean isHeavierThanAir(FluidStack fluid) {
        return fluid.getFluidType().getDensity(fluid) > 0;
    }

    static boolean isLighterThanAir(FluidStack fluid) {
        return fluid.getFluidType().getDensity(fluid) < 0;
    }

    static long temperatureOf(FluidStack fluid) {
        return fluid.getFluidType().getTemperature(fluid);
    }

    static boolean isIn(FluidStack fluid, String group) {
        return GTFluids.is(fluid.getFluid(), group);
    }

    List<FluidStack> inputs() {
        return inputs;
    }

    List<FluidStack> outputs() {
        return outputs;
    }

    int capacity() {
        return capacity;
    }

    /** What can be seen in it: results first. */
    FluidStack visible() {
        return Stream.concat(outputs.stream(), inputs.stream()).filter(fluid -> !fluid.isEmpty()).findFirst().orElse(FluidStack.EMPTY);
    }

    /**
     * Whether the results of a recipe fit.
     *
     * @param endures whether a fluid may be added to more of its kind. The original does not ask that for an empty tank
     */
    boolean haveSpaceFor(List<FluidStack> results, Predicate<FluidStack> endures) {
        for (int tank = 0; tank < outputs.size() && tank < results.size(); tank++) {
            FluidStack present = outputs.get(tank);
            FluidStack added = results.get(tank);
            if (present.getAmount() + (long) added.getAmount() > capacity) return false;
            if (present.isEmpty() || added.isEmpty()) continue;
            if (!FluidStack.isSameFluidSameComponents(present, added) || !endures.test(added)
                    || present.getAmount() >= Math.max(FULL, added.getAmount() + 1)) return false;
        }
        return true;
    }

    void add(List<FluidStack> results) {
        for (int tank = 0; tank < outputs.size() && tank < results.size(); tank++) {
            FluidStack added = results.get(tank);
            if (!added.isEmpty()) outputs.set(tank, added.copyWithAmount(outputs.get(tank).getAmount() + added.getAmount()));
        }
        owner.contentsChanged();
    }

    /** Pours into the held container whatever fits. @return whether anything did */
    boolean fillHeld(Hand hand) {
        for (List<FluidStack> tanks : List.of(outputs, inputs)) {
            for (FluidStack fluid : tanks) {
                var filled = FluidContainers.fill(hand.held(), fluid);
                if (filled.isEmpty()) continue;
                fluid.shrink(filled.get().amount());
                hand.replaceOne(filled.get().container());
                owner.contentsChanged();
                return true;
            }
        }
        return false;
    }

    /** Throws away up to a bucket, results first. */
    long plunge() {
        for (List<FluidStack> tanks : List.of(outputs, inputs)) {
            for (FluidStack fluid : tanks) {
                if (fluid.isEmpty()) continue;
                int amount = Math.min(FluidType.BUCKET_VOLUME, fluid.getAmount());
                fluid.shrink(amount);
                owner.contentsChanged();
                return amount;
            }
        }
        return 0;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        int tank = tankFor(resource);
        if (tank < 0) return 0;
        FluidStack present = inputs.get(tank);
        int amount = Math.min(resource.getAmount(), capacity - present.getAmount());
        if (amount > 0 && action.execute()) {
            inputs.set(tank, resource.copyWithAmount(present.getAmount() + amount));
            owner.contentsChanged();
        }
        return amount;
    }

    /** Every fluid only gets one tank. */
    private int tankFor(FluidStack fluid) {
        if (fluid.isEmpty()) return -1;
        for (int tank = 0; tank < inputs.size(); tank++) if (FluidStack.isSameFluidSameComponents(inputs.get(tank), fluid)) return tank;
        if (!accepts.test(fluid)) return -1;
        for (int tank = 0; tank < inputs.size(); tank++) if (inputs.get(tank).isEmpty()) return tank;
        return -1;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) return FluidStack.EMPTY;
        for (FluidStack fluid : outputs) if (FluidStack.isSameFluidSameComponents(fluid, resource)) return drain(fluid, resource.getAmount(), action);
        return FluidStack.EMPTY;
    }

    /** All of them get their turn, a second each. */
    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        Level level = owner.getLevel();
        long first = level == null ? 0 : level.getGameTime() / TICKS_PER_TANK;
        for (int i = 0; i < outputs.size(); i++) {
            FluidStack fluid = outputs.get((int) ((first + i) % outputs.size()));
            if (!fluid.isEmpty()) return drain(fluid, maximum, action);
        }
        return FluidStack.EMPTY;
    }

    private FluidStack drain(FluidStack fluid, int maximum, FluidAction action) {
        int amount = Math.min(maximum, fluid.getAmount());
        if (amount <= 0) return FluidStack.EMPTY;
        FluidStack drained = fluid.copyWithAmount(amount);
        if (action.execute()) {
            fluid.shrink(amount);
            owner.contentsChanged();
        }
        return drained;
    }

    @Override
    public int getTanks() {
        return inputs.size() + outputs.size();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return (tank < inputs.size() ? inputs.get(tank) : outputs.get(tank - inputs.size())).copy();
    }

    @Override
    public int getTankCapacity(int tank) {
        return capacity;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank < inputs.size() && accepts.test(stack);
    }

    ListTag save(HolderLookup.Provider registries) {
        ListTag tags = new ListTag();
        Stream.concat(inputs.stream(), outputs.stream()).forEach(fluid -> tags.add(fluid.saveOptional(registries)));
        return tags;
    }

    void load(ListTag tags, HolderLookup.Provider registries) {
        for (int tank = 0; tank < getTanks(); tank++) {
            FluidStack fluid = tank < tags.size() ? FluidStack.parseOptional(registries, tags.getCompound(tank)) : FluidStack.EMPTY;
            if (tank < inputs.size()) inputs.set(tank, fluid);
            else outputs.set(tank - inputs.size(), fluid);
        }
    }

    static ListTag listIn(CompoundTag tag, String name) {
        return tag.getList(name, Tag.TAG_COMPOUND);
    }
}
