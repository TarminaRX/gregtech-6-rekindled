package gregtech.machine.electric;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What the lights of transformers and battery boxes show. */
public enum Activity implements StringRepresentable {
    /** They are off. */
    NONE,
    /** They blink. */
    SOMETIMES,
    /** They are on. */
    ALWAYS;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
