package gregtech.material;

/** Which material items a beacon takes, by {@code PrefixItem.isBeaconPayment}: whole ingots and gems of valuable things or iron. */
public final class BeaconPayment {
    public static final String VALUABLE = "PROPERTIES.VALUABLE";

    private BeaconPayment() {}

    public static boolean accepts(MaterialForm form, Material material) {
        if (form.amount() < MaterialUnits.UNIT || !(form.hasTag(MaterialTags.GEM_BASED_FORM) || form.hasTag(MaterialTags.INGOT_BASED_FORM))) return false;
        return material.hasTag(VALUABLE) || MaterialGroup.IRON_OR_STEEL.members().contains(material);
    }
}
