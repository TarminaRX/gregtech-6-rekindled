package gregtech.energy;

/** The kinds of energy that exist as blocks pass them on. More of the original's 20 types follow with their machines. */
public enum EnergyType {
    /** Heat, "HU". Burning boxes emit it upwards. */
    HEAT("HU"),
    /** Electricity, "EU". Packet size is voltage, packet count is amperage. */
    ELECTRICITY("EU"),
    /** Rotation, "RU". Packet size is speed; negative means counterclockwise. */
    ROTATION("RU"),
    /** Piston strokes, "KU". Packet size is positive for a push and negative for a pull. */
    PISTON("KU");

    private final String unit;

    EnergyType(String unit) {
        this.unit = unit;
    }

    /** Whether a machine can use packets below its minimum size. Heat simply adds up; other energy is wasted. */
    public boolean addsUpFromSmallPackets() {
        return this == HEAT;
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
