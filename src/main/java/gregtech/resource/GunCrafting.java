package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.projectile.ProjectileForm;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.gun.GunType;
import gregtech.tool.gun.Guns;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Creates the recipes of guns and arrows. See the original's {@code Loader_Tools}, {@code Loader_Recipes_Vanilla} and {@code Loader_OreProcessing}.
 */
final class GunCrafting {
    /** Guns are made of what makes good tools, but neither of wood nor of anything bouncy or stretchy. */
    static final Predicate<Material> GUN = material -> !material.isReplaced() && !material.hasTag(MaterialTags.ANTIMATTER) && material.toolTypes() >= 2
            && !material.name().equals("Wood") && !material.hasTag(MaterialTags.BOUNCY) && !material.hasTag(MaterialTags.STRETCHY);
    /** The original makes guns of every material that has wrench heads. */
    private static final String RELATED_FORM = "toolHeadWrench";
    /** What the original calls "AnyPlastic". No tags exist for tiny plates of it. */
    private static final List<String> PLASTICS = List.of("Teflon", "PVC", "Bakelite", "HardPlastic", "Plastic");
    /** Up to four empty arrows and a piece of flint make as many arrows of vanilla. */
    private static final int MOST_VANILLA_ARROWS = 4;

    private final Map<ResourceLocation, String> files;

    private GunCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        GunCrafting crafting = new GunCrafting(files);
        for (GunType type : GunType.values()) crafting.addGuns(type);
        crafting.addEmptyArrows();
        crafting.addArrowHeads(ProjectileForm.WOODEN_ARROW);
        crafting.addArrowHeads(ProjectileForm.PLASTIC_ARROW);
    }

    private void addGuns(GunType type) {
        ResourceLocation gun = Guns.of(type).getId();
        for (Material material : MaterialCatalog.get().materials()) {
            if (!GUN.test(material) || MaterialItemLookup.find(form(RELATED_FORM), material).isEmpty()) continue;
            Optional<JsonObject> plate = ShapedRecipe.materialItem(form("plateCurved"), material);
            Optional<JsonObject> screw = ShapedRecipe.materialItem(form("screw"), material);
            if (plate.isEmpty() || screw.isEmpty()) continue;
            ShapedRecipe shape = new ShapedRecipe(type.pattern()).with('X', plate.get()).with('T', screw.get())
                    .with('H', ShapedRecipe.tag(MaterialItemTags.tagOf(form("stick"), material.handleMaterial())))
                    .with('V', ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(Items.FLINT)));
            JsonObject recipe = shape.makesTool(gun, material.name(), material.handleMaterial());
            recipe.addProperty("type", GTTools.EXACT_SHAPED_SERIALIZER.getId().toString());
            ShapedRecipe.add(files, gun.withSuffix("/" + ResourceNames.toSnakeCase(material.name())), recipe);
        }
    }

    /** Arrows without heads, and the way back and forth to those of vanilla. */
    private void addEmptyArrows() {
        ResourceLocation wooden = emptyArrow(ProjectileForm.WOODEN_ARROW);
        ResourceLocation plastic = emptyArrow(ProjectileForm.PLASTIC_ARROW);
        JsonObject feather = ShapedRecipe.tag(Tags.Items.FEATHERS.location());
        JsonObject woodenStick = ShapedRecipe.tag(MaterialItemTags.tagOf(form("stick"), "AnyWood"));
        JsonObject plasticStick = ShapedRecipe.tag(MaterialItemTags.tagOf(form("stick"), "AnyPlastic"));
        JsonArray plasticPlate = new JsonArray();
        PLASTICS.forEach(name -> ShapedRecipe.materialItem(form("plateTiny"), MaterialCatalog.get().material(name)).ifPresent(plasticPlate::add));
        ShapedRecipe.add(files, wooden.withSuffix("_from_feather"), new ShapedRecipe(" S", "F ").with('S', woodenStick).with('F', feather).makes(wooden, 1));
        ShapedRecipe.add(files, plastic.withSuffix("_from_feather"), new ShapedRecipe(" S", "F ").with('S', plasticStick).with('F', feather).makes(plastic, 1));
        ShapedRecipe.add(files, wooden.withSuffix("_from_plastic"), new ShapedRecipe("PS", "sP").with('S', woodenStick).with('P', plasticPlate).makes(wooden, 1));
        ShapedRecipe.add(files, plastic.withSuffix("_from_plastic"), new ShapedRecipe("PS", "sP").with('S', plasticStick).with('P', plasticPlate).makes(plastic, 1));

        ResourceLocation vanilla = BuiltInRegistries.ITEM.getKey(Items.ARROW);
        JsonObject flint = ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(Items.FLINT));
        for (int count = 1; count <= MOST_VANILLA_ARROWS; count++) {
            JsonElement[] ingredients = new JsonElement[count + 1];
            ingredients[0] = flint;
            for (int i = 1; i <= count; i++) ingredients[i] = ShapedRecipe.item(wooden);
            ShapedRecipe.add(files, GregTech.id("arrow_from_" + count + "_headless"), ShapedRecipe.shapeless(vanilla, count, ingredients));
        }
        ShapedRecipe.add(files, wooden.withSuffix("_from_arrow"), ShapedRecipe.shapeless(wooden, 1, ShapedRecipe.item(vanilla)));
    }

    /** A head goes onto an arrow without one, of every material. */
    private void addArrowHeads(ProjectileForm arrows) {
        JsonObject empty = ShapedRecipe.item(emptyArrow(arrows));
        for (Material material : MaterialCatalog.get().materials()) {
            if (material.hasTag(MaterialTags.ANTIMATTER) || material.name().equals(ProjectileForm.EMPTY)) continue;
            Optional<ResourceLocation> arrow = MaterialItemLookup.find(arrows.form(), material).map(BuiltInRegistries.ITEM::getKey);
            Optional<JsonObject> head = ShapedRecipe.materialItem(form("toolHeadArrow"), material);
            if (arrow.isEmpty() || head.isEmpty()) continue;
            ShapedRecipe.add(files, arrow.get(), ShapedRecipe.shapeless(arrow.get(), 1, head.get(), empty));
        }
    }

    private static ResourceLocation emptyArrow(ProjectileForm arrows) {
        return MaterialItemLookup.find(arrows.form(), MaterialCatalog.get().material(ProjectileForm.EMPTY)).map(BuiltInRegistries.ITEM::getKey).orElseThrow();
    }

    private static MaterialForm form(String name) {
        return MaterialCatalog.get().form(name);
    }
}
