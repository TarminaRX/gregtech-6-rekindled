package gregtech.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.registry.GTDataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * What a scanner wrote on a USB stick or drive. New data replaces all of the old.
 *
 * @param tier    the USB standard that is needed to read it, such as 3 for USB 3.0
 * @param kind    who can use it. One of the constants here
 * @param content depends on the kind. It must not be changed, because items share it
 */
public record UsbData(int tier, String kind, CompoundTag content) {
    /** The name of a material under {@code material}. From molecular scanners, for replicators and printers. */
    public static final String MATERIAL = "material";
    /** A crafting grid. From visual scanners, for autocrafters and printers. */
    public static final String BLUEPRINT = "blueprint";
    /** How a block looks. */
    public static final String CANVAS = "canvas";
    /** The text of a book. */
    public static final String BOOK = "book";
    /** A map. */
    public static final String MAP = "map";

    public static final Codec<UsbData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("tier").forGetter(UsbData::tier),
            Codec.STRING.fieldOf("kind").forGetter(UsbData::kind),
            CompoundTag.CODEC.fieldOf("content").forGetter(UsbData::content)).apply(instance, UsbData::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, UsbData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UsbData::tier, ByteBufCodecs.STRING_UTF8, UsbData::kind, ByteBufCodecs.TRUSTED_COMPOUND_TAG, UsbData::content, UsbData::new);

    public static Optional<UsbData> of(ItemStack stack) {
        return Optional.ofNullable(stack.get(GTDataComponents.USB_DATA.get()));
    }

    /** The content if it is of this kind. */
    public static Optional<CompoundTag> of(ItemStack stack, String kind) {
        return of(stack).filter(data -> data.kind.equals(kind)).map(UsbData::content);
    }

    /** A copy of the stick with this on it. */
    public ItemStack writeTo(ItemStack stick) {
        ItemStack written = stick.copy();
        written.set(GTDataComponents.USB_DATA.get(), this);
        return written;
    }
}
