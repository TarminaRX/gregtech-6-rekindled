package gregtech.resource;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the recipes that shape ingots into hammer heads. */
public final class ToolData {
    private static final MaterialForm INGOT = MaterialCatalog.get().form("ingot");

    private ToolData() {}

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        MaterialForm headForm = GTTools.HARD_HAMMER_HEAD;
        hammerHeadMaterials().forEach(material -> {
            ResourceLocation head = GTMaterialItems.find(headForm, material).orElseThrow().getId();
            HammerCrafting.add(files, GregTech.id(ResourceNames.itemPath(headForm, material)), HammerCrafting.shaped(
                    HammerCrafting.materialItem(INGOT, material), head, "XX ", "XXh", "XX "));
        });
        return files;
    }

    /** The materials whose ingots can be hammered into a hammer head. */
    static Stream<Material> hammerHeadMaterials() {
        return GTMaterialItems.all().get(GTTools.HARD_HAMMER_HEAD).keySet().stream()
                .filter(material -> material.toolTypes() > 0)
                .filter(material -> Stream.of(MaterialTags.ANTIMATTER, MaterialTags.COATED, MaterialTags.WOOD,
                        MaterialTags.BOUNCY, MaterialTags.STRETCHY).noneMatch(material::hasTag))
                .filter(ToolData::hasIngot);
    }

    private static boolean hasIngot(Material material) {
        return GTMaterialItems.find(INGOT, material).isPresent() || MaterialItemLookup.find(INGOT, material).isPresent();
    }
}
