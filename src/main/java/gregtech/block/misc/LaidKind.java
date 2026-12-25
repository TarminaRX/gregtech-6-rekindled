package gregtech.block.misc;

import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** What can be stacked up on the ground, and how that looks. */
public enum LaidKind {
    INGOTS("placed_ingots", "Ingots", "ingot", 32_084, 8, 2),
    PLATES("placed_plates", "Plates", "plate", 32_085, 4, 1),
    GEM_PLATES("placed_gem_plates", "Gem Plates", "plateGem", 32_086, 4, 1),
    SCRAP("placed_scrap", "Scrap", "scrapGt", 32_103, 0, 1);

    public static final int MOST = 64;
    private static final double GAP = 0.5;
    /** Scrap is only a picture on the ground. */
    private static final double SCRAP_HEIGHT = 0.08;

    private final String path;
    private final String displayName;
    private final String form;
    private final int originalNumber;
    private final int piecesPerLayer;
    private final int layerHeight;

    LaidKind(String path, String displayName, String form, int originalNumber, int piecesPerLayer, int layerHeight) {
        this.path = path;
        this.displayName = displayName;
        this.form = form;
        this.originalNumber = originalNumber;
        this.piecesPerLayer = piecesPerLayer;
        this.layerHeight = layerHeight;
    }

    public static Optional<LaidKind> ofForm(String form) {
        return Stream.of(values()).filter(kind -> kind.form.equals(form)).findFirst();
    }

    public String path() {
        return path;
    }

    public String displayName() {
        return displayName;
    }

    public int originalNumber() {
        return originalNumber;
    }

    /** Where its pictures are. */
    public String texture() {
        return "block/placed/" + path.substring("placed_".length()) + "/";
    }

    /** How high a pile is that can be clicked, in sixteenths of a block. */
    int height(int count) {
        return this == SCRAP ? layerHeight : Math.ceilDiv(count, piecesPerLayer) * layerHeight;
    }

    /** How high somebody stands on it. Only full layers carry anyone. */
    int solidHeight(int count) {
        return this == SCRAP ? 0 : count / piecesPerLayer * layerHeight;
    }

    /** The boxes to draw, in sixteenths of a block. */
    public List<AABB> boxes(int count) {
        return switch (this) {
            case INGOTS -> ingots(count);
            case PLATES, GEM_PLATES -> piles(count);
            case SCRAP -> List.of(new AABB(0, 0, 0, 16, SCRAP_HEIGHT, 16));
        };
    }

    /** Every layer lies across the one below. */
    private static List<AABB> ingots(int count) {
        List<AABB> boxes = new ArrayList<>();
        for (int number = 0; number < count; number++) {
            int layer = number / 8;
            double narrow = number % 4 * 4 + GAP;
            double wide = number % 8 / 4 * 8 + GAP;
            double bottom = layer * 2;
            boxes.add(layer % 2 == 0 ? new AABB(narrow, bottom, wide, narrow + 3, bottom + 2, wide + 7)
                    : new AABB(wide, bottom, narrow, wide + 7, bottom + 2, narrow + 3));
        }
        return boxes;
    }

    private static List<AABB> piles(int count) {
        List<AABB> boxes = new ArrayList<>();
        for (int pile = 0; pile < 4; pile++) {
            int height = count / 4 + (count % 4 > pile ? 1 : 0);
            if (height == 0) continue;
            double x = pile / 2 * 8 + GAP;
            double z = pile % 2 * 8 + GAP;
            boxes.add(new AABB(x, 0, z, x + 7, height, z + 7));
        }
        return boxes;
    }
}
