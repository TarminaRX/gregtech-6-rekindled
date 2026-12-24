package gregtech.machine.rotation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What is built into a gearbox, and stays there when it is picked up.
 *
 * @param gears the sides that have one, as bits
 * @param axle  see {@link GearboxProcess#axle}
 */
public record GearSet(int gears, int axle) {
    public static final GearSet EMPTY = new GearSet(0, GearboxProcess.NO_AXLE);
    public static final Codec<GearSet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, (1 << GearboxProcess.SIDES) - 1).fieldOf("gears").forGetter(GearSet::gears),
            Codec.intRange(GearboxProcess.NO_AXLE, GearboxProcess.SIDES / 2 - 1).fieldOf("axle").forGetter(GearSet::axle))
            .apply(instance, GearSet::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, GearSet> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GearSet::gears, ByteBufCodecs.VAR_INT, GearSet::axle, GearSet::new);

    /** Whether the gears can turn together. */
    public boolean fits() {
        return GearboxProcess.fits(gears, axle);
    }

    public boolean hasGear(Direction side) {
        return (gears & 1 << side.ordinal()) != 0;
    }

    public boolean hasAxle(Direction side) {
        return axle == side.ordinal() >> 1;
    }
}
