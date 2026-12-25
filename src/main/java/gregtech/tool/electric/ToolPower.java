package gregtech.tool.electric;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How much power an electric tool holds, which depends on the battery that was built in. It never comes out again.
 *
 * @param capacity in EU
 * @param voltage  the best size of a packet. Those from half to twice of that work as well
 */
public record ToolPower(long capacity, long voltage) {
    private static final long PACKETS_AT_ONCE = 64;
    private static final long TINY = 8;

    public static final Codec<ToolPower> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("capacity").forGetter(ToolPower::capacity),
            Codec.LONG.fieldOf("voltage").forGetter(ToolPower::voltage)
    ).apply(instance, ToolPower::new));
    public static final StreamCodec<ByteBuf, ToolPower> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ToolPower::capacity, ByteBufCodecs.VAR_LONG, ToolPower::voltage, ToolPower::new);

    boolean fits(long size) {
        return size >= (voltage <= TINY ? 1 : voltage / 2) && size <= 2 * voltage;
    }

    /** @return how many packets go in at once. The last one goes in whole, even if there is less room */
    long accepted(long stored, long size, long packets) {
        if (packets < 1 || stored >= capacity || !fits(size)) return 0;
        return Math.max(1, Math.min(Math.min(PACKETS_AT_ONCE, packets), (capacity - stored) / size));
    }
}
