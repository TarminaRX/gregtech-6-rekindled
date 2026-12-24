package gregtech.material;

/** The states a material can be in, in the order the original mod numbers them (0 to 3). */
public enum MatterState {
    SOLID, LIQUID, GAS, PLASMA;

    public static MatterState byIndex(int index) {
        return values()[index];
    }
}
