package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.block.misc.BarsType;
import gregtech.block.misc.SpikeType;
import gregtech.block.misc.portal.PortalKind;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTMiscBlocks;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;

/** Creates the recipes of spikes, bars, small portals, the lantern and the magic field absorber. */
final class MiscCrafting {
    private static final int MAGIC_CIRCUIT = 30311;
    private static final int BARS = 3;
    private static final Map<String, List<String>> GROUPS = Map.of(
            "AnyBlueSteel", List.of("BlueSteel", "MeteoricBlueSteel", "MeteoflameBlueSteel"),
            "AnyRedSteel", List.of("RedSteel", "MeteoricRedSteel", "MeteoflameRedSteel"));

    private MiscCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTMiscBlocks.spikes().forEach((type, spikes) -> {
            String material = type == SpikeType.COPPER ? MaterialGroup.COPPER.originalName() : type.material().name();
            add(files, spikes.wall().getId(), spikes(material, "BTB", "TPT", "BTB"));
            add(files, spikes.block().getId(), spikes(material, "TBT", "BPB", "TBT"));
            turn(files, spikes.block().getId(), spikes.falling().getId());
            turn(files, spikes.falling().getId(), spikes.block().getId());
        });
        GTMiscBlocks.bars().forEach((type, bars) -> ShapedRecipe.add(files, bars.getId(),
                new ShapedRecipe("BBB", type == BarsType.WOOD ? "r v" : "h w", "BBB").with('B', part("stick", type.material().name())).makes(bars.getId(), BARS)));

        add(files, GTMiscBlocks.miniPortals().get(PortalKind.NETHER).getId(), new ShapedRecipe("OOO", "OsO", "OOO").with('O', part("stickLong", "Obsidian")));
        add(files, GTMiscBlocks.miniPortals().get(PortalKind.END).getId(), new ShapedRecipe("ESE", "STS", "ESE")
                .with('E', item(Items.ENDER_EYE)).with('S', part("stickLong", "Endstone")).with('T', item(Items.GHAST_TEAR)));
        // Those of the original had a face already when they grew.
        JsonArray pumpkin = new JsonArray();
        pumpkin.add(item(Items.CARVED_PUMPKIN));
        pumpkin.add(item(Items.PUMPKIN));
        add(files, GTMiscBlocks.GREG_O_LANTERN.getId(), new ShapedRecipe("Pk", "T ").with('P', pumpkin).with('T', item(Items.TORCH)));
        OldItems.find(OldItems.TECHNOLOGICAL, MAGIC_CIRCUIT).stream().findFirst().ifPresent(circuit -> add(files, GTMiscBlocks.MAGIC_FIELD_ABSORBER.getId(),
                new ShapedRecipe("WOW", "LBL", "CMC").with('W', part("wireFine", "Gold")).with('O', part("plate", "Obsidian")).with('L', part("gem", "Lapis"))
                        .with('B', item(Items.BEACON)).with('C', item(circuit)).with('M', part("casingMachine", "Palladium"))));
    }

    private static ShapedRecipe spikes(String material, String... pattern) {
        return new ShapedRecipe(pattern).with('B', part("toolHeadSword", material)).with('T', part("screw", material)).with('P', part("plate", material));
    }

    private static void turn(Map<ResourceLocation, String> files, ResourceLocation from, ResourceLocation to) {
        ShapedRecipe.add(files, to.withSuffix("_turned"), ShapedRecipe.shapeless(to, 1, ShapedRecipe.item(from)));
    }

    /** None of these work mirrored. */
    private static void add(Map<ResourceLocation, String> files, ResourceLocation id, ShapedRecipe recipe) {
        ShapedRecipe.add(files, id, recipe.makesExactly(id, 1));
    }

    /** Groups of metals that no tag has. */
    private static JsonElement part(String form, String material) {
        List<String> group = GROUPS.get(material);
        if (group == null) return tag(form, material);
        JsonArray any = new JsonArray();
        group.forEach(member -> any.add(tag(form, member)));
        return any;
    }

    private static JsonObject tag(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item));
    }
}
