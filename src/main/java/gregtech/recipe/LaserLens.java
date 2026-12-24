package gregtech.recipe;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The colours of lenses that anything needs. What a laser does depends on the colour, not on the gem.
 *
 * <p>The export does not list colours with its materials. Tests compare them with its OreDictionary, where they are
 * called {@code craftingLensRed} and so on.
 */
public enum LaserLens {
    WHITE("Zirconium", "Glass", "Diamond", "Dilithium", "InfusedOrder", "Goshenite", "HexoriumWhite"),
    RED("CrimsonMiddle", "Ruby", "BalasRuby", "RedJasper", "Redstone", "InfusedFire", "Bixbite", "OnyxRed", "Zircon", "DragonEye",
            "RedAventurine", "RedDiamond", "Almandine", "Realgar", "Spessartine", "HexoriumRed"),
    GREEN("GreenMiddle", "Emerald", "GreenSapphire", "Jade", "Spinel", "InfusedEarth", "Amazonite", "GreenJasper", "CatsEye",
            "GreenAventurine", "GreenDiamond", "HexoriumGreen"),
    BLUE("AquaMiddle", "Sapphire", "BlueTopaz", "Opal", "BlueSapphire", "InfusedWater", "Maxixe", "DominicanAmber", "BlueJasper",
            "HawksEye", "BlueAventurine", "BlueDiamond", "HexoriumBlue"),
    CYAN("ManaDiamond", "Scabyst", "Aquamarine", "Dioptase", "Nikolite"),
    MAGENTA("ElvenDragonstone", "Gravitite", "Craponite", "InfusedVis"),
    YELLOW("Ambrosium", "YellowSapphire", "InfusedAir", "Heliodor", "DiamondIndustrial", "RainforestJasper", "YellowJasper",
            "TigerEye", "TigerIron", "YellowAventurine", "YellowDiamond", "GoldenAmber", "Andradite"),
    PINK("Valonite", "Amethyst", "Morganite", "AmethystEnder", "PinkDiamond");

    private final List<String> materials;

    LaserLens(String... materials) {
        this.materials = List.of(materials);
    }

    public Stream<Item> items() {
        return materials.stream().map(MaterialCatalog.get()::material)
                .map(material -> MaterialItemLookup.stack("lens", material, 1)).filter(lens -> !lens.isEmpty()).map(ItemStack::getItem);
    }

    /** For crafting recipes that take any lens of this colour. */
    public ResourceLocation tag() {
        return GregTech.id("lenses/" + name().toLowerCase(Locale.ROOT));
    }
}
