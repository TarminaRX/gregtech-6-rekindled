package gregtech.machine.electric;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The machines that turn electricity or flux into something else or the other way round, and the one that turns light into
 * quantum energy, each with the class that ran it in the original. What kinds of energy they work with comes from the exported data.
 *
 * @see ElectricEngineBlock electric engines, which work differently
 */
public enum ConverterKind {
    DYNAMO("MultiTileEntityDynamoElectric", "dynamo", Sides.BACK, Sides.FRONT),
    MOTOR("MultiTileEntityMotorElectric", "motor", Sides.ANY_BUT_FRONT, Sides.FRONT),
    HEATER("MultiTileEntityHeaterElectric", "heater", Sides.ANY_BUT_FRONT, Sides.FRONT),
    /** Gives cold in front and heat behind. */
    COOLER("MultiTileEntityCoolerElectric", "cooler", Sides.ANY_BUT_FRONT_AND_BACK, Sides.FRONT, Sides.BACK),
    /** Has one pole in front and the other one behind. */
    MAGNET("MultiTileEntityMagnetElectric", "magnet", Sides.ANY_BUT_FRONT_AND_BACK, Sides.FRONT, Sides.BACK),
    LASER("MultiTileEntityLaserElectric", "laser", Sides.ANY_BUT_FRONT, Sides.FRONT),
    /** Stands in the beam of a laser. */
    QUANTUM_ENERGIZER("MultiTileEntityQuantumEnergizerLaser", "quantum_energizer", Sides.BACK, Sides.FRONT),
    /** Makes four small packets out of a big one, or the other way round once it is reversed. */
    TRANSFORMER("MultiTileEntityTransformerElectric", "transformer", Sides.FRONT, Sides.ANY_BUT_FRONT),
    /** Turns the light of a laser back into electricity. */
    LASER_ABSORBER("MultiTileEntityLaserAbsorberElectric", "laser_absorber", Sides.BACK, Sides.FRONT),

    // These take or give Redstone Flux instead of electricity.
    FLUX_DYNAMO("MultiTileEntityDynamoFlux", "flux_dynamo", Sides.BACK, Sides.FRONT),
    FLUX_MOTOR("MultiTileEntityMotorFlux", "flux_motor", Sides.ANY_BUT_FRONT, Sides.FRONT),
    FLUX_HEATER("MultiTileEntityHeaterFlux", "flux_heater", Sides.ANY_BUT_FRONT, Sides.FRONT),
    FLUX_COOLER("MultiTileEntityCoolerFlux", "flux_cooler", Sides.ANY_BUT_FRONT_AND_BACK, Sides.FRONT, Sides.BACK),
    FLUX_MAGNET("MultiTileEntityMagnetFlux", "flux_magnet", Sides.ANY_BUT_FRONT_AND_BACK, Sides.FRONT, Sides.BACK),
    FLUX_LASER("MultiTileEntityLaserFlux", "flux_laser", Sides.ANY_BUT_FRONT, Sides.FRONT);

    /** Those that {@link gregtech.registry.GTElectric} registers. The others are in {@link gregtech.registry.GTFluxMachines}. */
    public static final Set<ConverterKind> ELECTRIC = Collections.unmodifiableSet(EnumSet.range(DYNAMO, TRANSFORMER));
    public static final Set<ConverterKind> FLUX = Collections.unmodifiableSet(EnumSet.range(FLUX_DYNAMO, FLUX_LASER));

    private final String originalClass;
    private final String path;
    private final Sides input;
    private final List<Sides> outputs;

    ConverterKind(String originalClass, String path, Sides input, Sides... outputs) {
        this.originalClass = originalClass;
        this.path = path;
        this.input = input;
        this.outputs = List.of(outputs);
    }

    public String originalClass() {
        return originalClass;
    }

    /** The first part of its identifiers, and with an s of its creative tab. */
    public String path() {
        return path;
    }

    /** Where its identifiers start. Those that also exist for flux say that they are electric. */
    public String folder() {
        return this != QUANTUM_ENERGIZER && ELECTRIC.contains(this) ? path + "/electric/" : path + "/";
    }

    boolean isHeater() {
        return this == HEATER || this == FLUX_HEATER;
    }

    /** Whether a selector cover can lower its output. */
    boolean isAdjustable() {
        return switch (this) {
            case MOTOR, HEATER, COOLER, MAGNET, LASER, FLUX_MOTOR, FLUX_HEATER, FLUX_MAGNET, FLUX_LASER -> true;
            default -> false;
        };
    }

    boolean isMotor() {
        return this == MOTOR || this == FLUX_MOTOR;
    }

    boolean isMagnet() {
        return this == MAGNET || this == FLUX_MAGNET;
    }

    Sides input() {
        return input;
    }

    /** Usually one. Each of them gets as many packets as if there was no other. */
    List<Sides> outputs() {
        return outputs;
    }
}
