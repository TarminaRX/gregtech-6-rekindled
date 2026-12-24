package gregtech.machine.basic;

import gregtech.machine.RelativeSide;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * Which sides of a machine do what.
 *
 * @param energy     sides that take in energy
 * @param inputs     sides that accept items
 * @param outputs    sides that items can be taken from
 * @param autoInput  side the machine pulls items from by itself, or null
 * @param autoOutput side the machine pushes items to by itself, or null
 * @param fluids     the same for fluids
 */
public record SideSettings(
        Set<RelativeSide> energy, Set<RelativeSide> inputs, Set<RelativeSide> outputs,
        @Nullable RelativeSide autoInput, @Nullable RelativeSide autoOutput, Fluids fluids) {

    /** Sides that accept fluids or give them away, and those where the machine does so by itself. */
    public record Fluids(Set<RelativeSide> inputs, Set<RelativeSide> outputs,
                         @Nullable RelativeSide autoInput, @Nullable RelativeSide autoOutput) {}

    static SideSettings read(CompoundTag parameters) {
        return new SideSettings(
                sides(parameters, "gt.energy.accepted.sides"),
                sides(parameters, "gt.invsidein"),
                sides(parameters, "gt.invsideout"),
                side(parameters, "gt.invsideautoin"),
                side(parameters, "gt.invsideautoout"),
                new Fluids(
                        sides(parameters, "gt.tanksidein"),
                        sides(parameters, "gt.tanksideout"),
                        side(parameters, "gt.tanksideautoin"),
                        side(parameters, "gt.tanksideautoout")));
    }

    /** Machines that do not list their sides can use all of them. */
    private static Set<RelativeSide> sides(CompoundTag parameters, String key) {
        return parameters.contains(key) ? RelativeSide.fromMask(parameters.getInt(key)) : Set.of(RelativeSide.values());
    }

    private static @Nullable RelativeSide side(CompoundTag parameters, String key) {
        return parameters.contains(key) ? RelativeSide.values()[parameters.getInt(key)] : null;
    }
}
