package gregtech.machine.button;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What an advanced button is set to. It keeps that as an item.
 *
 * @param isInverted     whether it gives its signal while nobody presses it
 * @param glowsUnpressed whether it glows while it gives no signal
 * @param isLamp         whether it only shows if it gets a signal, and nobody can press it
 * @param length         how many ticks it stays pressed, or 0 for a switch
 * @param strength       of its signal, from 1 to 15
 * @param design         the index of a {@link ButtonDesign}
 */
public record ButtonSettings(boolean isInverted, boolean glowsUnpressed, boolean isLamp, long length, int strength, int design) {
    public static final int STRONGEST = 15;
    public static final long USUAL_LENGTH = 20;
    public static final ButtonSettings DEFAULT = new ButtonSettings(false, false, false, USUAL_LENGTH, STRONGEST, 0);

    private static final int INVERTED = 1;
    private static final int GLOWS_UNPRESSED = 2;
    private static final int LAMP = 4;

    public static final Codec<ButtonSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("inverted").forGetter(ButtonSettings::isInverted), Codec.BOOL.fieldOf("glows_unpressed").forGetter(ButtonSettings::glowsUnpressed),
            Codec.BOOL.fieldOf("lamp").forGetter(ButtonSettings::isLamp), Codec.LONG.fieldOf("length").forGetter(ButtonSettings::length),
            Codec.intRange(1, STRONGEST).fieldOf("strength").forGetter(ButtonSettings::strength),
            Codec.intRange(0, ButtonDesign.count() - 1).fieldOf("design").forGetter(ButtonSettings::design)).apply(instance, ButtonSettings::new));
    public static final StreamCodec<ByteBuf, ButtonSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ButtonSettings::flags, ByteBufCodecs.VAR_LONG, ButtonSettings::length, ByteBufCodecs.VAR_INT, ButtonSettings::strength,
            ByteBufCodecs.VAR_INT, ButtonSettings::design, (flags, length, strength, design) ->
                    new ButtonSettings((flags & INVERTED) != 0, (flags & GLOWS_UNPRESSED) != 0, (flags & LAMP) != 0, length, strength, design));

    private int flags() {
        return (isInverted ? INVERTED : 0) | (glowsUnpressed ? GLOWS_UNPRESSED : 0) | (isLamp ? LAMP : 0);
    }

    public boolean isSwitch() {
        return length <= 0;
    }

    ButtonSettings withDesign(ButtonDesign newDesign) {
        return new ButtonSettings(isInverted, glowsUnpressed, isLamp, length, strength, newDesign.index());
    }

    ButtonSettings longer(int ticks) {
        return new ButtonSettings(isInverted, glowsUnpressed, isLamp, length + ticks, strength, design);
    }

    ButtonSettings stronger() {
        return new ButtonSettings(isInverted, glowsUnpressed, isLamp, length, strength % STRONGEST + 1, design);
    }

    ButtonSettings weaker() {
        return new ButtonSettings(isInverted, glowsUnpressed, isLamp, length, strength > 1 ? strength - 1 : STRONGEST, design);
    }

    ButtonSettings inverted() {
        return new ButtonSettings(!isInverted, glowsUnpressed, isLamp, length, strength, design);
    }

    ButtonSettings withOtherGlow() {
        return new ButtonSettings(isInverted, !glowsUnpressed, isLamp, length, strength, design);
    }

    /** From a button to a switch or lamp and back. After a lamp comes a switch. */
    ButtonSettings nextMode(boolean isSneaking) {
        if (isLamp) return new ButtonSettings(isInverted, glowsUnpressed, false, length, strength, design);
        if (!isSwitch()) return new ButtonSettings(isInverted, glowsUnpressed, isSneaking, 0, strength, design);
        return new ButtonSettings(isInverted, glowsUnpressed, false, isSneaking ? USUAL_LENGTH : 1, strength, design);
    }
}
