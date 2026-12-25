package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.extender.ExtenderBlock;
import gregtech.machine.extender.RelayBlock;
import gregtech.registry.GTExtenders;
import gregtech.registry.GTLogistics;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;
import java.util.function.Function;

/**
 * Creates the models and names of logistics wire, drum and covers, and of extenders, bridges and filters.
 *
 * <p>All other texts are in {@code assets/gregtech_logistics/lang}.
 */
final class LogisticsAssets {
    private static final ResourceLocation CUBE = GregTech.id("block/layered_cube");
    /** Items show their front and back, as in the original's default position. */
    private static final Direction ITEM_FRONT = Direction.UP;

    private LogisticsAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GeneratedPack.addJson(files, CUBE.withPrefix("models/"), cube());
        addWire(files, names);

        ResourceLocation drum = GTLogistics.DRUM.getId().withPrefix("block/");
        GeneratedPack.addJson(files, drum.withPrefix("models/"), model("logistics_tank", side -> side.getAxis().isHorizontal() ? "side" : side == Direction.UP ? "top" : "bottom"));
        addBlock(files, GTLogistics.DRUM, only(drum), drum);
        names.addProperty(GTLogistics.DRUM.get().getDescriptionId(), GTLogistics.DRUM.get().definition().displayName());

        GTExtenders.all().values().forEach(block -> {
            names.addProperty(block.get().getDescriptionId(), block.get().definition().displayName());
            addExtender(files, block);
        });
        GTLogistics.covers().forEach((entry, item) -> {
            names.addProperty(item.get().getDescriptionId(), entry.name());
            GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(item.getId().withPrefix("item/")));
        });
        GeneratedPack.addEnglishNames(files, names);
    }

    /** It draws itself like a pipe. Nothing colours it. */
    private static void addWire(Map<ResourceLocation, String> files, JsonObject names) {
        ResourceLocation model = GTLogistics.WIRE.getId().withPrefix("block/");
        GeneratedPack.addJson(files, model.withPrefix("models/"), JsonParser.parseString("""
                {
                  "parent": "minecraft:block/block",
                  "loader": "gregtech:pipe",
                  "render_type": "minecraft:solid",
                  "diameter": %d,
                  "glowing": false,
                  "textures": {"side": "%s", "open_end": "#side", "particle": "#side"}
                }""".formatted(GTLogistics.WIRE.get().diameter(), GregTech.id("block/machine/logistics_wire"))).getAsJsonObject());
        addBlock(files, GTLogistics.WIRE, only(model), model);
        names.addProperty(GTLogistics.WIRE.get().getDescriptionId(), GTLogistics.WIRE.get().definition().displayName());
    }

    private static void addExtender(Map<ResourceLocation, String> files, DeferredBlock<RelayBlock> block) {
        String textures = "extender/" + block.get().definition().parameters().getString("gt.texture");
        ResourceLocation base = block.getId().withPrefix("block/");
        if (!(block.get() instanceof ExtenderBlock)) {
            GeneratedPack.addJson(files, base.withPrefix("models/"), model(textures, side -> "side"));
            addBlock(files, block, only(base), base);
            return;
        }
        JsonObject variants = new JsonObject();
        for (Direction front : Direction.values()) {
            for (Direction second : Direction.values()) {
                ResourceLocation model = turned(base, front, second);
                GeneratedPack.addJson(files, model.withPrefix("models/"), model(textures, side -> side == front ? "in" : side == second ? "out" : "side"));
                variants.add("facing=" + front.getName() + ",second_facing=" + second.getName(), variant(model));
            }
        }
        addBlock(files, block, variants, turned(base, ITEM_FRONT, ITEM_FRONT.getOpposite()));
    }

    private static ResourceLocation turned(ResourceLocation base, Direction front, Direction second) {
        return base.withSuffix("/" + front.getName() + "_" + second.getName());
    }

    /** A layer in the colour of the material and one above it, with a picture for every side. */
    private static JsonObject cube() {
        ModelBox box = new ModelBox(0, 0, 0, 16, 16, 16, ModelBox.ALL);
        JsonArray elements = new JsonArray();
        elements.add(box.element(side -> "#colored_" + side.getName(), true, false));
        elements.add(box.element(side -> "#overlay_" + side.getName(), false, false));
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:cutout");
        model.add("elements", elements);
        return model;
    }

    private static JsonObject model(String folder, Function<Direction, String> pictureOf) {
        JsonObject textures = new JsonObject();
        for (String layer : new String[] {"colored", "overlay"}) {
            for (Direction side : Direction.values()) {
                textures.addProperty(layer + "_" + side.getName(), GregTech.id("block/machine/" + folder + "/" + layer + "/" + pictureOf.apply(side)).toString());
            }
        }
        textures.addProperty("particle", "#colored_north");
        JsonObject model = new JsonObject();
        model.addProperty("parent", CUBE.toString());
        model.add("textures", textures);
        return model;
    }

    private static JsonObject only(ResourceLocation model) {
        JsonObject variants = new JsonObject();
        variants.add("", variant(model));
        return variants;
    }

    private static JsonObject variant(ResourceLocation model) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        return variant;
    }

    private static void addBlock(Map<ResourceLocation, String> files, DeferredBlock<?> block, JsonObject variants, ResourceLocation itemModel) {
        CrucibleAssets.addBlock(files, block, variants, itemModel);
    }
}
