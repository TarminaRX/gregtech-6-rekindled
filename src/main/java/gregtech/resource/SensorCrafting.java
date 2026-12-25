package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.machine.sensor.SensorType;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTComputers;
import gregtech.registry.GTSensors;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Map;

/**
 * Creates the recipes of sensors, instruments, the advanced button, and the switches for USB sticks and hard drives. None of
 * the patterns works mirrored. {@link ReactorCrafting} has the one of the geiger counter.
 */
final class SensorCrafting {
    private static final int LASER_SENSOR = 12141;
    private static final int EMITTER = 12124;
    private static final int SENSOR = 12144;
    private static final int STORAGE_PROCESSOR = 30503;
    private static final int CONVERSION_PROCESSOR = 30504;
    private static final int BATTERY = 14013;
    private static final int FIRST_CABLE = 32011;
    private static final int FIRST_STICK = 32001;
    private static final int USB_3 = 3;
    private static final int NEWEST_USB = 4;
    /** What the original calls "itemRedstone", as form and material. */
    private static final List<List<String>> REDSTONE = List.of(
            List.of("dust", "Redstone"), List.of("gem", "Redstone"), List.of("gemFlawless", "Redstone"), List.of("plateGem", "Redstone"),
            List.of("oreRaw", "Redstone"), List.of("dust", "Redstonia"), List.of("gem", "Redstonia"), List.of("plateGem", "Redstonia"));

    private final Map<ResourceLocation, String> files;

    private SensorCrafting(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        SensorCrafting crafting = new SensorCrafting(files);
        crafting.addSensors();
        crafting.addInstruments();
        crafting.addSwitches();
        ResourceLocation button = GTSensors.BUTTON.getId();
        crafting.add(button, new ShapedRecipe("dPT", "WLW", "TSw").with('W', part("wireFine", "RedAlloy")).with('L', part("wireFine", "Lumium"))
                .with('T', part("screw", "TinAlloy")).with('P', part("plateTiny", "TinAlloy")).with('S', part("springSmall", "TinAlloy")));
        crafting.addReset(button);
    }

    private void addSensors() {
        JsonElement clock = item(Items.CLOCK);
        JsonElement comparator = item(Items.COMPARATOR);
        JsonElement copperWire = part("wireFine", "AnyCopper");
        JsonElement stonePlate = item(Items.STONE_PRESSURE_PLATE);
        JsonElement goldPlate = item(Items.LIGHT_WEIGHTED_PRESSURE_PLATE);
        JsonElement ironPlate = item(Items.HEAVY_WEIGHTED_PRESSURE_PLATE);
        JsonArray quartz = new JsonArray();
        quartz.add(part("gem", "Quartz"));
        quartz.add(part("gem", "Glass"));
        JsonArray chest = new JsonArray();
        chest.add(item(Items.CHEST));
        chest.add(item(Items.TRAPPED_CHEST));

        addSensor(SensorType.THERMOMETER, redstone(), redstone(), item(GTTools.THERMOMETER.get()));
        addSensor(SensorType.LUMINOMETER, glass(), copperWire, part("plate", "Silicon"));
        addSensor(SensorType.CHRONOMETER, glass(), glass(), clock);
        addSensor(SensorType.GIBBLOMETER, tinPlate(), tinBolt(), quartz);
        addSensor(SensorType.KILO_GIBBLOMETER, tinPlate(), tinBolt(), part("gem", "AnyDiamond"));
        addSensor(SensorType.ITEMOMETER, chest, tinBolt(), goldPlate);
        addSensor(SensorType.STACKOMETER, chest, tinBolt(), ironPlate);
        addSensor(SensorType.FLUIDOMETER, item(Items.BUCKET), tinBolt(), stonePlate);
        addSensor(SensorType.BUCKETOMETER, item(Items.BUCKET), tinBolt(), goldPlate);
        addSensor(SensorType.KILO_BUCKETOMETER, item(Items.BUCKET), tinBolt(), ironPlate);
        addSensor(SensorType.LIGHT_WEIGHTOMETER, tinPlate(), tinBolt(), ShapedRecipe.tag(ItemTags.WOODEN_PRESSURE_PLATES.location()));
        addSensor(SensorType.MEDIUM_WEIGHTOMETER, tinPlate(), tinBolt(), stonePlate);
        addSensor(SensorType.HEAVY_WEIGHTOMETER, tinPlate(), tinBolt(), goldPlate);
        addSensor(SensorType.SUPER_HEAVY_WEIGHTOMETER, tinPlate(), tinBolt(), ironPlate);
        addSensor(SensorType.TPS_METER, glass(), clock, clock);
        addSensor(SensorType.PLAYER_COUNTER, glass(), comparator, stonePlate);
        addSensor(SensorType.PROGRESSMETER, glass(), comparator, part("gearGtSmall", "Brass"));
        addSensor(SensorType.ELECTROMETER, glass(), part("wireGt01", "AnyCopper"), item(GTSensors.ELECTROMETER.get()));
        addSensor(SensorType.TACHOMETER, glass(), part("gearGt", "Brass"), item(GTSensors.TACHOMETER.get()));
        addSensor(SensorType.LASEROMETER, glass(), copperWire, technological(LASER_SENSOR));
    }

    /** All of them are built around what they measure with. */
    private void addSensor(SensorType type, JsonElement top, JsonElement sides, JsonElement center) {
        ResourceLocation sensor = GTSensors.sensors().get(type).getId();
        add(sensor, new ShapedRecipe("WTW", "SXS", "WPW").with('W', part("wireFine", "RedAlloy")).with('P', tinPlate())
                .with('T', top).with('S', sides).with('X', center));
        addReset(sensor);
    }

    /** Alone in the grid it forgets what it was set to. */
    private void addReset(ResourceLocation item) {
        ShapedRecipe.add(files, item.withSuffix("_reset"), ShapedRecipe.shapeless(item, 1, ShapedRecipe.item(item)));
    }

    private void addInstruments() {
        add(GTSensors.ELECTROMETER.getId(), new ShapedRecipe("TXT", "PCP", "TdT").with('X', part("wireFine", "AnyCopper")).with('P', part("plate", "SteelGalvanized"))
                .with('T', part("screw", "SteelGalvanized")).with('C', ShapedRecipe.tag(CircuitTags.atLeast(1))));
        add(GTSensors.TACHOMETER.getId(), new ShapedRecipe("TXT", "PCP", "TdT").with('X', part("gearGtSmall", "Brass")).with('P', part("plate", "Brass"))
                .with('T', part("screw", "Brass")).with('C', redstone()));
        add(GTSensors.SCANNER.getId(), new ShapedRecipe("EXR", "CPU", "BXB").with('E', technological(EMITTER)).with('R', technological(SENSOR))
                .with('X', part("plate", "Chromium")).with('C', usb(FIRST_CABLE)).with('U', usb(FIRST_STICK)).with('P', technological(CONVERSION_PROCESSOR))
                .with('B', old(OldItems.MACHINES, BATTERY)));
    }

    private void addSwitches() {
        JsonElement cable = technological(FIRST_CABLE + USB_3 - 1);
        for (String pattern : new String[] {"UPU", "CPC"}) {
            ResourceLocation port = (pattern.equals("UPU") ? GTComputers.USB_SWITCH : GTComputers.HDD_SWITCH).getId();
            ShapedRecipe recipe = new ShapedRecipe(pattern, "TMT", "UdU").with('U', cable).with('P', technological(STORAGE_PROCESSOR))
                    .with('T', part("screw", "SteelGalvanized")).with('M', part("casingMachine", "SteelGalvanized"));
            add(port, pattern.contains("C") ? recipe.with('C', ShapedRecipe.tag(CircuitTags.atLeast(3))) : recipe);
        }
    }

    private void add(ResourceLocation item, ShapedRecipe recipe) {
        ShapedRecipe.add(files, item, recipe.makesExactly(item, 1));
    }

    // Ingredients

    private static JsonElement tinPlate() {
        return part("plateDouble", "TinAlloy");
    }

    private static JsonElement tinBolt() {
        return part("bolt", "TinAlloy");
    }

    private static JsonElement glass() {
        return ShapedRecipe.tag(Tags.Items.GLASS_BLOCKS_COLORLESS.location());
    }

    private static JsonElement redstone() {
        MaterialCatalog catalog = MaterialCatalog.get();
        JsonArray redstone = new JsonArray();
        for (List<String> kind : REDSTONE) ShapedRecipe.materialItem(catalog.form(kind.getFirst()), catalog.material(kind.getLast())).ifPresent(redstone::add);
        return redstone;
    }

    private static JsonElement part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    /** That of USB 3.0 or a newer one. */
    private static JsonElement usb(int first) {
        JsonArray versions = new JsonArray();
        for (int version = USB_3; version <= NEWEST_USB; version++) versions.add(technological(first + version - 1));
        return versions;
    }

    private static JsonElement technological(int number) {
        return old(OldItems.TECHNOLOGICAL, number);
    }

    private static JsonObject old(String name, int number) {
        return item(OldItems.find(name, number).stream().findFirst().orElseThrow(() -> new IllegalStateException("There is no " + name + " " + number)));
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(item));
    }
}
