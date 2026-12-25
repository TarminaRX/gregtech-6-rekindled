package gregtech.machine.storage.mass;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What is in a mass storage and how it is set up. Numbers are far beyond a stack, so they are kept next to the item.
 *
 * @param kind         one of the stored items. It can be there without any left, and then nothing else gets in
 * @param partialUnits material that is not enough for one more item
 * @param settings     the original's four switches, see the constants
 */
public record MassStorageContents(ItemStack kind, int amount, long partialUnits, int settings) {
    public static final int FILLS_BELOW = 1;
    public static final int FORGETS_KIND = 2;
    public static final int EMITS_OVERFLOW = 4;
    public static final int TAPED = 8;

    public static final MassStorageContents EMPTY = new MassStorageContents(ItemStack.EMPTY, 0, 0, 0);

    public static final Codec<MassStorageContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("kind", ItemStack.EMPTY).forGetter(MassStorageContents::kind),
            Codec.INT.optionalFieldOf("amount", 0).forGetter(MassStorageContents::amount),
            Codec.LONG.optionalFieldOf("partial_units", 0L).forGetter(MassStorageContents::partialUnits),
            Codec.INT.optionalFieldOf("settings", 0).forGetter(MassStorageContents::settings)
    ).apply(instance, MassStorageContents::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MassStorageContents> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, MassStorageContents::kind,
            ByteBufCodecs.VAR_INT, MassStorageContents::amount,
            ByteBufCodecs.VAR_LONG, MassStorageContents::partialUnits,
            ByteBufCodecs.VAR_INT, MassStorageContents::settings,
            MassStorageContents::new);

    public boolean hasKind() {
        return !kind.isEmpty();
    }

    public boolean has(int setting) {
        return (settings & setting) != 0;
    }

    /** Item stacks do not compare themselves. */
    @Override
    public boolean equals(Object other) {
        return other instanceof MassStorageContents contents && ItemStack.matches(kind, contents.kind) && amount == contents.amount
                && partialUnits == contents.partialUnits && settings == contents.settings;
    }

    @Override
    public int hashCode() {
        return 31 * (31 * (31 * ItemStack.hashItemAndComponents(kind) + amount) + Long.hashCode(partialUnits)) + settings;
    }
}
