package gregtech.bee;

import java.util.Arrays;
import java.util.List;

/** The stages of a bumblebee's life, and whether somebody has written down its genes. */
public enum BeeStage {
    DRONE(0, "drone", "%s Drone"),
    PRINCESS(1, "princess", "%s Princess"),
    QUEEN(2, "queen", "%s Queen"),
    DEAD(4, "dead", "%s (Dead)"),
    SCANNED_DRONE(5, "scanned_drone", "%s Drone (Scanned)"),
    SCANNED_PRINCESS(6, "scanned_princess", "%s Princess (Scanned)"),
    SCANNED_QUEEN(7, "scanned_queen", "%s Queen (Scanned)"),
    SCANNED_DEAD(9, "scanned_dead", "%s (Dead & Scanned)");

    private static final int SCANNED = 5;

    private final int number;
    private final String path;
    private final String name;

    BeeStage(int number, String path, String name) {
        this.number = number;
        this.path = path;
        this.name = name;
    }

    /** The last digit of the damage value in the original. */
    public int number() {
        return number;
    }

    public String path() {
        return path;
    }

    /** @param kind the English name of the kind */
    public String englishName(String kind) {
        return name.formatted(kind);
    }

    public boolean isScanned() {
        return number >= SCANNED;
    }

    /** The same without the paper. */
    public BeeStage life() {
        return isScanned() ? of(number - SCANNED) : this;
    }

    public BeeStage scanned() {
        return isScanned() ? this : of(number + SCANNED);
    }

    /** Another stage of the same bee, which is still as scanned as before. */
    public BeeStage as(BeeStage life) {
        return isScanned() ? life.scanned() : life.life();
    }

    /** Only these are in the creative inventory, because the others follow from them. */
    public boolean isShown() {
        return life() == DRONE || life() == PRINCESS;
    }

    private static BeeStage of(int number) {
        return Arrays.stream(values()).filter(stage -> stage.number == number).findFirst().orElseThrow();
    }

    /** What a scanner has something to do for, in the order of the original. */
    public static List<BeeStage> unscanned() {
        return Arrays.stream(values()).filter(stage -> !stage.isScanned()).toList();
    }
}
