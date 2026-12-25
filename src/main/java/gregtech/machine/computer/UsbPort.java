package gregtech.machine.computer;

import gregtech.item.UsbData;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/** A block that machines next to it can read data from, through a USB cable in the slot for a stick. */
public interface UsbPort {
    /**
     * @param tier the USB standard of the machine that reads
     * @return null if there is nothing that it understands
     */
    @Nullable UsbData readUsb(Direction side, int tier);

    /**
     * @param tier the USB standard that the medium in there has to have
     * @param data null to delete what is there
     * @return whether there was something to write on
     */
    boolean writeUsb(Direction side, int tier, @Nullable UsbData data);
}
