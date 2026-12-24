package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.tank.BarrelBlock;
import gregtech.machine.tank.MeasuringPotBlock;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTanks;
import gregtech.registry.GTDataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;

/**
 * Creates the drops, recipes and mining tags of barrels, taps, funnels and measuring pots.
 *
 * <p>Wooden barrels take glue, and taps and funnels of metal a small bending cylinder. Neither exists yet, so they have
 * no recipe. The plastic canister never had one.
 */
final class TankData {
    /** Barrels and measuring pots keep what is in them. */
    private static final String LOOT_TABLE = """
            {
              "type": "minecraft:block",
              "pools": [{
                "rolls": 1,
                "entries": [{
                  "type": "minecraft:item",
                  "name": "%s",
                  "functions": [{
                    "function": "minecraft:copy_components",
                    "source": "block_entity",
                    "include": ["%s", "%s", "%s"]
                  }]
                }],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
              }]
            }""";

    private TankData() {}

    /** Has to run after the other block tags were created, because it adds to some of them. */
    static void addTo(Map<ResourceLocation, String> files) {
        JsonArray minedWithAxe = new JsonArray();
        JsonArray minedWithPickaxe = new JsonArray();
        GTTanks.barrels().forEach(block -> (block.get().kind().isMinedWithAxe() ? minedWithAxe : minedWithPickaxe).add(block.getId().toString()));
        GTTanks.fittings().forEach(block -> (block.get().isMinedWithAxe() ? minedWithAxe : minedWithPickaxe).add(block.getId().toString()));
        GTTanks.measuringPots().forEach(block -> minedWithPickaxe.add(block.getId().toString()));
        GeneratedPack.addToTag(files, BlockTags.MINEABLE_WITH_AXE.location().withPrefix("tags/block/"), minedWithAxe);
        GeneratedPack.addToTag(files, BlockTags.MINEABLE_WITH_PICKAXE.location().withPrefix("tags/block/"), minedWithPickaxe);
        GTTanks.byId().values().forEach(block -> GeneratedPack.addJson(files, block.getId().withPrefix("loot_table/blocks/"),
                JsonParser.parseString(LOOT_TABLE.formatted(block.getId(), GTDataComponents.BARREL_CONTENTS.getId(),
                        GTDataComponents.STORED_FLUID.getId(), GTDataComponents.FILL_LIMIT.getId())).getAsJsonObject()));

        GTTanks.barrels().stream().filter(barrel -> barrel.get().kind() == BarrelBlock.Kind.DRUM).forEach(barrel -> addDrum(files, barrel));
        GTTanks.measuringPots().forEach(pot -> addMeasuringPot(files, pot));
        addPlasticFitting(files, "tap/plastic", "  s", "CC ", "xC ");
        addPlasticFitting(files, "funnel/plastic", " s ", "CxC", " C ");
        CrucibleData.addClayPart(files, GTTanks.CLAY_TAP, "tap/ceramic", "CCR", "kC ");
        CrucibleData.addClayPart(files, GTTanks.CLAY_FUNNEL, "funnel/ceramic", "CRC", "kC ");
        CrucibleData.addClayPart(files, GTTanks.CLAY_MEASURING_POT, "measuring_pot/ceramic", "CkC", "CCR");
    }

    private static void addDrum(Map<ResourceLocation, String> files, DeferredBlock<BarrelBlock> drum) {
        String material = drum.get().material().name();
        ShapedRecipe.add(files, drum.getId(), new ShapedRecipe(" h ", "PSP", "PSP")
                .with('P', part("plateCurved", material))
                .with('S', part("stickLong", material))
                .makes(drum.getId(), 1));
    }

    private static void addPlasticFitting(Map<ResourceLocation, String> files, String path, String... pattern) {
        ResourceLocation id = GregTech.id(path);
        if (GTTanks.fittings().noneMatch(fitting -> fitting.getId().equals(id))) throw new IllegalStateException("There is no " + id);
        ShapedRecipe.add(files, id, new ShapedRecipe(pattern).with('C', part("plateCurved", "Plastic")).makes(id, 1));
    }

    private static void addMeasuringPot(Map<ResourceLocation, String> files, DeferredBlock<MeasuringPotBlock> pot) {
        String material = pot.get().definition().parameters().getString("gt.material");
        if (material.equals("Ceramic")) return; // That one is fired from clay.
        ShapedRecipe.add(files, pot.getId(), new ShapedRecipe("Ch", "Pf")
                .with('C', part("plateCurved", material))
                .with('P', part("plate", material))
                .makes(pot.getId(), 1));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
