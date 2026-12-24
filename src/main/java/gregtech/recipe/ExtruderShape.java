package gregtech.recipe;

import gregtech.material.MaterialUnits;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

/**
 * What a plate is cut into so that an extruder presses material through it. Shapes stay in the machine.
 *
 * <p>The asset importer reads the names and numbers of this list as well.
 */
public enum ExtruderShape {
    EMPTY(0, "", "", null, null, 0),
    FOIL(29, "Foil", "Foils from Non-Metals", "foil", EMPTY, 8),
    PLATE(1, "Plate", "Plates", "plate", FOIL, 0),
    ROD(27, "Rod", "Rods", "stick", EMPTY, 5),
    ROD_LONG(2, "Long Rod", "long Rods", "stickLong", ROD, 2),
    BOLT(3, "Bolt", "Bolts", "bolt", ROD, 0),
    RING(4, "Ring", "Rings", "ring", EMPTY, 7),
    CELL(5, "Cell", "Cells", null, RING, 5),
    INGOT(6, "Ingot", "Ingots", "ingot", EMPTY, 0),
    WIRE(7, "Wire", "Wires", "wireGt01", ROD, 1),
    CASING(8, "Casing", "Item Casings", "casingSmall", FOIL, 1),
    PLATE_CURVED(25, "Curved Plate", "Curved Plates", "plateCurved", EMPTY, 2),
    PIPE_TINY(9, "Tiny Pipe", "tiny Pipes", "pipeTiny", PLATE_CURVED, 0),
    PIPE_SMALL(10, "Small Pipe", "small Pipes", "pipeSmall", PLATE_CURVED, 1),
    PIPE_MEDIUM(11, "Normal Pipe", "Pipes", "pipeMedium", PLATE_CURVED, 2),
    PIPE_LARGE(12, "Large Pipe", "large Pipes", "pipeLarge", PLATE_CURVED, 5),
    PIPE_HUGE(13, "Huge Pipe", "full Block Pipes", "pipeHuge", PLATE_CURVED, 8),
    BLOCK(14, "Block", "Blocks", "blockSolid", INGOT, 0),
    PLATE_TINY(30, "Tiny Plate", "Tiny Plates", "plateTiny", EMPTY, 1),
    SWORD(15, "Sword Blade", "Swords", "toolHeadRawSword", PLATE_TINY, 5),
    PICKAXE(16, "Pickaxe Head", "Pickaxes", "toolHeadRawPickaxe", INGOT, 1),
    SHOVEL(17, "Shovel Head", "Shovels", "toolHeadRawShovel", PLATE_TINY, 1),
    AXE(18, "Axe Head", "Axes", "toolHeadRawAxe", PLATE_TINY, 0),
    HOE(19, "Hoe Head", "Hoes", "toolHeadRawHoe", INGOT, 5),
    HAMMER(20, "Hammer Head", "Hammers", "toolHeadHammer", INGOT, 2),
    FILE(21, "File Head", "Files", "toolHeadFile", PLATE_TINY, 2),
    SAW(22, "Saw Blade", "Saws", "toolHeadRawSaw", PLATE_TINY, 8),
    GEAR(23, "Gear", "Gears", "gearGt", RING, 0),
    BOTTLE(24, "Bottle", "Bottles", null, RING, 2),
    GEAR_SMALL(26, "Small Gear", "small Gears", "gearGtSmall", RING, 1),
    CAPSULE_CELL_CONTAINER(28, "Capsule-Cell-Container", "Capsule-Cell-Containers", "capcellcon", RING, 8),
    WIRE_FINE(31, "Fine Wire", "Fine Wires from Non-Metals", "wireFine", ROD, 5);

    /** The two materials that shapes are cut from. */
    public enum Heat {
        /** Stands every material. */
        HIGH("extruder_shape", "Extruder Shape", "TungstenCarbide", "TungstenCarbide", 10_000),
        /** Only for what gets soft easily. */
        LOW("low_heat_extruder_shape", "Low Heat Extruder Shape", "AnyIronSteel", "Steel", 10_200);

        private final String folder;
        private final String englishName;
        private final String plate;
        private final String material;
        private final int firstId;

        Heat(String folder, String englishName, String plate, String material, int firstId) {
            this.folder = folder;
            this.englishName = englishName;
            this.plate = plate;
            this.material = material;
            this.firstId = firstId;
        }

        /** The material or group of the double plate that shapes are made from. */
        public String plate() {
            return plate;
        }

        /** What shapes melt into. */
        public String material() {
            return material;
        }
    }

    /** How much material is in a shape. */
    public static final long CONTENTS = 2 * MaterialUnits.UNIT;

    private final int number;
    private final String englishName;
    private final String products;
    private final @Nullable String form;
    private final @Nullable ExtruderShape cutFrom;
    private final int cutterPosition;

    /**
     * @param number         its place among the original's numbers
     * @param products       what its tooltip says that it makes
     * @param form           what it turns every material into, or null if it only has recipes of its own
     * @param cutFrom        the shape it is made from
     * @param cutterPosition where the wire cutter lies around that shape in a crafting grid, from 0 to 8
     */
    ExtruderShape(int number, String englishName, String products, @Nullable String form,
                  @Nullable ExtruderShape cutFrom, int cutterPosition) {
        this.number = number;
        this.englishName = englishName;
        this.products = products;
        this.form = form;
        this.cutFrom = cutFrom;
        this.cutterPosition = cutterPosition;
    }

    /** The identifier of its item. It ends up in saved worlds. */
    public String path(Heat heat) {
        return heat.folder + "/" + name().toLowerCase(Locale.ROOT);
    }

    /** The damage value it had in the original. */
    public int originalId(Heat heat) {
        return heat.firstId + number;
    }

    public String englishName(Heat heat) {
        return this == EMPTY ? "Empty Extruder Shape" : heat.englishName + " (" + englishName + ")";
    }

    public String englishTooltip() {
        return this == EMPTY ? "Raw Plate to make Extruder Shapes" : "Extruder Shape for making " + products;
    }

    public Optional<String> form() {
        return Optional.ofNullable(form);
    }

    public Optional<ExtruderShape> cutFrom() {
        return Optional.ofNullable(cutFrom);
    }

    public int cutterPosition() {
        return cutterPosition;
    }
}
