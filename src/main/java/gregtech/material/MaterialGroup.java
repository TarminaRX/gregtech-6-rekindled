package gregtech.material;

import java.util.List;

/**
 * Materials that recipes accept in place of each other, such as every kind of steel. The original calls them "ANY".
 *
 * <p>The export does not list the members in its materials. Tests compare them with its OreDictionary. The groups that
 * only matter for tool handles are tags in {@code data/c/tags/item/rods}, because they need a single form.
 */
public enum MaterialGroup {
    COPPER("AnyCopper", "Copper", "AnnealedCopper"),
    STEEL("AnyIronSteel", "Steel", "MeteoricSteel", "Knightmetal"),
    IRON_OR_STEEL("AnyIronOrSteel", "Iron", "Enori", "Steel", "PigIron", "WroughtIron", "IronCompressed", "MeteoricIron",
            "MeteoricSteel", "Knightmetal", "Meteorite", "CastIron"),
    DIAMOND("AnyDiamond", "Diamond", "DiamondIndustrial", "ManaDiamond", "ElvenDragonstone", "Gravitite", "Diamantine",
            "PinkDiamond", "BlueDiamond", "GreenDiamond", "PurpleDiamond", "RedDiamond", "YellowDiamond"),
    RUBBER("AnyRubber", "Rubber"),
    TUNGSTEN("AnyTungsten", "Tungsten", "TungstenSintered"),
    QUARTZ("Quartz", "NetherQuartz", "CertusQuartz", "ChargedCertusQuartz", "QuartzBlack", "Fluix", "SunnyQuartz",
            "LavenderQuartz", "RedQuartz", "BlazeQuartz", "SmokeyQuartz", "ManaQuartz", "ElvenQuartz", "MilkyQuartz",
            "VoidQuartz", "Quartzite");

    private final String originalName;
    private final List<String> members;

    MaterialGroup(String originalName, String... members) {
        this.originalName = originalName;
        this.members = List.of(members);
    }

    /** The name that the export uses in place of a material. */
    public String originalName() {
        return originalName;
    }

    public List<Material> members() {
        return members.stream().map(MaterialCatalog.get()::material).toList();
    }
}
