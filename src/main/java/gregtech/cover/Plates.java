package gregtech.cover;

import gregtech.GregTech;
import gregtech.block.RockShape;
import gregtech.block.RockType;
import gregtech.block.RockTypes;
import gregtech.material.Material;
import gregtech.material.MatterState;
import gregtech.material.ResourceNames;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Plates of any material as covers, with the designs of the original's {@code Loader_OreProcessing}. */
public final class Plates {
    /** For each kind of plate, the blocks that it can look like. {@code import_cover_textures.py} reads these as well. */
    private static final Map<String, List<String>> DESIGNS = Map.of(
            "plate", List.of("blockSolid", "blockPlate", "blockIngot", "casingMachine", "blockDust", "blockRaw"),
            "plateDouble", List.of("casingMachineDouble", "blockPlate", "blockSolid", "blockIngot", "blockDust", "blockRaw"),
            "plateTriple", List.of("blockPlate", "blockSolid", "blockIngot", "casingMachineDouble", "blockDust", "blockRaw"),
            "plateQuadruple", List.of("blockIngot", "blockPlate", "blockSolid", "casingMachineQuadruple", "blockDust", "blockRaw"),
            "plateQuintuple", List.of("casingMachineQuadruple", "blockIngot", "blockPlate", "blockSolid", "blockDust", "blockRaw"),
            "plateDense", List.of("casingMachineDense", "blockSolid", "blockPlate", "blockIngot", "blockDust", "blockRaw"),
            "plateCurved", List.of("casingMachine", "blockSolid", "blockPlate", "blockIngot", "blockDust", "blockRaw"),
            "plateGem", List.of("blockGem", "blockPlateGem", "blockDust", "blockRaw"),
            "foil", List.of("foil"));

    /** Simple plates of these look like the block itself. */
    private static final Map<String, List<String>> LIKE_VANILLA = Map.of(
            "Stone", List.of("stone", "cobblestone", "mossy_cobblestone", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks",
                    "chiseled_stone_bricks", "smooth_stone", "smooth_stone_slab_side"),
            "Netherrack", List.of("netherrack"),
            "NetherBrick", List.of("nether_bricks"),
            "Endstone", List.of("end_stone"),
            "Obsidian", List.of("obsidian"));

    private Plates() {}

    /** The cover that a plate is, or null if it is no plate. */
    public static @Nullable Cover find(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem) return null;
        MaterialItemLookup.Content content = MaterialItemLookup.contentOf(stack).orElse(null);
        List<String> designs = content == null ? null : DESIGNS.get(content.form().name());
        if (designs == null) return null;
        Material material = content.material();
        if (content.form().name().equals("plate")) {
            List<String> vanilla = LIKE_VANILLA.get(material.name());
            if (vanilla != null) return ofBlocks(vanilla.stream().map(name -> ResourceLocation.withDefaultNamespace("block/" + name)));
            for (RockType rock : RockTypes.withPrismarine()) {
                if (rock.material().equals(material.name())) {
                    return ofBlocks(Arrays.stream(RockShape.values())
                            .map(shape -> GregTech.id("block/" + shape.path() + "/" + ResourceNames.toSnakeCase(rock.material()))));
                }
            }
        }
        return new PanelCover(designs.stream().map(design -> picturesOf(material, design)).toList(), false, false);
    }

    private static Cover ofBlocks(Stream<ResourceLocation> textures) {
        return new PanelCover(textures.map(CoverPicture::plain).map(List::of).toList(), false, true);
    }

    /** One layer in the colour of the material, and one on top that keeps its own. */
    private static List<CoverPicture> picturesOf(Material material, String block) {
        ResourceLocation texture = GregTech.id("block/material/" + ResourceNames.toSnakeCase(material.blockTextureSet()) + "/" + ResourceNames.toSnakeCase(block));
        return List.of(new CoverPicture(texture, material.colors().opaqueArgb(MatterState.SOLID), false), CoverPicture.plain(texture.withSuffix("_overlay")));
    }
}
