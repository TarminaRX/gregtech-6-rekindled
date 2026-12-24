package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTrees;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Map;

/** Creates the recipes of coagulators, autoclaves and generifiers, and of what is made of rubber and resin. */
final class RubberCrafting {
    private static final String MACHINE_METAL = "StainlessSteel";
    /** Soft enough for a knife to cut a ring out of a plate. */
    private static final List<String> SOFT_PLATES = List.of("Rubber", "Wax", "WaxAmnesic", "WaxBee", "WaxMagic", "WaxParaffin",
            "WaxPlant", "WaxRefractory", "WaxSoulful");

    private RubberCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addMachine(files, "coagulator", new ShapedRecipe("S S", "hMw", "SdS")
                .with('S', metal("screw")).with('M', metal("casingMachine")));
        addMachine(files, "generifier", new ShapedRecipe("ChC", "CMC", "CwC")
                .with('C', metal("casingSmall")).with('M', metal("casingMachine")));
        addMachine(files, "autoclave", new ShapedRecipe("CwC", "PMP", "GPG")
                .with('C', metal("casingSmall")).with('P', metal("pipeSmall")).with('G', metal("gearGtSmall"))
                .with('M', metal("casingMachineQuadruple")));
        SOFT_PLATES.forEach(material -> addRing(files, material));
        addResinAndSticks(files);
    }

    private static void addMachine(Map<ResourceLocation, String> files, String name, ShapedRecipe recipe) {
        ResourceLocation id = GTMachines.basicMachines(name).getFirst().getId();
        ShapedRecipe.add(files, id, recipe.makes(id, 1));
    }

    private static void addRing(Map<ResourceLocation, String> files, String material) {
        MaterialForm ring = MaterialCatalog.get().form("ring");
        ResourceLocation id = GregTech.id(ResourceNames.itemPath(ring, MaterialCatalog.get().material(material)));
        ShapedRecipe.add(files, id, new ShapedRecipe("k", "X").with('X', part("plate", material)).makes(id, 1));
    }

    /** Resin burns and sticks, and any sapling has a stick in it. */
    private static void addResinAndSticks(Map<ResourceLocation, String> files) {
        JsonObject resin = ShapedRecipe.tag(TreeData.RESIN);
        ShapedRecipe.add(files, GregTech.id("torch_from_resin"), new ShapedRecipe("R", "S")
                .with('R', resin).with('S', part("stick", "AnyWood")).makes(vanilla("torch"), 4));
        ShapedRecipe.add(files, GregTech.id("sticky_piston_from_resin"), new ShapedRecipe("R", "P")
                .with('R', resin).with('P', ShapedRecipe.item(vanilla("piston"))).makes(vanilla("sticky_piston"), 1));
        ShapedRecipe.add(files, GTTrees.SAP_BAG.getId(), new ShapedRecipe("SSS", "LsL", "LLL")
                .with('S', part("stick", "AnyWood")).with('L', ShapedRecipe.tag(Tags.Items.LEATHERS.location())).makes(GTTrees.SAP_BAG.getId(), 1));
        JsonObject saplings = ShapedRecipe.tag(ItemTags.SAPLINGS.location());
        ShapedRecipe.add(files, GregTech.id("stick_from_sapling_with_saw"),
                new ShapedRecipe("s", "X").with('X', saplings).makes(vanilla("stick"), 1));
        ShapedRecipe.add(files, GregTech.id("stick_from_sapling_with_knife"),
                new ShapedRecipe("k", "X").with('X', saplings).makes(vanilla("stick"), 1));
    }

    private static JsonObject metal(String form) {
        return part(form, MACHINE_METAL);
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static ResourceLocation vanilla(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }
}
