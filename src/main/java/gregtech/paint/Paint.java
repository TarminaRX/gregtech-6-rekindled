package gregtech.paint;

import com.mojang.serialization.Codec;
import gregtech.block.building.BuildingKind;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

/**
 * The colour that somebody gave to a block or its item.
 *
 * <p>Foam around a pipe counts as paint as well, so a pipe in foam has a colour without having this.
 *
 * @param color  as RGB
 * @param isBare whether it is foam that has lost its colour. It looks like the material below it then, and does not mix
 */
public record Paint(int color, boolean isBare) {
    private static final int RGB = 0xFFFFFF;
    private static final int BARE = 1 << 24;

    public static final Codec<Paint> CODEC = Codec.INT.xmap(Paint::unpack, Paint::pack);
    public static final StreamCodec<ByteBuf, Paint> STREAM_CODEC = ByteBufCodecs.INT.map(Paint::unpack, Paint::pack);

    private static Paint unpack(int number) {
        return new Paint(number & RGB, (number & BARE) != 0);
    }

    private int pack() {
        return isBare ? color | BARE : color;
    }

    /**
     * Another coat of paint. The first one hides what is below, and every other one mixes with it in equal parts.
     *
     * @param before what the block looks like now
     * @return null if that changes nothing
     */
    static @Nullable Paint coat(Look before, DyeColor dye) {
        int fresh = BuildingKind.rgb(dye);
        int color = before.isPainted ? mix(fresh, before.color) : fresh;
        return color == before.color ? null : new Paint(color, false);
    }

    /** Rounds down each of the three parts. */
    static int mix(int one, int other) {
        return (one & other) + ((one ^ other) >> 1 & 0x7F7F7F);
    }

    /**
     * @param color     as RGB
     * @param isPainted whether that is paint or foam, and not the colour it always has
     */
    record Look(int color, boolean isPainted) {}
}
