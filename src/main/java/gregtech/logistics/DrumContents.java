package gregtech.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * Everything a logistics drum remembers when it is picked up.
 *
 * @param kind       a single unit of its fluid. It stays when the drum is emptied, and nothing else gets in then
 * @param amount     how much of it
 * @param autoOutput whether it fills the tanks above or below by itself
 */
public record DrumContents(SimpleFluidContent kind, int amount, boolean autoOutput) {
    public static final DrumContents EMPTY = new DrumContents(SimpleFluidContent.EMPTY, 0, false);

    public static final Codec<DrumContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SimpleFluidContent.CODEC.optionalFieldOf("fluid", SimpleFluidContent.EMPTY).forGetter(DrumContents::kind),
            Codec.INT.optionalFieldOf("amount", 0).forGetter(DrumContents::amount),
            Codec.BOOL.optionalFieldOf("auto_output", false).forGetter(DrumContents::autoOutput)
    ).apply(instance, DrumContents::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DrumContents> STREAM_CODEC = StreamCodec.composite(
            SimpleFluidContent.STREAM_CODEC, DrumContents::kind,
            ByteBufCodecs.VAR_INT, DrumContents::amount,
            ByteBufCodecs.BOOL, DrumContents::autoOutput,
            DrumContents::new);

    boolean hasFluid() {
        return amount > 0;
    }

    FluidStack fluid() {
        return hasFluid() ? kind.copy().copyWithAmount(amount) : FluidStack.EMPTY;
    }

    boolean allows(FluidStack fluid) {
        return !fluid.isEmpty() && (kind.isEmpty() || FluidStack.isSameFluidSameComponents(kind.copy(), fluid));
    }

    DrumContents withFluid(FluidStack fluid, int newAmount) {
        return new DrumContents(SimpleFluidContent.copyOf(fluid.copyWithAmount(1)), newAmount, autoOutput);
    }

    DrumContents withAmount(int newAmount) {
        return new DrumContents(kind, newAmount, autoOutput);
    }

    DrumContents withAutoOutput(boolean on) {
        return new DrumContents(kind, amount, on);
    }
}
