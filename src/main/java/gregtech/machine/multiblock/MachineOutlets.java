package gregtech.machine.multiblock;

import gregtech.machine.basic.Outlet;
import gregtech.registry.GTFluids;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Where a large machine puts its results by itself. Whether it does that at all is part of the exported data.
 *
 * @param items  places for items. Only the first one counts, and none means that somebody has to fetch them
 * @param fluids places for fluids. The first one with a tank that takes the fluid gets it
 */
public record MachineOutlets(List<Opening> items, FluidOpenings fluids) {
    /** Seen like a {@link Structure}, and {@code backwards} says whether it leads to the back or down. */
    public record Opening(int right, int up, int back, boolean backwards) {
        Outlet of(LargeMachineBlockEntity machine) {
            Direction direction = backwards ? machine.front().getOpposite() : Direction.DOWN;
            return new Outlet(machine.formation().at(right, up, back), direction);
        }
    }

    @FunctionalInterface
    public interface FluidOpenings {
        List<Opening> of(FluidStack fluid);
    }

    /** Below the main block, which is what almost all of them do. */
    public static final MachineOutlets BELOW_MAIN = below(List.of(new Opening(0, 0, 0, false)));

    /** The first tank below a coke oven gets its creosote. It takes no part in what happens to the items. */
    public static final MachineOutlets BELOW_COKE_OVEN = new MachineOutlets(List.of(), below(
            IntStream.rangeClosed(0, 2).boxed().flatMap(row -> IntStream.rangeClosed(-1, 1).mapToObj(column ->
                    new Opening(column, -1, row, false))).toList()).fluids);

    /** The heights of the holes in a distillation tower, by the original names of the fluids. Items leave at the bottom. */
    public static final MachineOutlets DISTILLATION_TOWER = tower(Map.ofEntries(
            Map.entry("propane", 7), Map.entry("methane", 7), Map.entry("butane", 6),
            Map.entry("petrol", 5), Map.entry("gasoline", 5), Map.entry("bioethanol", 5),
            Map.entry("kerosene", 4), Map.entry("kerosine", 4), Map.entry("glycerol", 4),
            Map.entry("diesel", 3), Map.entry("biodiesel", 3),
            Map.entry("fuel", 2), Map.entry("fueloil", 2), Map.entry("biofuel", 2)));
    public static final MachineOutlets CRYO_DISTILLATION_TOWER = tower(Map.of("helium", 7, "neon", 6, "nitrogen", 5,
            "oxygen", 4, "argon", 3, "carbondioxide", 2, "sulfurdioxide", 2));

    private static MachineOutlets below(List<Opening> openings) {
        return new MachineOutlets(openings, fluid -> openings);
    }

    /** One that puts everything out at its back. */
    public static MachineOutlets behind(int back, int itemHeight, int fluidHeight) {
        List<Opening> fluids = List.of(new Opening(0, fluidHeight, back, true));
        return new MachineOutlets(List.of(new Opening(0, itemHeight, back, true)), fluid -> fluids);
    }

    private static MachineOutlets tower(Map<String, Integer> heights) {
        return new MachineOutlets(List.of(new Opening(0, 0, 2, true)), fluid -> {
            String name = GTFluids.definitionOf(fluid.getFluid()).map(definition -> definition.name()).orElse("");
            return List.of(new Opening(0, heights.getOrDefault(name, 1), 2, true));
        });
    }

    @Nullable Outlet itemOutlet(LargeMachineBlockEntity machine) {
        return items.isEmpty() ? null : items.getFirst().of(machine);
    }
}
