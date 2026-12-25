package gregtech.pipe.item;

/** What a monkey wrench has set for one side of a pipe. */
record SideSwitch(boolean isInputClosed, boolean isOutputClosed) {
    static final SideSwitch OPEN = new SideSwitch(false, false);

    /** Both open, only in, only out, both closed, and so on. */
    SideSwitch next() {
        return isOutputClosed ? new SideSwitch(!isInputClosed, false) : new SideSwitch(isInputClosed, true);
    }
}
