package gregtech.energy;

/** The kinds of energy that exist as blocks pass them on. More of the original's 20 types follow with their machines. */
public enum EnergyType {
    /** Heat, "HU". Burning boxes emit it upwards. */
    HEAT("HU", "ENERGY.HEAT"),
    /** Electricity, "EU". Packet size is voltage, packet count is amperage. */
    ELECTRICITY("EU", "ENERGY.ELECTRICITY"),
    /** Rotation, "RU". Packet size is speed; negative means counterclockwise. */
    ROTATION("RU", "ENERGY.KINETIC_ROTATION"),
    /** Piston strokes, "KU". Packet size is positive for a push and negative for a pull. */
    PISTON("KU", "ENERGY.KINETIC_PUSH"),
    /** Cold, "CU". Works like heat. */
    COLD("CU", "ENERGY.CRYO"),
    /** Light, "LU", which lasers and energium crystals use. */
    LIGHT("LU", "ENERGY.LIGHT"),
    /** Magnetism, "MU". The sign of its packet size tells one pole from the other. */
    MAGNETISM("MU", "ENERGY.MAGNETIC"),
    /** Time, "TU". Nothing gives it: baths and the like get one unit per tick by themselves. */
    TIME("TU", "ENERGY.TIME"),
    /** Quantum energy, "QU", which makes matter. Quantum energizers turn light into it. */
    QUANTUM("QU", "ENERGY.QUANTUM"),
    /** Redstone Flux, "RF", which is NeoForge's energy today. 4 of them are worth one of anything else. It has no packet size. */
    FLUX("RF", "ENERGY.REDSTONE_FLUX");

    private final String unit;
    private final String originalName;

    EnergyType(String unit, String originalName) {
        this.unit = unit;
        this.originalName = originalName;
    }

    /** The type with this name in the exported data, such as {@code ENERGY.HEAT}. */
    public static EnergyType ofOriginal(String originalName) {
        for (EnergyType type : values()) if (type.originalName.equals(originalName)) return type;
        throw new IllegalArgumentException("Unsupported energy type: " + originalName);
    }

    /** Whether a machine can use packets below its minimum size. Heat and flux simply add up; other energy is wasted. */
    public boolean addsUpFromSmallPackets() {
        return this == HEAT || this == COLD || this == FLUX;
    }

    /** Whether the sign of a packet means something, such as the direction in which something turns. */
    public boolean hasDirection() {
        return this == ELECTRICITY || this == ROTATION || this == PISTON || this == MAGNETISM;
    }

    /** Whether machines only finish at the end of a stroke, when a push is followed by a pull. */
    public boolean alternates() {
        return this == PISTON;
    }

    /** The abbreviation shown to players. */
    public String unit() {
        return unit;
    }
}
