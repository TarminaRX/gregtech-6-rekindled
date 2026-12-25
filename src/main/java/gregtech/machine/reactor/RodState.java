package gregtech.machine.reactor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What tells a used rod from a new one.
 *
 * @param durability     what is left of a fuel rod, or how many neutrons a breeder rod still needs
 * @param moderation     see {@link Rod}
 * @param lastModeration the same for the second before
 */
public record RodState(long durability, int moderation, int lastModeration) {
    public static final Codec<RodState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("durability").forGetter(RodState::durability),
            Codec.INT.optionalFieldOf("moderation", 0).forGetter(RodState::moderation),
            Codec.INT.optionalFieldOf("last_moderation", 0).forGetter(RodState::lastModeration)).apply(instance, RodState::new));
    public static final StreamCodec<ByteBuf, RodState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, RodState::durability, ByteBufCodecs.VAR_INT, RodState::moderation,
            ByteBufCodecs.VAR_INT, RodState::lastModeration, RodState::new);

    /** What a new rod starts with. */
    public static RodState of(RodType type) {
        return new RodState(type.durability(), 0, 0);
    }

    public boolean isModerated() {
        return moderation != 0 || lastModeration != 0;
    }
}
