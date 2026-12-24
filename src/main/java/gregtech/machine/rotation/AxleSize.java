package gregtech.machine.rotation;

/** The sizes of axles. Every size can take twice as much as the one before. */
public enum AxleSize {
    SMALL(6),
    MEDIUM(9),
    LARGE(12),
    HUGE(16);

    private final int diameter;

    AxleSize(int diameter) {
        this.diameter = diameter;
    }

    /** In sixteenths of a block. */
    public int diameter() {
        return diameter;
    }

    static AxleSize of(int diameter) {
        for (AxleSize size : values()) if (size.diameter == diameter) return size;
        throw new IllegalArgumentException("No axle is %d/16 wide".formatted(diameter));
    }
}
