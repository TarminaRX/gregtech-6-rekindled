package gregtech.machine.reactor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.machine.reactor.SensorProcess.Mode;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a sensor is set to. It keeps that as an item.
 *
 * @param number the number that it compares with
 * @param values over how many values it takes the average
 */
public record SensorSettings(Mode mode, boolean hexadecimal, int number, int values) {
    public static final SensorSettings DEFAULT = new SensorSettings(Mode.DISPLAY, false, 0, 1);

    private static final Codec<Mode> MODE_CODEC = Codec.intRange(0, Mode.values().length - 1).xmap(index -> Mode.values()[index], Mode::ordinal);

    public static final Codec<SensorSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MODE_CODEC.fieldOf("mode").forGetter(SensorSettings::mode), Codec.BOOL.fieldOf("hexadecimal").forGetter(SensorSettings::hexadecimal),
            Codec.INT.fieldOf("number").forGetter(SensorSettings::number), Codec.INT.fieldOf("values").forGetter(SensorSettings::values))
            .apply(instance, SensorSettings::new));
    public static final StreamCodec<ByteBuf, SensorSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> Mode.values()[index], Mode::ordinal), SensorSettings::mode, ByteBufCodecs.BOOL, SensorSettings::hexadecimal,
            ByteBufCodecs.VAR_INT, SensorSettings::number, ByteBufCodecs.VAR_INT, SensorSettings::values, SensorSettings::new);
}
