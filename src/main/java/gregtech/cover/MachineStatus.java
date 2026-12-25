package gregtech.cover;

/** A machine that tells covers what it is up to. */
public interface MachineStatus {
    /** Whether there is something to do, no matter if there is energy for it. */
    boolean couldWork();

    /** Whether it has a job and enough energy. */
    boolean isWorking();

    /** Whether a job was done in the last tick. */
    boolean hasSucceeded();
}
