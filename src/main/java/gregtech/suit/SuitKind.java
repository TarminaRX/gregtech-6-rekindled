package gregtech.suit;

import net.minecraft.world.item.ArmorItem;

import java.util.Map;
import java.util.Set;

import static net.minecraft.world.item.ArmorItem.Type.BOOTS;
import static net.minecraft.world.item.ArmorItem.Type.CHESTPLATE;
import static net.minecraft.world.item.ArmorItem.Type.HELMET;
import static net.minecraft.world.item.ArmorItem.Type.LEGGINGS;

/** The suits besides the one against radiation, which belongs to the reactors. All of them wear out equally fast. */
public enum SuitKind {
    INSECT("insect_suit", "insect", "any Insects", names("Bumblehead", "Bumbleshirt", "Bumblepants", "Bumbleboots"), Set.of(Protection.INSECTS)),
    FROST("frost_suit", "frost", "Cold", names("Frost Protection Suit"), Set.of(Protection.FROST)),
    HEAT("heat_suit", "heat", "Heat", names("Heat Protection Suit"), Set.of(Protection.HEAT)),
    GAS("gas_suit", "biochemgas", "Chemicals and Gases", names("Biochemical Gas Hazard Suit"), Set.of(Protection.GAS)),
    UNIVERSAL("universal_suit", "universal", "Hazards", names("Universal Hazard Suit"), Set.of(Protection.values()));

    private static final Map<ArmorItem.Type, String> ORIGINAL_PIECES = Map.of(HELMET, "head", CHESTPLATE, "chest", LEGGINGS, "legs", BOOTS, "boots");

    private final String path;
    private final String originalName;
    private final String hazard;
    private final Map<ArmorItem.Type, String> displayNames;
    private final Set<Protection> protections;

    SuitKind(String path, String originalName, String hazard, Map<ArmorItem.Type, String> displayNames, Set<Protection> protections) {
        this.path = path;
        this.originalName = originalName;
        this.hazard = hazard;
        this.displayNames = displayNames;
        this.protections = protections;
    }

    private static Map<ArmorItem.Type, String> names(String mask, String shirt, String pants, String boots) {
        return Map.of(HELMET, mask, CHESTPLATE, shirt, LEGGINGS, pants, BOOTS, boots);
    }

    private static Map<ArmorItem.Type, String> names(String suit) {
        return names(suit + " Mask", suit + " Shirt", suit + " Pants", suit + " Boots");
    }

    public String path() {
        return path;
    }

    public String originalId(ArmorItem.Type piece) {
        return "gregtech:gt.armor.hazmat." + originalName + "." + ORIGINAL_PIECES.get(piece);
    }

    public String displayName(ArmorItem.Type piece) {
        return displayNames.get(piece);
    }

    public String tooltip() {
        return "Full Set protects against " + hazard;
    }

    public Set<Protection> protections() {
        return protections;
    }
}
