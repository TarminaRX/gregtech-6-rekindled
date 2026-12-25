package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTReactors;
import gregtech.registry.GTSuits;
import gregtech.registry.GTTools;
import gregtech.suit.Protection;
import gregtech.suit.SuitItem;
import gregtech.suit.SuitKind;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Map;

/** Creates the models, names, tags and recipes of all suits but the one against radiation. */
final class SuitResources {
    private SuitResources() {}

    static void addAssetsTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        for (SuitKind kind : SuitKind.values()) {
            names.addProperty(SuitItem.tooltipKey(kind), kind.tooltip());
            GTSuits.suit(kind).forEach((piece, item) -> {
                names.addProperty(item.get().getDescriptionId(), kind.displayName(piece));
                GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
            });
        }
        GeneratedPack.addEnglishNames(files, names);
    }

    static void addDataTo(Map<ResourceLocation, String> files) {
        for (Protection protection : Protection.values()) {
            JsonArray pieces = new JsonArray();
            for (SuitKind kind : SuitKind.values()) {
                if (kind.protections().contains(protection)) GTSuits.suit(kind).values().forEach(item -> pieces.add(item.getId().toString()));
            }
            if (protection == Protection.RADIATION) GTReactors.radiationSuit().values().forEach(item -> pieces.add(item.getId().toString()));
            TagFiles.add(files, "tags/item/", protection.tag().location(), pieces);
        }
        GTSuits.PIECES.forEach(piece -> addRecipes(files, piece));
    }

    private static void addRecipes(Map<ResourceLocation, String> files, ArmorItem.Type piece) {
        add(files, SuitKind.INSECT, piece, 'Q', Items.BLACK_STAINED_GLASS_PANE);
        add(files, SuitKind.FROST, piece, 'Q', Items.BLACK_STAINED_GLASS_PANE);
        add(files, SuitKind.HEAT, piece, 'x', Items.BLACK_STAINED_GLASS_PANE);
        add(files, SuitKind.GAS, piece, 'Q', null);

        ResourceLocation universal = GTSuits.suit(SuitKind.UNIVERSAL).get(piece).getId();
        ShapedRecipe.add(files, universal, new ShapedRecipe("AMB", "CQD", "ExF")
                .with('A', suit(SuitKind.GAS, piece)).with('B', suit(SuitKind.INSECT, piece)).with('C', suit(SuitKind.FROST, piece))
                .with('D', suit(SuitKind.HEAT, piece)).with('E', ShapedRecipe.item(GTReactors.radiationSuit().get(piece).getId()))
                .with('F', item(GTSuits.chainmail(piece))).with('M', tool("magnifying_glass")).with('Q', tool("scissors")).makesExactly(universal, 1));
    }

    /** @param pane the window of the mask, or null for any */
    private static void add(Map<ResourceLocation, String> files, SuitKind kind, ArmorItem.Type piece, char cutter, Item pane) {
        ShapedRecipe recipe = new ShapedRecipe(pattern(piece, cutter));
        List<String> part = GTSuits.partOf(kind);
        recipe.with('A', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(part.getFirst()), part.getLast())));
        if (cutter == 'Q') recipe.with('Q', tool("scissors"));
        if (piece != ArmorItem.Type.CHESTPLATE) recipe.with('M', tool("magnifying_glass"));
        if (piece == ArmorItem.Type.HELMET) recipe.with('G', pane == null ? ShapedRecipe.tag(Tags.Items.GLASS_PANES.location()) : item(pane));
        ResourceLocation id = GTSuits.suit(kind).get(piece).getId();
        ShapedRecipe.add(files, id, recipe.makesExactly(id, 1));
    }

    /** The same for all suits. */
    private static List<String> pattern(ArmorItem.Type piece, char cutter) {
        return (switch (piece) {
            case HELMET -> List.of("AAA", "AGA", "c M");
            case CHESTPLATE -> List.of("AcA", "AAA", "AAA");
            case LEGGINGS -> List.of("AAA", "AcA", "AMA");
            default -> List.of("AMA", "AcA");
        }).stream().map(row -> row.replace('c', cutter)).toList();
    }

    private static JsonObject suit(SuitKind kind, ArmorItem.Type piece) {
        return ShapedRecipe.item(GTSuits.suit(kind).get(piece).getId());
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item));
    }

    private static JsonObject tool(String name) {
        return ShapedRecipe.tag(GTTools.usableAs(name).location());
    }
}
