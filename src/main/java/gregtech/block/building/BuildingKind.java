package gregtech.block.building;

import gregtech.GregTech;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialUnits;
import net.minecraft.world.item.DyeColor;

import java.util.List;

/** Blocks that come in sixteen colours, whole and as slabs. */
public enum BuildingKind {
    CONCRETE("concrete", "Concrete", "concrete", 1, 2, 1, "Concrete"),
    REINFORCED_CONCRETE("reinforced_concrete", "Reinforced Concrete", "concrete.reinforced", 4, 8, 3, "Concrete"),
    /** One walks faster on it. */
    ASPHALT("asphalt", "Asphalt", "asphalt", 1, 1, 1, "Asphalt"),
    FOAM("construction_foam", "C-Foam", "cfoam", 1.5F, 4, 1, "ConstructionFoam"),
    /** One can walk through it, until it dries. */
    FRESH_FOAM("fresh_construction_foam", "Fresh C-Foam", "cfoam.fresh", 0, 1, 0, "ConstructionFoam"),
    GLASS("glass", "Glass", "glass", 0.5F, 0.5F, 0, "Glass"),
    GLOWING_GLASS("glowing_glass", "Glow Glass", "glass.glow", 0.5F, 0.5F, 0, "Glass");

    /** The original gives strengths as multiples of those of stone. */
    private static final float STONE_HARDNESS = 1.5F;
    private static final float STONE_RESISTANCE = 6;
    private static final int GLASS_IN_GLOWING = 9;
    /** What a rod is worth. */
    private static final long ROD = MaterialUnits.UNIT / 2;
    /** Colours by their numbers in the original are the other way round than in vanilla. */
    private static final int WHITE = 15;

    private final String path;
    private final String englishName;
    private final String original;
    private final float hardness;
    private final float resistance;
    private final int harvestLevel;
    private final String material;

    BuildingKind(String path, String englishName, String original, float hardness, float resistance, int harvestLevel, String material) {
        this.path = path;
        this.englishName = englishName;
        this.original = original;
        this.hardness = hardness;
        this.resistance = resistance;
        this.harvestLevel = harvestLevel;
        this.material = material;
    }

    /** First part of the identifiers of its blocks, such as {@code concrete} in {@code concrete/red}. */
    public String path() {
        return path;
    }

    public String slabPath() {
        return path + "_slab";
    }

    public String englishName() {
        return englishName;
    }

    /** Name of the whole block in the original. Its slabs have {@code .slab.} and the number of a side added. */
    public String originalId() {
        return GregTech.MOD_ID + ":gt.block." + original;
    }

    public float hardness(boolean isSlab) {
        return STONE_HARDNESS * hardness / (isSlab ? 2 : 1);
    }

    public float resistance(boolean isSlab) {
        return STONE_RESISTANCE * resistance / (isSlab ? 2 : 1);
    }

    public int harvestLevel() {
        return harvestLevel;
    }

    public boolean isGlass() {
        return this == GLASS || this == GLOWING_GLASS;
    }

    public boolean isFoam() {
        return this == FOAM || this == FRESH_FOAM;
    }

    /**
     * What a whole block is made of. The original writes down nine units of glass for clear glass as well, but then one for
     * each colour, which counts. So a machine gets back a ninth of what a mixer puts in.
     */
    public List<MaterialAmount> contents() {
        MaterialAmount main = new MaterialAmount(material, MaterialUnits.UNIT);
        return switch (this) {
            case REINFORCED_CONCRETE -> List.of(main, new MaterialAmount("AnyIronOrSteel", ROD));
            case GLOWING_GLASS -> List.of(new MaterialAmount(material, GLASS_IN_GLOWING * MaterialUnits.UNIT), new MaterialAmount("Glowstone", MaterialUnits.UNIT));
            default -> List.of(main);
        };
    }

    /** The damage value that a colour has in the original. */
    public static int originalMeta(DyeColor color) {
        return WHITE - color.getId();
    }

    /** What the original multiplies its grey textures with, as RGB. */
    public static int rgb(DyeColor color) {
        return switch (color) {
            case BLACK -> 0x202020;
            case RED -> 0xFF0000;
            case GREEN -> 0x00FF00;
            case BROWN -> 0x604000;
            case BLUE -> 0x0000FF;
            case PURPLE -> 0x800080;
            case CYAN -> 0x00FFFF;
            case LIGHT_GRAY -> 0xC0C0C0;
            case GRAY -> 0x808080;
            case PINK -> 0xFFC0C0;
            case LIME -> 0x80FF80;
            case YELLOW -> 0xFFFF00;
            case LIGHT_BLUE -> 0x8080FF;
            case MAGENTA -> 0xFF00FF;
            case ORANGE -> 0xFF8000;
            case WHITE -> 0xFFFFFF;
        };
    }
}
