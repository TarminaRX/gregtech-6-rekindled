package gregtech.energy;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** With the original's default settings, too much energy is wasted with a noise but destroys nothing. */
public final class OverchargeSounds {
    private OverchargeSounds() {}

    /** Something breaks if it moves, and explodes if not. */
    public static SoundEvent of(EnergyType type) {
        return switch (type) {
            case ROTATION, PISTON -> SoundEvents.ITEM_BREAK;
            case HEAT, ELECTRICITY, COLD, LIGHT, MAGNETISM, TIME, QUANTUM, FLUX -> SoundEvents.GENERIC_EXPLODE.value();
        };
    }
}
