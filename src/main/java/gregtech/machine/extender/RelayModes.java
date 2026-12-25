package gregtech.machine.extender;

/**
 * What an extender or a bridge passes on to the block behind it.
 *
 * @param bits the original's number for it
 */
public record RelayModes(int bits) {
    private static final int ITEMS = 1;
    private static final int FLUIDS = 2;
    private static final int REDSTONE = 4;
    private static final int EVERYTHING = 31;

    public boolean relaysItems() {
        return (bits & ITEMS) != 0;
    }

    public boolean relaysFluids() {
        return (bits & FLUIDS) != 0;
    }

    public boolean relaysRedstone() {
        return (bits & REDSTONE) != 0;
    }

    /** Then it is as if the block behind it was here, for energy and logistics as well. */
    public boolean relaysEverything() {
        return bits == EVERYTHING;
    }
}
