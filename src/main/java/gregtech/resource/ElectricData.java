package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.machine.MachineBlock;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.ElectricEngineBlock;
import gregtech.machine.electric.ElectricEngineProcess;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTElectric;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Creates the drops, tags and recipes of everything electric but wires.
 *
 * <p>{@link CircuitCrafting} has the recipes of solar panels and lasers. Batteries also take cells,
 * and lasers tubes of gas.
 */
final class ElectricData {
    private static final String COPPER = MaterialGroup.COPPER.originalName();
    private static final String ANNEALED_COPPER = "AnnealedCopper";
    /** From LV to IV, like all lists here. What a coil is wound of, and what is hot inside a heater. */
    private static final List<Wire> COILS = List.of(new Wire("wireGt01", COPPER), new Wire("wireGt02", COPPER),
            new Wire("wireGt04", ANNEALED_COPPER), new Wire("wireGt08", ANNEALED_COPPER), new Wire("wireGt16", ANNEALED_COPPER));
    private static final List<Wire> HEATING_WIRES = List.of(new Wire("wireGt01", COPPER), new Wire("wireGt02", "Constantan"),
            new Wire("wireGt04", "Kanthal"), new Wire("wireGt08", "Nichrome"), new Wire("wireGt16", "Carborundum"));
    private static final List<String> MAGNETS =
            List.of("IronMagnetic", "SteelMagnetic", "SteelMagnetic", "NeodymiumMagnetic", "NeodymiumMagnetic");
    private static final List<String> CABLES = List.of("Tin", COPPER, "Gold", "Aluminium", "Platinum");
    private static final List<String> PLATES = List.of("plate", "plateDouble", "plateTriple", "plateQuadruple", "plateQuintuple");
    /** The transformers up to this one still accept any copper. */
    private static final int LAST_SIMPLE_TRANSFORMER = 2;

    /** Keeps what the block entity knows, such as the charge of a battery. */
    static final String BATTERY_DROPS = """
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
    /** Only remembers how it is set if that is unusual, so that others stack. */
    static final String ENGINE_DROPS = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%1$s",
                  "functions": [{
                    "function": "minecraft:copy_state", "block": "%1$s", "properties": ["%2$s"],
                    "conditions": [{"condition": "minecraft:inverted", "term": {
                      "condition": "minecraft:block_state_property", "block": "%1$s", "properties": {"%2$s": "%3$d"}}}]
                  }]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private record Wire(String form, String material) {
        JsonObject ingredient() {
            return part(form, material);
        }
    }

    /** @param number place in the lists above */
    private record Tier(int number, MachineBlock block) {
        JsonObject part(String form) {
            return ElectricData.part(form, block.definition().parameters().getString("gt.material"));
        }
    }

    private ElectricData() {}

    /** Has to run after the other tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        addTags(files);
        GTElectric.machines().forEach(block -> GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"),
                CasingData.dropsItself(block.getId())));
        GTElectric.engines().forEach(engine -> addDrops(files, engine.getId(), ENGINE_DROPS.formatted(
                engine.getId(), ElectricEngineBlock.SETTING.getName(), ElectricEngineProcess.NORMAL_SETTING)));
        GTElectric.batteries().forEach(battery -> addDrops(files, battery.getId(),
                BATTERY_DROPS.formatted(battery.getId(), GTDataComponents.STORED_ENERGY.getId())));
        addRecipes(files);
    }

    static void addDrops(Map<ResourceLocation, String> files, ResourceLocation block, String table) {
        GeneratedPack.addJson(files, block.withPrefix("loot_table/blocks/"), JsonParser.parseString(table).getAsJsonObject());
    }

    private static void addTags(Map<ResourceLocation, String> files) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        GTElectric.machines().forEach(block -> addWrenchTags(tags, block));
        GTElectric.batteries().forEach(battery -> addToTag(tags, BlockTags.MINEABLE_WITH_PICKAXE.location(), battery.getId()));
        tags.forEach((tag, blocks) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/block/"), blocks));

        // Crystals are gems like any other.
        GTElectric.crystals().forEach((gem, crystal) -> {
            ResourceLocation tag = MaterialItemTags.tagOf(gem.form(), gem.material().name());
            GeneratedPack.addToTag(files, tag.withPrefix("tags/item/"), array(crystal.getId().toString()));
            GeneratedPack.addToTag(files, MaterialItemTags.tagOf(gem.form()).withPrefix("tags/item/"), array("#" + tag));
        });
    }

    /** For anything with a front, which a wrench of the right quality picks up. */
    static void addWrenchTags(Map<ResourceLocation, JsonArray> tags, DeferredBlock<? extends MachineBlock> block) {
        if (!block.get().definition().harvestTool().equals("wrench")) {
            throw new IllegalStateException("Not picked up with a wrench: " + block.get().definition().displayName());
        }
        addToTag(tags, GregTech.id("machines/mined_with_wrench"), block.getId());
        ToolLevels.tagOf(block.get().definition().harvestLevel()).ifPresent(level -> addToTag(tags, level.location(), block.getId()));
    }

    private static void addRecipes(Map<ResourceLocation, String> files) {
        addTiers(files, GTElectric.converters(ConverterKind.HEATER), tier -> new ShapedRecipe("SWS", "WMW", "SWd")
                .with('S', tier.part("screw")).with('W', HEATING_WIRES.get(tier.number).ingredient())
                .with('M', tier.part("casingMachineDouble")));
        addTiers(files, GTElectric.converters(ConverterKind.MOTOR), tier -> turning(tier, "SRS", "WMW", "SGd"));
        addTiers(files, GTElectric.converters(ConverterKind.DYNAMO), tier -> turning(tier, "SGS", "WMW", "SRd"));
        addTiers(files, GTElectric.engines(), tier -> new ShapedRecipe("PhP", "WRW", "PwP")
                .with('P', tier.part("plateTriple")).with('W', COILS.get(tier.number).ingredient())
                .with('R', part("stickLong", MAGNETS.get(tier.number))));
        addTiers(files, GTElectric.converters(ConverterKind.MAGNET), tier -> new ShapedRecipe("WxW", "WMW", "WwW")
                .with('W', COILS.get(tier.number).ingredient()).with('M', tier.part("casingMachine")));
        addTiers(files, GTElectric.converters(ConverterKind.COOLER), tier -> new ShapedRecipe("CSw", "PMP", "xSC")
                .with('C', part("cableGt01", CABLES.get(tier.number))).with('S', part(PLATES.get(tier.number), "Silicon"))
                .with('P', part(PLATES.get(tier.number), COPPER)).with('M', tier.part("casingMachine")));
        addTiers(files, GTElectric.converters(ConverterKind.TRANSFORMER), tier -> {
            String copper = tier.number <= LAST_SIMPLE_TRANSFORMER ? COPPER : ANNEALED_COPPER;
            return new ShapedRecipe("WPW", "CMx", "WPW")
                    .with('W', part("wireGt01", copper)).with('C', part("wireGt04", copper))
                    .with('P', part("plateDouble", MaterialGroup.IRON_OR_STEEL.originalName())).with('M', tier.part("casingMachine"));
        });
    }

    /** Motors and dynamos have the same parts, the other way round. */
    private static ShapedRecipe turning(Tier tier, String... pattern) {
        return new ShapedRecipe(pattern)
                .with('S', tier.part("screw")).with('G', tier.part("gearGt")).with('M', tier.part("casingMachineDouble"))
                .with('W', COILS.get(tier.number).ingredient()).with('R', part("stickLong", MAGNETS.get(tier.number)));
    }

    private static void addTiers(Map<ResourceLocation, String> files, List<? extends DeferredBlock<? extends MachineBlock>> tiers,
                                 Function<Tier, ShapedRecipe> recipe) {
        for (int number = 0; number < tiers.size(); number++) {
            ResourceLocation id = tiers.get(number).getId();
            ShapedRecipe.add(files, id, recipe.apply(new Tier(number, tiers.get(number).get())).makes(id, 1));
        }
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    static void addToTag(Map<ResourceLocation, JsonArray> tags, ResourceLocation tag, ResourceLocation block) {
        tags.computeIfAbsent(tag, name -> new JsonArray()).add(block.toString());
    }

    private static JsonArray array(String value) {
        JsonArray array = new JsonArray();
        array.add(value);
        return array;
    }
}
