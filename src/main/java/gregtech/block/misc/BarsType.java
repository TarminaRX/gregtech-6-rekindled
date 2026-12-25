package gregtech.block.misc;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;

/** What bars are made of. */
public enum BarsType {
    WOOD("wood", "Wood", "AnyWood", 3, false),
    BRASS("brass", "Brass", "Brass", 5, false),
    STEEL("steel", "Steel", "AnyIronSteel", 8, false),
    TITANIUM("titanium", "Titanium", "Titanium", 12, false),
    TUNGSTENSTEEL("tungstensteel", "Tungstensteel", "Tungstensteel", 16, true),
    ADAMANTIUM("adamantium", "Adamantium", "Adamantium", 100, true);

    private final String path;
    private final String displayName;
    private final String material;
    private final float blastResistance;
    private final boolean bossProof;

    BarsType(String path, String displayName, String material, float blastResistance, boolean bossProof) {
        this.path = path;
        this.displayName = displayName;
        this.material = material;
        this.blastResistance = blastResistance;
        this.bossProof = bossProof;
    }

    public String path() {
        return path;
    }

    public String displayName() {
        return displayName;
    }

    /** May stand for a group, such as any kind of wood. */
    public Material material() {
        return MaterialCatalog.get().material(material);
    }

    public String originalId() {
        return "gregtech:gt.block.bars." + path;
    }

    float blastResistance() {
        return blastResistance;
    }

    /** Withers and dragons cannot break these. */
    boolean isBossProof() {
        return bossProof;
    }
}
