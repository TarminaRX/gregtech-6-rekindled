package gregtech.machine.electric;

import java.util.List;

/**
 * The machines that turn electricity into something else or the other way round, and the one that turns light into quantum
 * energy, each with the class that ran it in the original. What kinds of energy they work with comes from the exported data.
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
    TRANSFORMER("MultiTileEntityTransformerElectric", "transformer", Sides.FRONT, Sides.ANY_BUT_FRONT);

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

    /** Where its identifiers start. All those that work with electricity say so. */
    public String folder() {
        return this == QUANTUM_ENERGIZER ? path + "/" : path + "/electric/";
    }

    Sides input() {
        return input;
    }

    /** Usually one. Each of them gets as many packets as if there was no other. */
    List<Sides> outputs() {
        return outputs;
    }
}
