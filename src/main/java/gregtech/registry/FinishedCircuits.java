package gregtech.registry;

import gregtech.registry.GTTechnology.Entry;

import java.util.List;

import static gregtech.registry.GTTechnology.item;

/**
 * Soldered circuits and what stores data. The numbers start at 30301 and 32001.
 *
 * <p>The boards and circuits for BuildCraft, 30280 to 30287 and 30380 to 30387, are missing on purpose: without that mod
 * nothing makes the boards.
 */
final class FinishedCircuits {
    private static final String STICK = "Stores Data";
    private static final String CABLE = "Replaces USB Sticks when connected to USB Ports";
    private static final String DRIVE = "Stores up to 16 Files at once";

    static final List<Entry> ENTRIES = List.of(
            item(30301, "circuit/basic", "Circuit T1 (Basic)", "Computes simple Data very slowly"),
            item(30302, "circuit/good", "Circuit T2 (Good)", "Computes simple Data slowly"),
            item(30303, "circuit/advanced", "Circuit T3 (Advanced)", "Computes simple Data with average speed"),
            item(30304, "circuit/elite", "Circuit T4 (Elite)", "Computes simple Data with improved speed"),
            item(30305, "circuit/master", "Circuit T5 (Master)", "Computes simple Data efficiently"),
            item(30306, "circuit/ultimate", "Circuit T6 (Ultimate)", "Computes simple Data very efficiently"),
            item(30311, "circuit/magic", "Circuit (Magic)", "Computes simple Data magically"),
            item(30313, "circuit/enderium", "Circuit (Enderium)", "Computes simple Data somewhere else"),
            item(30315, "circuit/signalum", "Circuit (Signalum)", "Computes simple Logic"),
            item(32001, "usb_stick/1", "USB 1.0 Stick", STICK),
            item(32002, "usb_stick/2", "USB 2.0 Stick", STICK),
            item(32003, "usb_stick/3", "USB 3.0 Stick", STICK),
            item(32004, "usb_stick/4", "USB 4.0 Stick", STICK),
            item(32011, "usb_cable/1", "USB 1.0 Cable", CABLE),
            item(32012, "usb_cable/2", "USB 2.0 Cable", CABLE),
            item(32013, "usb_cable/3", "USB 3.0 Cable", CABLE),
            item(32014, "usb_cable/4", "USB 4.0 Cable", CABLE),
            item(32021, "usb_hard_drive/1", "USB 1.0 HDD", DRIVE),
            item(32022, "usb_hard_drive/2", "USB 2.0 HDD", DRIVE),
            item(32023, "usb_hard_drive/3", "USB 3.0 HDD", DRIVE),
            item(32024, "usb_hard_drive/4", "USB 4.0 HDD", DRIVE));

    private FinishedCircuits() {}
}
