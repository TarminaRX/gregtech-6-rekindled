package gregtech.registry;

import gregtech.registry.GTTechnology.Entry;

import java.util.List;
import java.util.stream.Stream;

/** Tubes that a canning machine fills with gas. The numbers start at 11000. The cells of batteries follow them. */
final class LaserEmitters {
    private static final String SCIENCE = "Purpose: Science";
    private static final String WEAK_OPTICS = "Purpose: Weak Optical Appliances";

    private static final List<Entry> TUBES = List.of(
            item(11000, "laser_emitter/empty", "Empty Gas Laser Emitter", "For Electric Lasers"),
            item(11001, "laser_emitter/helium", "Helium Laser Emitter", WEAK_OPTICS),
            item(11002, "laser_emitter/neon", "Neon Laser Emitter", WEAK_OPTICS),
            item(11003, "laser_emitter/argon", "Argon Laser Emitter", "Purpose: Strong Optical Appliances"),
            item(11004, "laser_emitter/krypton", "Krypton Laser Emitter", SCIENCE),
            item(11005, "laser_emitter/xenon", "Xenon Laser Emitter", SCIENCE),
            item(11006, "laser_emitter/helium_neon", "Helium-Neon Laser Emitter", WEAK_OPTICS),
            item(11007, "laser_emitter/carbon_monoxide", "Carbon Monoxide Laser Emitter", "Purpose: Weak Material Processing"),
            item(11008, "laser_emitter/carbon_dioxide", "Carbon Dioxide Laser Emitter", "Purpose: Strong Material Processing"));
    static final List<Entry> ENTRIES = Stream.of(TUBES, BatteryParts.ENTRIES).flatMap(List::stream).toList();

    private LaserEmitters() {}

    private static Entry item(int id, String path, String name, String tooltip) {
        return new Entry(id, path, name, tooltip, false);
    }
}
