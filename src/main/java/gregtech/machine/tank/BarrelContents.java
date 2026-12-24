package gregtech.machine.tank;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * Everything a barrel remembers when it is picked up.
 *
 * @param fluid        the kind of fluid
 * @param amount       how much of it, which can be more than fits into a stack
 * @param autoOutput   whether it fills the tanks above or below by itself
 * @param sealed       whether it is closed, so that its contents can ferment
 * @param sealedTicks  for how long they have been fermenting
 */
public record BarrelContents(SimpleFluidContent fluid, long amount, boolean autoOutput, boolean sealed, long sealedTicks) {
    public static final BarrelContents EMPTY = new BarrelContents(SimpleFluidContent.EMPTY, 0, false, false, 0);

    public static final Codec<BarrelContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SimpleFluidContent.CODEC.optionalFieldOf("fluid", SimpleFluidContent.EMPTY).forGetter(BarrelContents::fluid),
            Codec.LONG.optionalFieldOf("amount", 0L).forGetter(BarrelContents::amount),
            Codec.BOOL.optionalFieldOf("auto_output", false).forGetter(BarrelContents::autoOutput),
            Codec.BOOL.optionalFieldOf("sealed", false).forGetter(BarrelContents::sealed),
            Codec.LONG.optionalFieldOf("sealed_ticks", 0L).forGetter(BarrelContents::sealedTicks)
    ).apply(instance, BarrelContents::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BarrelContents> STREAM_CODEC = StreamCodec.composite(
            SimpleFluidContent.STREAM_CODEC, BarrelContents::fluid,
            ByteBufCodecs.VAR_LONG, BarrelContents::amount,
            ByteBufCodecs.BOOL, BarrelContents::autoOutput,
            ByteBufCodecs.BOOL, BarrelContents::sealed,
            ByteBufCodecs.VAR_LONG, BarrelContents::sealedTicks,
            BarrelContents::new);

    public boolean hasFluid() {
        return amount > 0 && !fluid.isEmpty();
    }

    /** Equal contents have to be equal records, so the fluid is always stored as a single unit. */
    static BarrelContents of(LargeTank tank, boolean autoOutput, boolean sealed, long sealedTicks) {
        SimpleFluidContent fluid = tank.isEmpty() ? SimpleFluidContent.EMPTY
                : SimpleFluidContent.copyOf(tank.contents().copyWithAmount(1));
        return new BarrelContents(fluid, tank.amount(), autoOutput, sealed, sealedTicks);
    }

    void putInto(LargeTank tank) {
        tank.set(hasFluid() ? fluid.copy() : FluidStack.EMPTY, amount);
    }
}
