package gregtech.machine.extender;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

/**
 * What a filter with slots is set to.
 *
 * @param samples  pictures of what it is for, in their slots. Fluids are {@link gregtech.item.FluidDisplayItem}s
 * @param inverted whether it lets everything else through instead
 */
public record ItemFilterSettings(ItemContainerContents samples, boolean inverted) {
    public static final int SLOTS = 54;
    public static final ItemFilterSettings EMPTY = new ItemFilterSettings(ItemContainerContents.EMPTY, false);

    public static final Codec<ItemFilterSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemContainerContents.CODEC.optionalFieldOf("samples", ItemContainerContents.EMPTY).forGetter(ItemFilterSettings::samples),
            Codec.BOOL.optionalFieldOf("inverted", false).forGetter(ItemFilterSettings::inverted)
    ).apply(instance, ItemFilterSettings::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ItemFilterSettings> STREAM_CODEC = StreamCodec.composite(
            ItemContainerContents.STREAM_CODEC, ItemFilterSettings::samples,
            ByteBufCodecs.BOOL, ItemFilterSettings::inverted,
            ItemFilterSettings::new);

    List<ItemStack> slots() {
        NonNullList<ItemStack> slots = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        samples.copyInto(slots);
        return slots;
    }

    ItemFilterSettings withSlots(List<ItemStack> slots) {
        return new ItemFilterSettings(ItemContainerContents.fromItems(slots), inverted);
    }
}
