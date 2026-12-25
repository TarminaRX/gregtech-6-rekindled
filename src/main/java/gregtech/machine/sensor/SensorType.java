package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;

import java.util.function.Function;

/** All sensors of the original: what they measure, and the symbol of its unit. */
public enum SensorType {
    THERMOMETER("Thermometer", "thermometer", "kelvin", 0xFF0000, HeatReadings::temperature),
    GIBBLOMETER("Gibblometer", "gibblometer", "gibbl", 0xFFFF00, target -> HeatReadings.pressure(target, 1_000)),
    LUMINOMETER("Luminometer", "luminometer", "lumin", 0xFFFF80, WorldReadings::light),
    CHRONOMETER("Chronometer", "chronometer", "clock", 0x00FF00, WorldReadings::timeOfDay),
    ITEMOMETER("Itemometer", "itemometer", "", 0xFFFFFF, ContentReadings::items),
    STACKOMETER("Stackometer", "stackometer", "", 0xFFFFFF, ContentReadings::stacks),
    FLUIDOMETER("Fluidometer", "fluidometer", "liter", 0x0000FF, target -> ContentReadings.fluids(target, 1)),
    BUCKETOMETER("Bucketometer", "bucketometer", "cubicmeter", 0x0000FF, target -> ContentReadings.fluids(target, 1_000)),
    /** In grams. */
    LIGHT_WEIGHTOMETER("WeightometerLight", "light_weightometer", "gramm", 0xC0C0C0, target -> ContentReadings.weight(target, kilograms -> kilograms * 1_000)),
    MEDIUM_WEIGHTOMETER("WeightometerMedium", "medium_weightometer", "kilogramm", 0xC0C0C0, target -> ContentReadings.weight(target, kilograms -> kilograms)),
    HEAVY_WEIGHTOMETER("WeightometerHeavy", "heavy_weightometer", "ton", 0xC0C0C0, target -> ContentReadings.weight(target, kilograms -> kilograms / 1_000)),
    SUPER_HEAVY_WEIGHTOMETER("WeightometerSuperHeavy", "super_heavy_weightometer", "kiloton", 0xC0C0C0, target -> ContentReadings.weight(target, kilograms -> kilograms / 1_000_000)),
    ELECTROMETER("Electrometer", "electrometer", "eu", 0xFF0000, PowerReadings::electricity),
    /** In hundredths of a tick per second. */
    TPS_METER("TPSmeter", "tps_meter", "clock", 0xFF0000, WorldReadings::ticksPerSecond) {
        @Override
        int ticksBetweenReadings() {
            return WorldReadings.TICKS_PER_SECOND;
        }
    },
    PLAYER_COUNTER("PlayerCounter", "player_counter", "greg", 0x8080FF, WorldReadings::players),
    PROGRESSMETER("Progressmeter", "progressmeter", "scale", 0x8080FF, ProgressReadings::progress),
    TACHOMETER("Tachometer", "tachometer", "ru", 0x00FF00, PowerReadings::rotation),
    /** Read by {@link gregtech.machine.reactor.GeigerSensorBlockEntity}, since only reactors know their neutrons. */
    GEIGER_COUNTER("GeigerCounter", "geiger_counter", "neutron", 0x00FF00, target -> SensorTarget.NOTHING),
    LASEROMETER("Laserometer", "laserometer", "lu", 0xFFFF00, PowerReadings::light),
    KILO_BUCKETOMETER("KiloBucketometer", "kilo_bucketometer", "cubicdecameter", 0x0000FF, target -> ContentReadings.fluids(target, 1_000_000)),
    KILO_GIBBLOMETER("KiloGibblometer", "kilo_gibblometer", "gibbl", 0xFFFF00, target -> HeatReadings.pressure(target, 1_000_000));

    private final MachineDefinition definition;
    private final String path;
    private final String symbol;
    private final int symbolColor;
    private final Function<SensorTarget, Gauge> reading;

    /** @param originalName the end of the name of its class in the original */
    SensorType(String originalName, String path, String symbol, int symbolColor, Function<SensorTarget, Gauge> reading) {
        this.definition = MachineDefinitions.ofClass("MultiTileEntity" + originalName, machine -> true).getFirst();
        this.path = path;
        this.symbol = symbol;
        this.symbolColor = symbolColor;
        this.reading = reading;
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** The end of its identifier, which is in saved worlds. Its pictures and texts have the same name. */
    public String path() {
        return path;
    }

    /** The picture of its unit, or an empty text if it just counts. */
    public String symbol() {
        return symbol;
    }

    /** As RGB. */
    public int symbolColor() {
        return symbolColor;
    }

    int ticksBetweenReadings() {
        return 1;
    }

    final Gauge read(SensorTarget target) {
        return reading.apply(target);
    }
}
