package gregtech.machine.computer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import gregtech.item.UsbData;
import gregtech.registry.GTComputers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * What is on a USB hard drive, which has room for 16 sticks.
 *
 * @param files by their number from 0. Empty places are missing
 */
public record UsbDrive(Map<Integer, UsbData> files) {
    public static final int PLACES = 16;
    public static final UsbDrive EMPTY = new UsbDrive(Map.of());

    private static final Codec<Integer> PLACE = Codec.STRING.comapFlatMap(text -> {
        for (int place = 0; place < PLACES; place++) if (text.equals(Integer.toString(place))) return DataResult.success(place);
        return DataResult.error(() -> text + " is no place on a hard drive");
    }, place -> Integer.toString(place));

    public static final Codec<UsbDrive> CODEC = Codec.unboundedMap(PLACE, UsbData.CODEC).xmap(UsbDrive::new, UsbDrive::files);
    public static final StreamCodec<RegistryFriendlyByteBuf, UsbDrive> STREAM_CODEC =
            ByteBufCodecs.<RegistryFriendlyByteBuf, Integer, UsbData, Map<Integer, UsbData>>map(HashMap::new, ByteBufCodecs.VAR_INT, UsbData.STREAM_CODEC, PLACES)
                    .map(UsbDrive::new, UsbDrive::files);

    public UsbDrive {
        files = Map.copyOf(files);
    }

    public static UsbDrive of(ItemStack drive) {
        return drive.getOrDefault(GTComputers.USB_DRIVE, EMPTY);
    }

    /** @param data null to delete what is there */
    public UsbDrive with(int place, @Nullable UsbData data) {
        Map<Integer, UsbData> changed = new HashMap<>(files);
        if (data == null) changed.remove(place);
        else changed.put(place, data);
        return new UsbDrive(changed);
    }

    /** An empty drive is like a new one. */
    public void writeTo(ItemStack drive) {
        if (files.isEmpty()) drive.remove(GTComputers.USB_DRIVE);
        else drive.set(GTComputers.USB_DRIVE, this);
    }
}
