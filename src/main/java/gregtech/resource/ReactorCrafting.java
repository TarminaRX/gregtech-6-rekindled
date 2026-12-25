package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTReactors;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.neoforge.common.Tags;

import java.util.Map;

/**
 * Creates the recipes of the reactor core, geiger counters and the suit against radiation. None of the patterns works mirrored.
 *
 * <p>Machines make the rods. The core for a single rod has no recipe, because the original's settings leave it out.
 */
final class ReactorCrafting {
    private static final int STRONG_PISTON = 12064;
    private static final int ALUMINIUM_CELL = 32610;

    private ReactorCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        OldItems.find(OldItems.TECHNOLOGICAL, STRONG_PISTON).stream().findFirst().ifPresent(piston -> add(files, GTReactors.LARGE_CORE.getId(),
                new ShapedRecipe("PCP", "CMC", "PCP").with('M', part("casingMachineDense", "Lead")).with('C', ShapedRecipe.tag(CircuitTags.atLeast(5)))
                        .with('P', ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(piston)))));
        // Nobody has made capsule cells yet. Until then there is no recipe for the counter.
        OldItems.find(OldItems.MACHINES, ALUMINIUM_CELL).stream().findFirst().ifPresent(cell -> add(files, GTReactors.EMPTY_GEIGER_COUNTER.getId(),
                new ShapedRecipe("TXT", "PCP", "TdT").with('X', ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(cell))).with('P', part("plate", "Aluminium"))
                        .with('T', part("screw", "Aluminium")).with('C', ShapedRecipe.tag(CircuitTags.atLeast(1)))));
        ResourceLocation sensor = GTReactors.GEIGER_SENSOR.getId();
        add(files, sensor, new ShapedRecipe("WGW", "YXY", "WPW").with('W', part("wireFine", "RedAlloy")).with('G', ShapedRecipe.tag(Tags.Items.GLASS_BLOCKS_COLORLESS.location()))
                .with('Y', part("plateDouble", "Lead")).with('X', ShapedRecipe.item(GTReactors.GEIGER_COUNTER.getId())).with('P', part("plateDouble", "TinAlloy")));
        // A sensor alone in the grid forgets what it was set to.
        ShapedRecipe.add(files, sensor.withSuffix("_reset"), ShapedRecipe.shapeless(sensor, 1, ShapedRecipe.item(sensor)));

        addSuit(files, ArmorItem.Type.HELMET, new ShapedRecipe("LLL", "LGL", "x M").with('G', ShapedRecipe.tag(Tags.Items.GLASS_PANES.location())));
        addSuit(files, ArmorItem.Type.CHESTPLATE, new ShapedRecipe("LxL", "LLL", "LLL"));
        addSuit(files, ArmorItem.Type.LEGGINGS, new ShapedRecipe("LLL", "LxL", "LML"));
        addSuit(files, ArmorItem.Type.BOOTS, new ShapedRecipe("LML", "LxL"));
    }

    private static void addSuit(Map<ResourceLocation, String> files, ArmorItem.Type piece, ShapedRecipe recipe) {
        recipe.with('L', part("plate", "Lead"));
        if (piece != ArmorItem.Type.CHESTPLATE) recipe.with('M', ShapedRecipe.tag(GTTools.usableAs("magnifying_glass").location()));
        add(files, GTReactors.radiationSuit().get(piece).getId(), recipe);
    }

    private static void add(Map<ResourceLocation, String> files, ResourceLocation id, ShapedRecipe recipe) {
        ShapedRecipe.add(files, id, recipe.makesExactly(id, 1));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
