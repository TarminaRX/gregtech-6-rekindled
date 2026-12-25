package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.reactor.ReactorRodBlock;
import gregtech.machine.reactor.RodType.Kind;
import gregtech.registry.GTReactors;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumSet;
import java.util.Map;

/**
 * Creates the models and names of reactor cores and rods, geiger counters and the suit against radiation.
 *
 * <p>Rods and coolant inside a core, and the numbers on a sensor, are drawn by {@code gregtech.client}. All other texts are
 * in {@code assets/gregtech_reactors/lang}.
 */
final class ReactorAssets {
    private static final int BLOCK = 16;
    private static final int WALL = 2;
    private static final ResourceLocation CORE = GregTech.id("block/reactor/core");
    private static final ResourceLocation ROD = GregTech.id("block/reactor/rod");
    private static final ResourceLocation FUEL_ROD = GregTech.id("block/reactor/fuel_rod");
    private static final String SENSOR_TEXTURES = "block/machine/sensor/geiger_counter/";

    private ReactorAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GeneratedPack.addJson(files, CORE.withPrefix("models/"), coreShape());
        GTReactors.cores().forEach(core -> {
            addCore(files, core.getId());
            names.addProperty(core.get().getDescriptionId(), core.get().definition().displayName());
        });
        GeneratedPack.addJson(files, ROD.withPrefix("models/"), rod(false));
        GeneratedPack.addJson(files, FUEL_ROD.withPrefix("models/"), rod(true));
        GTReactors.rods().values().forEach(rod -> {
            ReactorRodBlock block = rod.get();
            ResourceLocation model = block.type().kind() == Kind.FUEL ? FUEL_ROD : ROD;
            CrucibleAssets.addBlock(files, rod, variants("", model), model);
            names.addProperty(block.getDescriptionId(), block.definition().displayName());
        });
        addSensor(files);
        names.addProperty(GTReactors.GEIGER_SENSOR.get().getDescriptionId(), GTReactors.GEIGER_SENSOR.get().definition().displayName());
        GTReactors.countersById().values().forEach(counter -> addItem(files, counter.getId()));
        GTReactors.radiationSuit().values().forEach(piece -> addItem(files, piece.getId()));
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addItem(Map<ResourceLocation, String> files, ResourceLocation item) {
        GeneratedPack.addJson(files, item.withPrefix("models/item/"), GeneratedPack.flatItemModel(item.withPrefix("item/")));
    }

    // Cores

    /** Six walls that can be seen from both sides, because there are windows in them. */
    private static JsonObject coreShape() {
        JsonArray elements = new JsonArray();
        for (Direction side : Direction.values()) {
            ModelBox wall = plateAt(side, EnumSet.of(side, side.getOpposite()));
            elements.add(wall.element(seen -> "#colored_" + side.getName(), true, false));
            elements.add(wall.element(seen -> "#overlay_" + side.getName(), false, false));
        }
        return blockModel(elements);
    }

    private static ModelBox plateAt(Direction side, EnumSet<Direction> visible) {
        return switch (side) {
            case DOWN -> new ModelBox(0, 0, 0, BLOCK, WALL, BLOCK, visible);
            case UP -> new ModelBox(0, BLOCK - WALL, 0, BLOCK, BLOCK, BLOCK, visible);
            case NORTH -> new ModelBox(0, 0, 0, BLOCK, BLOCK, WALL, visible);
            case SOUTH -> new ModelBox(0, 0, BLOCK - WALL, BLOCK, BLOCK, BLOCK, visible);
            case WEST -> new ModelBox(0, 0, 0, WALL, BLOCK, BLOCK, visible);
            case EAST -> new ModelBox(BLOCK - WALL, 0, 0, BLOCK, BLOCK, BLOCK, visible);
        };
    }

    private static void addCore(Map<ResourceLocation, String> files, ResourceLocation core) {
        JsonObject variants = new JsonObject();
        for (Direction front : Direction.values()) {
            for (Direction second : Direction.values()) {
                ResourceLocation model = coreModel(core, front, second);
                GeneratedPack.addJson(files, model.withPrefix("models/"), coreModel(core.getPath().substring("reactor/".length()), front, second));
                variants.add("facing=" + front.getName() + ",second_facing=" + second.getName(), reference("model", model));
            }
        }
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        GeneratedPack.addJson(files, core.withPrefix("blockstates/"), blockState);
        // Like the original's items, so that all windows can be seen.
        GeneratedPack.addJson(files, core.withPrefix("models/item/"), reference("parent", coreModel(core, Direction.DOWN, Direction.DOWN)));
    }

    private static ResourceLocation coreModel(ResourceLocation core, Direction front, Direction second) {
        return core.withPrefix("block/").withSuffix("/" + front.getName() + "_" + second.getName());
    }

    private static JsonObject coreModel(String folder, Direction front, Direction second) {
        JsonObject textures = new JsonObject();
        for (Direction side : Direction.values()) {
            String picture = side == front ? "face1" : side == second ? "face2" : side == Direction.DOWN ? "bottom" : side == Direction.UP ? "top" : "side1";
            for (String layer : new String[] {"colored", "overlay"}) {
                textures.addProperty(layer + "_" + side.getName(), GregTech.id("block/machine/reactor/" + folder + "/" + layer + "/" + picture).toString());
            }
        }
        textures.addProperty("particle", GregTech.id("block/machine/reactor/" + folder + "/colored/bottom").toString());
        JsonObject model = reference("parent", CORE);
        model.add("textures", textures);
        return model;
    }

    // Rods

    /** A bundle of tubes in a frame. Fuel glows. */
    private static JsonObject rod(boolean glows) {
        ModelBox box = new ModelBox(6, 0, 6, 10, BLOCK, 10, ModelBox.ALL);
        JsonArray elements = new JsonArray();
        elements.add(box.element(side -> side.getAxis().isVertical() ? "#colored_top" : "#colored_sides", true, glows));
        elements.add(box.element(side -> side.getAxis().isVertical() ? "#overlay_top" : "#overlay_sides", false, false));
        JsonObject textures = new JsonObject();
        for (String layer : new String[] {"colored", "overlay"}) {
            for (String part : new String[] {"top", "sides"}) textures.addProperty(layer + "_" + part, GregTech.id("block/machine/reactor/rod/" + layer + "/" + part).toString());
        }
        textures.addProperty("particle", "#overlay_sides");
        JsonObject model = blockModel(elements);
        model.add("textures", textures);
        return model;
    }

    // Sensor

    private static void addSensor(Map<ResourceLocation, String> files) {
        ResourceLocation base = GTReactors.GEIGER_SENSOR.getId().withPrefix("block/");
        JsonObject variants = new JsonObject();
        for (Direction front : Direction.values()) {
            ResourceLocation model = base.withSuffix("/" + front.getName());
            GeneratedPack.addJson(files, model.withPrefix("models/"), sensor(front));
            variants.add("facing=" + front.getName(), reference("model", model));
        }
        CrucibleAssets.addBlock(files, GTReactors.GEIGER_SENSOR, variants, base.withSuffix("/" + Direction.NORTH.getName()));
    }

    private static JsonObject sensor(Direction front) {
        ModelBox panel = plateAt(front.getOpposite(), EnumSet.allOf(Direction.class));
        ModelBox display = plateAt(front.getOpposite(), EnumSet.of(front));
        JsonArray elements = new JsonArray();
        elements.add(panel.element(side -> side == front ? "#front" : side == front.getOpposite() ? "#back" : "#side", false, false));
        elements.add(display.element(side -> "#overlay", false, false));
        JsonObject textures = new JsonObject();
        for (String part : new String[] {"front", "back", "side", "overlay"}) textures.addProperty(part, GregTech.id(SENSOR_TEXTURES + part).toString());
        textures.addProperty("particle", "#back");
        JsonObject model = blockModel(elements);
        model.add("textures", textures);
        return model;
    }

    private static JsonObject blockModel(JsonArray elements) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:cutout");
        model.add("elements", elements);
        return model;
    }

    private static JsonObject variants(String state, ResourceLocation model) {
        JsonObject variants = new JsonObject();
        variants.add(state, reference("model", model));
        return variants;
    }

    private static JsonObject reference(String key, ResourceLocation model) {
        JsonObject reference = new JsonObject();
        reference.addProperty(key, model.toString());
        return reference;
    }
}
