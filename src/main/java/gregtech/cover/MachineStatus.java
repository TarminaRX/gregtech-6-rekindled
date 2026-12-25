package gregtech.cover;

/** A machine that tells covers what it is up to. */
public interface MachineStatus {
    /** Whether there is something to do, no matter if there is energy for it. */
    boolean couldWork();

    /** Whether it has enough energy, also if there is nothing to do. */
    default boolean hasPower() {
        return isWorking();
    }

    /** Whether it has a job and enough energy. */
    boolean isWorking();

    /** Whether a job was done in the last tick. */
    boolean hasSucceeded();

    /** How many of these questions it can answer, in the order from above. Sensors for the others do not fit. */
    default int answers() {
        return 4;
    }
}
