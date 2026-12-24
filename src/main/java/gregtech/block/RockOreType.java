package gregtech.block;

import gregtech.material.ResourceNames;

import java.util.List;

/**
 * Ground that consists of an ore entirely, such as the thick layers of coal and salt.
 *
 * @param material     name of the material
 * @param englishName  name of the block
 * @param hardness     hardness, as a multiple of stone
 * @param toolLevel    the mining level a tool needs
 * @param flammability how easily fire destroys it, on the scale of vanilla blocks
 */
public record RockOreType(String material, String englishName, float hardness, int toolLevel, int flammability) {
    /** In the order of their damage values, with the numbers from the original mod's {@code BlockRockOres}. */
    private static final List<RockOreType> ALL = List.of(
            new RockOreType("Coal", "Anthracite Coal", 0.5F, 0, 30),
            new RockOreType("Lignite", "Lignite Coal", 0.5F, 0, 30),
            new RockOreType("Salt", "Salt", 1.0F, 1, 0),
            new RockOreType("Sylvite", "Sylvite", 1.0F, 1, 0),
            new RockOreType("Bauxite", "Bauxite", 2.0F, 2, 0),
            new RockOreType("OilShale", "Oil Shale", 0.5F, 1, 30),
            new RockOreType("Gypsum", "Gypsum", 0.5F, 0, 0),
            new RockOreType("MilkyQuartz", "Milky Quartz", 1.0F, 1, 0),
            new RockOreType("NetherQuartz", "Nether Quartz", 1.0F, 1, 0));

    public static final String ORIGINAL_ID = "gregtech:gt.block.rockores";

    public static List<RockOreType> all() {
        return ALL;
    }

    /** The identifier path of the block. It ends up in saved worlds, so it must not change. */
    public String blockPath() {
        return "rock_ore/" + ResourceNames.toSnakeCase(material);
    }
}
