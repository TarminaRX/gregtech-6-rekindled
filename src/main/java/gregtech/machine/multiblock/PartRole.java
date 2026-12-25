package gregtech.machine.multiblock;

import java.util.EnumSet;
import java.util.Set;

/** What a part of a large machine lets through to it. The original calls this the mode of a part. */
public record PartRole(Set<Port> ports) {
    /** One kind of access, in one direction as seen from the machine. */
    public enum Port { ENERGY_IN, ENERGY_OUT, FLUID_IN, FLUID_OUT, ITEM_IN, ITEM_OUT, LOGISTICS, CRUCIBLE }

    public static final PartRole EVERYTHING = new PartRole(EnumSet.allOf(Port.class));
    public static final PartRole NOTHING = only();

    public PartRole {
        ports = Set.copyOf(ports);
    }

    public static PartRole only(Port... ports) {
        return new PartRole(Set.of(ports));
    }

    public static PartRole allBut(Port... ports) {
        Set<Port> rest = EnumSet.allOf(Port.class);
        rest.removeAll(Set.of(ports));
        return new PartRole(rest);
    }

    public boolean allows(Port port) {
        return ports.contains(port);
    }
}
