package gregtech.machine.hopper;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a screwdriver and a monkey wrench have set. A hopper keeps it as an item.
 *
 * @param amount of a hopper: how many items it moves at once, or 0 for whatever there is. Of a queue hopper: how many fit
 *               into a slot
 * @param exact  whether a hopper only moves that amount once instead of as often as it can
 */
public record HopperSetting(int amount, boolean exact) {
    static final int FULL_STACK = 64;

    public static final Codec<HopperSetting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, FULL_STACK).fieldOf("amount").forGetter(HopperSetting::amount),
            Codec.BOOL.optionalFieldOf("exact", false).forGetter(HopperSetting::exact)
    ).apply(instance, HopperSetting::new));
    public static final StreamCodec<ByteBuf, HopperSetting> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HopperSetting::amount, ByteBufCodecs.BOOL, HopperSetting::exact, HopperSetting::new);

    HopperSetting withAmount(int amount) {
        return new HopperSetting(amount, exact);
    }

    /** How many items a hopper with this setting keeps in a slot: as many portions as fit into a stack. */
    int slotLimit() {
        return amount <= 0 ? FULL_STACK : amount * Math.max(1, FULL_STACK / amount);
    }
}
