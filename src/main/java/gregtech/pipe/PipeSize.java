package gregtech.pipe;

/** The sizes of fluid pipes. A quadruple pipe is a bundle of four, and a nonuple pipe one of nine. */
public enum PipeSize {
    TINY("pipeTiny", 4, 1),
    SMALL("pipeSmall", 6, 1),
    MEDIUM("pipeMedium", 8, 1),
    LARGE("pipeLarge", 12, 1),
    HUGE("pipeHuge", 16, 1),
    QUADRUPLE("pipeQuadruple", 16, 4),
    NONUPLE("pipeNonuple", 16, 9);

    private final String form;
    private final int diameter;
    private final int tanks;

    PipeSize(String form, int diameter, int tanks) {
        this.form = form;
        this.diameter = diameter;
        this.tanks = tanks;
    }

    /** The name of its {@link gregtech.material.MaterialForm}, which is also that of the texture on its open end. */
    public String form() {
        return form;
    }

    /** In sixteenths of a block. */
    public int diameter() {
        return diameter;
    }

    public int tanks() {
        return tanks;
    }

    /** The size with these measurements in the exported data. */
    static PipeSize of(int diameter, int tanks) {
        for (PipeSize size : values()) {
            if (size.diameter == diameter && size.tanks == tanks) return size;
        }
        throw new IllegalArgumentException("No pipe has %d tanks and is %d/16 wide".formatted(tanks, diameter));
    }
}
