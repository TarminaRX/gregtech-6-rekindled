package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.button.AdvancedButtonBlock;
import gregtech.machine.button.ButtonDesign;
import gregtech.machine.sensor.ScannerItem;
import gregtech.machine.sensor.SensorBlock;
import gregtech.registry.GTSensors;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Creates the models and names of sensors, instruments and the advanced button.
 *
 * <p>The numbers on a sensor are drawn by {@code gregtech.client}. All other texts are in {@code assets/gregtech_sensors/lang}.
 */
final class SensorAssets {
    private static final String BUTTON_TEXTURES = "block/machine/advanced_button/";

    private SensorAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTSensors.sensors().values().forEach(sensor -> {
            addSensor(files, sensor);
            names.addProperty(sensor.get().getDescriptionId(), sensor.get().definition().displayName());
        });
        addButton(files);
        names.addProperty(GTSensors.BUTTON.get().getDescriptionId(), GTSensors.BUTTON.get().definition().displayName());
        List.of(GTSensors.ELECTROMETER, GTSensors.TACHOMETER, GTSensors.DEBUG_SCANNER).forEach(item ->
                GeneratedPack.addJson(files, item.getId().withPrefix("models/item/"), GeneratedPack.flatItemModel(item.getId().withPrefix("item/"))));
        addScanner(files);
        GeneratedPack.addEnglishNames(files, names);
    }

    // Sensors

    /** Also for the geiger counter, which is registered elsewhere. */
    static void addSensor(Map<ResourceLocation, String> files, DeferredBlock<? extends SensorBlock> sensor) {
        ResourceLocation base = sensor.getId().withPrefix("block/");
        JsonObject variants = new JsonObject();
        for (Direction front : Direction.values()) {
            ResourceLocation model = base.withSuffix("/" + front.getName());
            GeneratedPack.addJson(files, model.withPrefix("models/"), panel(front, "block/machine/sensor/" + sensor.get().type().path() + "/"));
            variants.add("facing=" + front.getName(), ReactorAssets.reference("model", model));
        }
        CrucibleAssets.addBlock(files, sensor, variants, base.withSuffix("/" + Direction.NORTH.getName()));
    }

    private static JsonObject panel(Direction front, String folder) {
        ModelBox panel = ReactorAssets.plateAt(front.getOpposite(), EnumSet.allOf(Direction.class));
        ModelBox display = ReactorAssets.plateAt(front.getOpposite(), EnumSet.of(front));
        JsonArray elements = new JsonArray();
        elements.add(panel.element(side -> side == front ? "#front" : side == front.getOpposite() ? "#back" : "#side", false, false));
        elements.add(display.element(side -> "#overlay", false, false));
        JsonObject textures = new JsonObject();
        for (String part : new String[] {"front", "back", "side", "overlay"}) textures.addProperty(part, GregTech.id(folder + part).toString());
        textures.addProperty("particle", "#back");
        JsonObject model = ReactorAssets.blockModel(elements);
        model.add("textures", textures);
        return model;
    }

    // Instruments

    /** Its battery can be seen from outside. */
    private static void addScanner(Map<ResourceLocation, String> files) {
        ResourceLocation scanner = GTSensors.SCANNER.getId();
        JsonArray overrides = new JsonArray();
        for (int charge = 1; charge <= ScannerItem.CHARGES; charge++) {
            ResourceLocation model = scanner.withPrefix("item/").withSuffix("/" + charge);
            GeneratedPack.addJson(files, model.withPrefix("models/"), GeneratedPack.flatItemModel(model));
            JsonObject predicate = new JsonObject();
            // A little less than the exact value, because fractions are never quite exact.
            predicate.addProperty(GregTech.id("charge").toString(), (charge - 0.5F) / ScannerItem.CHARGES);
            JsonObject override = ReactorAssets.reference("model", model);
            override.add("predicate", predicate);
            overrides.add(override);
        }
        JsonObject item = ReactorAssets.reference("parent", scanner.withPrefix("item/").withSuffix("/1"));
        item.add("overrides", overrides);
        GeneratedPack.addJson(files, scanner.withPrefix("models/item/"), item);
    }

    // The button

    private static void addButton(Map<ResourceLocation, String> files) {
        ResourceLocation base = GTSensors.BUTTON.getId().withPrefix("block/");
        JsonObject variants = new JsonObject();
        for (int index = 0; index < ButtonDesign.count(); index++) {
            ButtonDesign design = ButtonDesign.of(index);
            for (boolean isLit : new boolean[] {false, true}) {
                for (Direction front : Direction.values()) {
                    ResourceLocation model = base.withSuffix("/" + index + (isLit ? "_lit/" : "/") + front.getName());
                    GeneratedPack.addJson(files, model.withPrefix("models/"), button(front, design, isLit ? "on" : "off"));
                    variants.add("%s=%d,%s=%s,%s=%s".formatted(AdvancedButtonBlock.DESIGN.getName(), index, AdvancedButtonBlock.FACING.getName(), front.getName(),
                            AdvancedButtonBlock.LIT.getName(), isLit), ReactorAssets.reference("model", model));
                }
            }
        }
        CrucibleAssets.addBlock(files, GTSensors.BUTTON, variants, base.withSuffix("/0/" + Direction.NORTH.getName()));
    }

    /** Up to four layers. Only two of them glow, and only two have the colour of the metal. */
    private static JsonObject button(Direction front, ButtonDesign design, String state) {
        ModelBox box = buttonAt(front);
        String folder = BUTTON_TEXTURES + design.group() + "/" + design.number() + "/";
        String own = folder + "colored_" + state;
        JsonObject textures = new JsonObject();
        textures.addProperty("colored", GregTech.id(exists(own) ? own : BUTTON_TEXTURES + "colored_" + state).toString());
        textures.addProperty("overlay", GregTech.id(BUTTON_TEXTURES + "overlay").toString());
        textures.addProperty("particle", "#colored");
        JsonArray elements = new JsonArray();
        elements.add(box.element(side -> "#colored", true, false));
        elements.add(box.element(side -> "#overlay", false, false));
        for (String layer : new String[] {"glowing", "glowverlay"}) {
            String picture = folder + layer + "_" + state;
            // The importer leaves out empty pictures.
            if (!exists(picture)) continue;
            textures.addProperty(layer, GregTech.id(picture).toString());
            elements.add(box.element(side -> "#" + layer, layer.equals("glowing"), true));
        }
        JsonObject model = ReactorAssets.blockModel(elements);
        model.add("textures", textures);
        return model;
    }

    private static ModelBox buttonAt(Direction front) {
        return switch (front) {
            case DOWN -> new ModelBox(4, 14, 4, 12, 16, 12, ModelBox.ALL);
            case UP -> new ModelBox(4, 0, 4, 12, 2, 12, ModelBox.ALL);
            case NORTH -> new ModelBox(4, 4, 14, 12, 12, 16, ModelBox.ALL);
            case SOUTH -> new ModelBox(4, 4, 0, 12, 12, 2, ModelBox.ALL);
            case WEST -> new ModelBox(14, 4, 4, 16, 12, 12, ModelBox.ALL);
            case EAST -> new ModelBox(0, 4, 4, 2, 12, 12, ModelBox.ALL);
        };
    }

    private static boolean exists(String texture) {
        return SensorAssets.class.getResource("/assets/" + GregTech.MOD_ID + "/textures/" + texture + ".png") != null;
    }
}
