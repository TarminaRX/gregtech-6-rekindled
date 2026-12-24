package gregtech.block.anvil;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;

import java.util.List;

/**
 * One of the anvils of the original mod.
 *
 * @param originalId         its number there
 * @param materialName       what it is made of
 * @param ingredientMaterial material of the ingots it is crafted from, which can be a group such as "any steel"
 * @param durability         how much hammering it takes; one ordinary hit is 10000
 */
public record AnvilType(int originalId, String materialName, String ingredientMaterial, long durability) {
    public static final List<AnvilType> ALL = List.of(
            anvil(32025, "Stone", 10_000L),
            anvil(32095, "Blackstone", 100_000L),
            anvil(32026, "GraniteBlack", 100_000L),
            anvil(32027, "GraniteRed", 100_000L),
            anvil(32050, "Lead", 800_000L),
            anvil(32028, "Bronze", 1_000_000L),
            anvil(32106, "ArsenicCopper", 1_000_000L),
            anvil(32107, "ArsenicBronze", 2_000_000L),
            anvil(32029, "Syrmorite", 2_000_000L),
            anvil(32030, "Ironwood", 7_500_000L),
            new AnvilType(32031, "Steel", "AnyIronSteel", 10_000_000L),
            anvil(32071, "Desh", 12_500_000L),
            anvil(32092, "Efrine", 20_000_000L),
            anvil(32032, "Thaumium", 25_000_000L),
            anvil(32033, "Manasteel", 25_000_000L),
            new AnvilType(32034, "BlackSteel", "AnyBlackSteel", 30_000_000L),
            new AnvilType(32035, "BlueSteel", "AnyBlueSteel", 40_000_000L),
            new AnvilType(32036, "RedSteel", "AnyRedSteel", 50_000_000L),
            anvil(32037, "VanadiumSteel", 70_000_000L),
            anvil(32038, "Octine", 80_000_000L),
            anvil(32039, "FierySteel", 90_000_000L),
            anvil(32091, "HSLATungstenAlloy", 100_000_000L),
            anvil(32040, "Titanium", 100_000_000L),
            anvil(32088, "Netherite", 150_000_000L),
            anvil(32041, "Terrasteel", 200_000_000L),
            anvil(32042, "VoidMetal", 300_000_000L),
            anvil(32043, "TitaniumGold", 400_000_000L),
            anvil(32044, "Tungstensteel", 1_000_000_000L),
            new AnvilType(32045, "Tungsten", "AnyTungsten", 2_000_000_000L),
            anvil(32046, "Iridium", 10_000_000_000L),
            anvil(32047, "GaiaSpirit", 100_000_000_000L),
            anvil(32048, "Adamantium", 1_000_000_000_000L),
            anvil(32049, "Draconium", 1_000_000_000_000L),
            anvil(32068, "DraconiumAwakened", 2_000_000_000_000L),
            anvil(32069, "Infinity", 1_000_000_000_000_000L));

    private static AnvilType anvil(int originalId, String material, long durability) {
        return new AnvilType(originalId, material, material, durability);
    }

    public Material material() {
        return MaterialCatalog.get().material(materialName);
    }

    /** The identifier path of the block. It ends up in saved worlds. */
    public String path() {
        return "anvil/" + ResourceNames.toSnakeCase(materialName);
    }

    public boolean isWood() {
        return materialName.equals("Ironwood");
    }

    public boolean isStone() {
        return material().hasTag(MaterialTags.STONE);
    }
}
