package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.AxleSize;
import gregtech.machine.rotation.AxleType;
import gregtech.machine.rotation.GearboxBlock;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTBottles;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTRotation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.HashMap;
import java.util.Map;

/**
 * Creates the drops, mining tags and recipes of turbines, axles, gearboxes and everything else that turns.
 *
 * <p>Four wooden things have no recipe, because their wood does not exist yet: the gearbox, the transformer and the
 * rotation engine take treated planks, and the huge axle a beam.
 */
final class RotationData {
    private static final String WOOD = "WoodTreated";
    /** Materials up to this quality can be greased with cooking oil. */
    private static final int EARLY_QUALITY = 2;
    /** Its quality is no better than that of bronze, but it needs real lubricant all the same. */
    private static final String STEEL = "Steel";

    /** What the letter S stands for. A huge axle of metal is twice as heavy as a large one. */
    private static final Map<AxleSize, String> AXLE_PARTS = Map.of(
            AxleSize.SMALL, "stick", AxleSize.MEDIUM, "stickLong", AxleSize.LARGE, "ingotDouble", AxleSize.HUGE, "ingotQuadruple");

    /** A gearbox keeps its gears. */
    private static final String GEARBOX_DROPS = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%s",
                  "functions": [{"function": "minecraft:copy_components", "source": "block_entity", "include": ["%s"]}]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private RotationData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        addLubricants(files);
        addTags(files);
        GTRotation.all().forEach((machine, block) -> GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"),
                block.get() instanceof GearboxBlock
                        ? JsonParser.parseString(GEARBOX_DROPS.formatted(block.getId(), GTDataComponents.GEARS.getId())).getAsJsonObject()
                        : CasingData.dropsItself(block.getId())));

        GTRotation.axles().forEach(axle -> addAxle(files, axle.getId(), axle.get().type()));
        GTRotation.steamTurbines().forEach(turbine -> addTurbine(files, turbine));
        GTRotation.gearboxes().stream().filter(gearbox -> !isWooden(gearbox.get().definition()))
                .forEach(gearbox -> addGearbox(files, gearbox.getId(), gearbox.get().definition()));
        GTRotation.transformers().stream().filter(transformer -> !isWooden(transformer.get().definition()))
                .forEach(transformer -> addTransformer(files, transformer.getId(), transformer.get().definition()));
        GTRotation.rotationEngines().stream().filter(engine -> !isWooden(engine.get().definition()))
                .forEach(engine -> addEngine(files, engine.getId(), engine.get().definition()));
        String anyIron = MaterialGroup.IRON_OR_STEEL.originalName();
        ShapedRecipe.add(files, GTRotation.crank().getId(), new ShapedRecipe(" S ", "wGh", " R ")
                .with('S', part("stick", anyIron)).with('G', part("gearGt", anyIron)).with('R', part("stickLong", anyIron))
                .makes(GTRotation.crank().getId(), 1));
    }

    private static void addLubricants(Map<ResourceLocation, String> files) {
        JsonArray real = new JsonArray();
        real.add(GTBottles.lubricant().getId().toString());
        JsonArray early = new JsonArray();
        GTBottles.byFluid().values().forEach(bottle -> early.add(bottle.getId().toString()));
        GeneratedPack.addToTag(files, GTBottles.LUBRICANTS.location().withPrefix("tags/item/"), real);
        GeneratedPack.addToTag(files, GTBottles.EARLY_LUBRICANTS.location().withPrefix("tags/item/"), early);
    }

    private static void addTags(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        GTRotation.all().forEach((machine, block) -> {
            ResourceLocation tool = switch (machine.harvestTool()) {
                case "wrench" -> GregTech.id("machines/mined_with_wrench");
                case "axe" -> BlockTags.MINEABLE_WITH_AXE.location();
                case "pickaxe" -> BlockTags.MINEABLE_WITH_PICKAXE.location();
                default -> throw new IllegalStateException("Nothing that turns is picked up with " + machine.harvestTool());
            };
            tags.computeIfAbsent(tool, tag -> new JsonArray()).add(block.getId().toString());
            ToolLevels.tagOf(machine.harvestLevel()).ifPresent(level ->
                    tags.computeIfAbsent(level.location(), tag -> new JsonArray()).add(block.getId().toString()));
        });
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));
    }

    private static void addAxle(Map<ResourceLocation, String> files, ResourceLocation axle, AxleType type) {
        String material = materialOf(type.definition());
        ShapedRecipe recipe;
        if (!material.equals(WOOD)) {
            recipe = new ShapedRecipe("  S", " h ", "S f").with('S', part(AXLE_PARTS.get(type.size()), material));
        } else switch (type.size()) {
            case SMALL, MEDIUM -> recipe = new ShapedRecipe("  S", " r ", "S f").with('S', part(AXLE_PARTS.get(type.size()), WOOD));
            case LARGE -> recipe = new ShapedRecipe("  S", "SrS", "S f").with('S', part("stickLong", WOOD));
            default -> {
                return;
            }
        }
        ShapedRecipe.add(files, axle, recipe.makes(axle, 1));
    }

    /** The material in its name is that of the rotors. The rest is made of a common metal of about the same quality. */
    private static void addTurbine(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> turbine) {
        String material = materialOf(turbine.get().definition());
        ShapedRecipe.add(files, turbine.getId(), new ShapedRecipe("TwT", "GSG", "TMT")
                .with('T', part("rotor", rotorOf(turbine.get().definition())))
                .with('G', part("gearGt", material))
                .with('S', part("stickLong", material))
                .with('M', part("casingMachineDouble", material))
                .makes(turbine.getId(), 1));
    }

    private static String rotorOf(MachineDefinition turbine) {
        String name = turbine.displayName();
        String inBrackets = name.substring(name.indexOf('(') + 1, name.lastIndexOf(')'));
        return groupOf(MaterialCatalog.get().materials().stream()
                .filter(material -> !material.isReplaced() && material.displayName().equals(inBrackets))
                .map(Material::name).findFirst().orElseThrow());
    }

    private static void addGearbox(Map<ResourceLocation, String> files, ResourceLocation id, MachineDefinition gearbox) {
        ShapedRecipe.add(files, id, new ShapedRecipe("wAL", "AMA")
                .with('A', mediumAxle(gearbox))
                .with('M', part("casingMachine", materialOf(gearbox)))
                .with('L', lubricantFor(gearbox))
                .makes(id, 1));
    }

    private static void addTransformer(Map<ResourceLocation, String> files, ResourceLocation id, MachineDefinition transformer) {
        String material = materialOf(transformer);
        ShapedRecipe.add(files, id, new ShapedRecipe("ASL", "SGS", "MSA")
                .with('A', mediumAxle(transformer))
                .with('S', part("gearGtSmall", material))
                .with('G', part("gearGt", material))
                .with('M', part("casingMachineDouble", material))
                .with('L', lubricantFor(transformer))
                .makes(id, 1));
    }

    private static void addEngine(Map<ResourceLocation, String> files, ResourceLocation id, MachineDefinition engine) {
        String material = materialOf(engine);
        ShapedRecipe.add(files, id, new ShapedRecipe("SAS", "wML", "GAG")
                .with('A', mediumAxle(engine))
                .with('M', part("casingMachine", material))
                .with('S', part("gearGtSmall", material))
                .with('G', part("gearGt", material))
                .with('L', lubricantFor(engine))
                .makes(id, 1));
    }

    private static boolean isWooden(MachineDefinition machine) {
        return materialOf(machine).equals(WOOD);
    }

    private static JsonObject mediumAxle(MachineDefinition machine) {
        Material material = MaterialCatalog.get().material(machine.parameters().getString("gt.material"));
        return ShapedRecipe.item(GTRotation.axle(AxleSize.MEDIUM, material).getId());
    }

    private static JsonObject lubricantFor(MachineDefinition machine) {
        boolean isEarly = machine.harvestLevel() <= EARLY_QUALITY && !machine.parameters().getString("gt.material").equals(STEEL);
        return ShapedRecipe.tag((isEarly ? GTBottles.EARLY_LUBRICANTS : GTBottles.LUBRICANTS).location());
    }

    /** What its parts can be made of. */
    private static String materialOf(MachineDefinition machine) {
        return groupOf(machine.parameters().getString("gt.material"));
    }

    /** All kinds of steel are as good as steel itself. */
    private static String groupOf(String material) {
        return material.equals(STEEL) ? MaterialGroup.STEEL.originalName() : material;
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
