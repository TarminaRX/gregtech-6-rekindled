package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.AxleBlock;
import gregtech.registry.GTBottles;
import gregtech.registry.GTFluids;
import gregtech.registry.GTRotation;
import gregtech.registry.GTTools;
import gregtech.fluid.FluidContainers;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class RotationResourcesTest {
    private final Map<ResourceLocation, String> files = new HashMap<>();

    @Test
    void everyStateHasAModelAndEveryTextureExists(MinecraftServer server) {
        RotationAssets.addTo(files);
        Set<String> missing = new TreeSet<>();
        files.values().stream().map(text -> JsonParser.parseString(text).getAsJsonObject()).forEach(json -> collectMissing(json, missing));
        assertEquals(Set.of(), missing);
        assertEquals(107, GTRotation.all().size());
        GTRotation.all().forEach((machine, block) -> {
            JsonObject variants = file(block.getId().withPrefix("blockstates/")).getAsJsonObject("variants");
            // Axles and gearboxes work out for themselves what they look like.
            if (!variants.has("")) assertEquals(block.get().getStateDefinition().getPossibleStates().size(), variants.size());
        });
        for (String size : new String[] {"small", "medium", "large", "huge"}) {
            assertTrue(files.containsKey(GregTech.id("models/block/machine/axle/" + size + ".json")), size);
        }
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        RotationAssets.addTo(files);
        JsonObject generated = file(GregTech.id("lang/en_us"));
        GTRotation.all().forEach((machine, block) ->
                assertEquals(machine.displayName(), generated.get(block.get().getDescriptionId()).getAsString()));
        JsonObject names = JsonParser.parseReader(new InputStreamReader(
                getClass().getResourceAsStream("/assets/gregtech/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        GTBottles.byFluid().values().forEach(bottle -> assertTrue(names.has(bottle.get().getDescriptionId()), bottle.getId().toString()));
    }

    @Test
    void theRightToolsPickThemUp(MinecraftServer server) {
        GTRotation.all().forEach((machine, block) -> {
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/"))));
            assertEquals(machine.stackSize(), block.toStack().getMaxStackSize());
            BlockState state = block.get().defaultBlockState();
            boolean isWooden = machine.harvestTool().equals("axe");
            assertEquals(isWooden, state.is(BlockTags.MINEABLE_WITH_AXE), machine.displayName());
            assertEquals(!isWooden, state.requiresCorrectToolForDrops());
            assertEquals(machine.harvestLevel() == 2, state.is(BlockTags.NEEDS_IRON_TOOL));
            assertEquals(isWooden ? 150 : 0, state.getFlammability(server.overworld(), null, null));
        });
        assertTrue(canMine("Steel", "axle/huge/bronze"));
        assertFalse(canMine("Bronze", "axle/huge/titanium"));
        assertTrue(state("crank").is(BlockTags.MINEABLE_WITH_PICKAXE));
        for (String tab : new String[] {"turbines", "axles_and_gearboxes"}) {
            assertFalse(BuiltInRegistries.CREATIVE_MODE_TAB.get(GregTech.id(tab)).getIconItem().isEmpty());
        }
    }

    /** 103 recipes, all of them compared with the original in {@link CraftingRecipesTest}. */
    @Test
    void onlyFourWoodenThingsHaveNoRecipe(MinecraftServer server) {
        MaterialItemTags.create();
        RotationData.addTo(files);
        Set<String> withoutRecipe = new TreeSet<>();
        for (Map.Entry<MachineDefinition, DeferredBlock<?>> entry : GTRotation.all().entrySet()) {
            ResourceLocation id = entry.getValue().getId();
            if (!files.containsKey(id.withPrefix("recipe/").withSuffix(".json"))) withoutRecipe.add(id.getPath());
        }
        assertEquals(Set.of("axle/huge/wood_treated", "gearbox/wood_treated", "transformer/rotation/wood_treated", "engine/rotation/wood_treated"),
                withoutRecipe);
        assertEquals(103, files.keySet().stream().filter(file -> file.getPath().startsWith("recipe/")).count());
        GTRotation.axles().map(DeferredBlock::get).map(AxleBlock::type).forEach(type -> assertTrue(type.maximumPower() > 0));
    }

    @Test
    void bottlesHoldAQuarterOfABucket(MinecraftServer server) {
        ItemStack empty = new ItemStack(Items.GLASS_BOTTLE);
        GTBottles.byFluid().forEach((fluid, bottle) -> {
            assertTrue(FluidContainers.fill(empty, new FluidStack(GTFluids.get(fluid), 249)).isEmpty());
            var filled = FluidContainers.fill(empty, new FluidStack(GTFluids.get(fluid), 1_000)).orElseThrow();
            assertEquals(250, filled.amount());
            assertTrue(filled.container().is(bottle.get()));
            assertTrue(filled.container().is(GTBottles.EARLY_LUBRICANTS));
            assertEquals(fluid.equals("lubricant"), filled.container().is(GTBottles.LUBRICANTS));
        });
    }

    private void collectMissing(JsonObject json, Set<String> missing) {
        if (json.has("textures")) {
            json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                    .filter(texture -> !texture.startsWith("#"))
                    .filter(texture -> getClass().getResource("/assets/gregtech/textures/" + ResourceLocation.parse(texture).getPath() + ".png") == null)
                    .forEach(missing::add);
        }
        if (json.has("variants")) {
            json.getAsJsonObject("variants").asMap().values().stream()
                    .map(variant -> ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString()))
                    .filter(model -> !files.containsKey(model.withPrefix("models/").withSuffix(".json")))
                    .forEach(model -> missing.add(model.toString()));
        }
    }

    private JsonObject file(ResourceLocation path) {
        return JsonParser.parseString(files.get(path.withSuffix(".json"))).getAsJsonObject();
    }

    private static boolean canMine(String wrench, String block) {
        return GTTools.WRENCH.get().create(ToolMaterials.of(wrench, wrench)).isCorrectToolForDrops(state(block));
    }

    private static BlockState state(String block) {
        return BuiltInRegistries.BLOCK.get(GregTech.id(block)).defaultBlockState();
    }
}
