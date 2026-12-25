package gregtech.tool;

import gregtech.material.MaterialUnits;
import gregtech.registry.GTTools;

import java.util.function.Supplier;

/** The tools of a pocket multitool, in the order in which they fold out. */
public enum PocketTools {
    CLOSED("pocket_multitool", "Pocket Multitool", "7 useful Tools in one!", "closed", null,
            ToolProperties.inOnePiece(0, "pocket_multitool").damage(0).drawnWith()),
    KNIFE("pocket_knife", "Pocket Multitool (Knife)", "", "knife", () -> GTTools.KNIFE.get(), ToolTypes.KNIFE, "knife", "blade"),
    SAW("pocket_saw", "Pocket Multitool (Saw)", "Faster on Planks. Slower on Logs. Can harvest Ice.", "saw", () -> GTTools.SAW.get(), ToolTypes.SAW,
            "saw", "saw_axe"),
    FILE("pocket_file", "Pocket Multitool (File)", "Harvests Iron Bars and similar faster", "file", () -> GTTools.FILE.get(), ToolTypes.FILE, "file"),
    SCREWDRIVER("pocket_screwdriver", "Pocket Multitool (Screwdriver)", "", "screwdriver", () -> GTTools.SCREWDRIVER.get(), ToolTypes.SCREWDRIVER,
            "screwdriver"),
    WIRE_CUTTER("pocket_wire_cutter", "Pocket Multitool (Wire Cutter)", "Harvests Cables and Wires faster", "cutter", () -> GTTools.WIRE_CUTTER.get(),
            ToolTypes.WIRE_CUTTER, "wire_cutter"),
    SCISSORS("pocket_scissors", "Pocket Multitool (Scissors)", "Don't run around while holding them!", "scissors", () -> GTTools.SCISSORS.get(),
            ToolTypes.SCISSORS, "scissors"),
    CHISEL("pocket_chisel", "Pocket Multitool (Chisel)", "Be slow/careful with it on Servers because Ping!", "chisel", () -> GTTools.CHISEL.get(),
            ToolTypes.CHISEL, "chisel");

    private static final int FIRST_ID = 1000;
    /** All seven tools together. */
    private static final long AMOUNT = 199 * MaterialUnits.UNIT / 18;
    private static final float DURABILITY = 4;

    private final String path;
    private final String englishName;
    private final String tooltip;
    private final Supplier<MaterialToolItem> ordinary;
    private final ToolProperties properties;
    private final String[] usableAs;

    PocketTools(String path, String englishName, String tooltip, String picture, Supplier<MaterialToolItem> ordinary, ToolProperties ordinaryProperties,
                String... usableAs) {
        this.path = path;
        this.englishName = englishName;
        this.tooltip = tooltip;
        this.ordinary = ordinary;
        this.properties = ordinaryProperties.inPocket(AMOUNT, DURABILITY, ToolLayer.ofPicture(ToolLayer.Part.HEAD, "pocket_multitool_" + picture));
        this.usableAs = usableAs;
    }

    public String path() {
        return path;
    }

    public String englishName() {
        return englishName;
    }

    public String tooltip() {
        return tooltip;
    }

    /** What it works like, or null for the closed one. */
    public Supplier<MaterialToolItem> ordinary() {
        return ordinary;
    }

    public ToolProperties properties() {
        return properties;
    }

    /** What recipes take it for. */
    public String[] usableAs() {
        return usableAs.clone();
    }

    /** The damage value it had in the original. */
    public int originalId() {
        return FIRST_ID + 2 * ordinal();
    }

    public PocketTools next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
