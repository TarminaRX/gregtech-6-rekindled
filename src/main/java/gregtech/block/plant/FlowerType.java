package gregtech.block.plant;

import gregtech.material.ResourceNames;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A flower that grows above a certain ore, with the numbers from {@code BlockFlowersA} and {@code BlockFlowersB}.
 *
 * @param originalId name of the block in the original, where all flowers of a group shared one
 * @param meta       damage value in the original
 * @param inDesert   whether it needs sand instead of soil
 * @param hint       what it says about the ground, in English
 * @param isReal     whether it exists outside of the game
 * @param dye        name of the colour that it can be crafted into, or null
 * @param wood       name of the wood that its stem consists of, or null
 */
public record FlowerType(String englishName, String originalId, int meta, boolean inDesert, String hint, boolean isReal,
                         @Nullable String dye, @Nullable String wood) {
    public static final String ON_SOIL = "gregtech:gt.block.flower.a";
    public static final String IN_DESERT = "gregtech:gt.block.flower.b";

    public static final List<FlowerType> ALL = List.of(
            onSoil(0, "Altered Andesite Buckwheat", "Indicates presence of a Gold Deposit nearby", true, "Yellow"),
            onSoil(1, "Crosby Buckwheat", "Indicates presence of a Silver Deposit nearby", true, "Yellow"),
            onSoil(2, "Alpine Catchfly", "Indicates presence of a Copper Deposit nearby", true, "Magenta"),
            onSoil(3, "Viola Calaminaria", "Indicates presence of a Zinc Deposit nearby", true, "Yellow"),
            onSoil(4, "Thlaspi Lereschianum", "Indicates presence of a Nickel Deposit nearby", true, "Pink"),
            onSoil(5, "Tufted Evening Primrose", "Indicates presence of an Uranium Deposit nearby", true, "White"),
            onSoil(6, "Narcissus Sheldonia", "Indicates presence of a Platinum Deposit nearby", false, "LightBlue"),
            onSoil(7, "Orechid", "Indicates presence of an Ore Deposit nearby", false, "Brown"),
            onSoil(8, "Hexalily", "Indicates presence of a Hexorium Deposit nearby", false, null),
            onSoil(9, "Vindicator Flower", "Vindicates presence of a Rare Earth Deposit nearby", false, null),
            inDesert(0, "Artemisia Tridentata", "Indicates presence of an Arsenic Deposit nearby", true, null, "Acacia"),
            inDesert(1, "Atriplex Canescens", "Indicates presence of an Antimony Deposit nearby", true, null, "Acacia"),
            inDesert(2, "Desert Trumpet", "Indicates presence of a Gold Deposit nearby", true, "Yellow", null),
            inDesert(3, "Becium Homblei", "Indicates presence of a Copper Deposit nearby", true, "Pink", null),
            inDesert(4, "Prince's Plume", "Indicates presence of a Redstone Deposit nearby", true, "Yellow", null),
            inDesert(5, "Thompsons Locoweed", "Indicates presence of an Uranium Deposit nearby", true, "Purple", null),
            inDesert(6, "Pandanus Candelabrum", "Indicates presence of a Diamond Deposit nearby", true, null, "Palm"),
            inDesert(7, "Tungstus", "Indicates presence of a Tungsten Deposit nearby", false, null, null));

    /** The last part of its identifier. It ends up in saved worlds, so it must not change. */
    public String name() {
        return ResourceNames.toSnakeCase(englishName.replace("'", "").replace(" ", ""));
    }

    private static FlowerType onSoil(int meta, String englishName, String hint, boolean isReal, @Nullable String dye) {
        return new FlowerType(englishName, ON_SOIL, meta, false, hint, isReal, dye, null);
    }

    private static FlowerType inDesert(int meta, String englishName, String hint, boolean isReal, @Nullable String dye, @Nullable String wood) {
        return new FlowerType(englishName, IN_DESERT, meta, true, hint, isReal, dye, wood);
    }
}
