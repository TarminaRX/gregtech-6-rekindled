package gregtech.cover;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.sounds.SoundEvent;
import org.jetbrains.annotations.Nullable;

/** Lets covers from other packages change what a {@link CoverSide} remembers. */
public final class CoverSettings {
    private CoverSettings() {}

    public static void setValue(CoverSide side, int value) {
        side.setValue(value);
    }

    /** Clients hear of it, because the design is drawn. */
    public static void setDesign(CoverSide side, int design) {
        side.setDesign(design);
    }

    /** Changes a setting that stays on the item. Null takes it away. */
    public static <T> void setOnItem(CoverSide side, DataComponentType<T> setting, @Nullable T value) {
        if (value == null) side.stack().remove(setting);
        else side.stack().set(setting, value);
        side.covers().save();
        side.covers().sync();
    }

    public static void play(CoverSide side, SoundEvent sound) {
        side.play(sound);
    }

    /** A strong signal also reaches what is behind the block in front. */
    public static void updateNeighbours(CoverSide side) {
        side.level().updateNeighborsAt(side.pos(), side.host().getBlockState().getBlock());
        side.level().updateNeighborsAt(side.front(), side.host().getBlockState().getBlock());
    }
}
