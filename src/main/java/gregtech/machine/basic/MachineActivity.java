package gregtech.machine.basic;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What a machine looks like from the outside. */
public enum MachineActivity implements StringRepresentable {
    /** Without energy. */
    INACTIVE,
    /** Has energy, but nothing to do. */
    RUNNING,
    /** Working on a recipe. */
    ACTIVE;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
