package gregtech.tool.gun;

import gregtech.material.MaterialUnits;
import gregtech.projectile.ProjectileKind;
import gregtech.tool.ToolLayer;
import gregtech.tool.ToolProperties;

import static gregtech.tool.ToolLayer.Part.HANDLE;
import static gregtech.tool.ToolLayer.Part.HEAD;

/**
 * The three guns, with the numbers of the original's {@code GT_Tool_Pistol}, {@code GT_Tool_Carbine}, {@code GT_Tool_Rifle} and
 * {@code Behavior_Gun}.
 *
 * @param originalId  damage value in the original
 * @param ammo        what it shoots
 * @param magic       how much more the enchantments of a bullet hurt anything but players
 * @param power       how far a bullet gets through things, and how hard it hits up to 10,000
 * @param magazine    how many bullets it loads at once
 * @param description shown below the name
 * @param deathMessage when somebody is beaten to death with it, which is agent E's to show
 */
public enum GunType {
    PISTOL(5000, "pistol", "Pistol", "Single Shot, Moderate Damage", "[VICTIM] got pistol-whipped over the head by [KILLER]",
            ProjectileKind.BULLET_SMALL, 1.00F, 10000, 16, 19, "XXV", " TH", "d h"),
    CARBINE(5002, "carbine", "Carbine", "Single Shot, Big Damage", "[VICTIM] got whacked over the head by [KILLER]",
            ProjectileKind.BULLET_MEDIUM, 2.00F, 17500, 8, 19, "XXV", "THH", "d h"),
    RIFLE(5004, "rifle", "Rifle", "Single Shot, Massive Damage", "[VICTIM] got melee'd by [KILLER]",
            ProjectileKind.BULLET_LARGE, 3.00F, 25000, 4, 28, "XXX", "HHV", "dTh");

    /** Every shot costs that much wear. */
    static final long WEAR_PER_SHOT = 100;

    private final int originalId;
    private final String path;
    private final String englishName;
    private final String description;
    private final String deathMessage;
    private final ProjectileKind ammo;
    private final float magic;
    private final long power;
    private final int magazine;
    private final long ninthsOfMaterial;
    private final String[] pattern;
    private ToolProperties properties;

    GunType(int originalId, String path, String englishName, String description, String deathMessage, ProjectileKind ammo, float magic, long power,
            int magazine, long ninthsOfMaterial, String... pattern) {
        this.originalId = originalId;
        this.path = path;
        this.englishName = englishName;
        this.description = description;
        this.deathMessage = deathMessage;
        this.ammo = ammo;
        this.magic = magic;
        this.power = power;
        this.magazine = magazine;
        this.ninthsOfMaterial = ninthsOfMaterial;
        this.pattern = pattern;
    }

    /** Not a weapon in the hand and no mining tool, so nothing is the right block for it. */
    public ToolProperties properties() {
        if (properties == null) {
            properties = ToolProperties.inOnePiece(ninthsOfMaterial * MaterialUnits.UNIT / 9, "gun")
                    .wear(200, 100, 200, 200, 100).speed(0.25F)
                    .drawnWith(ToolLayer.ofPicture(HEAD, path), ToolLayer.ofPicture(HANDLE, "handle_" + path));
        }
        return properties;
    }

    public int originalId() {
        return originalId;
    }

    public String path() {
        return path;
    }

    public String englishName() {
        return englishName;
    }

    public String description() {
        return description;
    }

    public String deathMessage() {
        return deathMessage;
    }

    public ProjectileKind ammo() {
        return ammo;
    }

    public float magic() {
        return magic;
    }

    public long power() {
        return power;
    }

    public int magazine() {
        return magazine;
    }

    /** The crafting pattern, with the original's letters. */
    public String[] pattern() {
        return pattern.clone();
    }
}
