package gregtech.machine.electric;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What the lights of a long distance transformer show. */
public enum LongDistanceActivity implements StringRepresentable {
    /** They are off. */
    NONE,
    /** They blink. */
    SOMETIMES,
    /** They are on. */
    ALWAYS,
    /** The other end is there, but its chunk is not loaded. */
    UNLOADED;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
