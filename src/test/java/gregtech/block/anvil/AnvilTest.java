package gregtech.block.anvil;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.ServerWorldExtension;
import gregtech.TestPlayers;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTAnvils;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class AnvilTest {
    private static final BlockPos POS = new BlockPos(0, 100, 0);
    private static final double TOP = 12 / 16.0;

    private ServerLevel level;

    /** Not a JUnit hook, because those do not run on the server thread. */
    private void clear(MinecraftServer server) {
        level = server.overworld();
        level.removeBlock(POS, false);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(4)).forEach(ItemEntity::discard);
    }

    @Test
    void hammeringTurnsRawOreIntoCrushedOre(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        ServerPlayer player = TestPlayers.holding(level, stack("oreRaw", "Copper", 2));
        clickTop(player, 0.25);
        assertTrue(player.getMainHandItem().isEmpty());
        assertEquals(2, anvil.item(0).getCount());

        player.setItemInHand(InteractionHand.MAIN_HAND, hammer());
        clickTop(player, 0.25);

        assertEquals(1, anvil.item(0).getCount());
        assertEquals(1, count(player, "crushed", "Copper"));
        assertEquals(6, count(player, "crushedTiny", "Copper"));
        assertEquals(100, ToolWear.current(player.getMainHandItem()));
        assertEquals(1_000_000 - 10_000, anvil.durability());

        clickTop(player, 0.25);
        assertTrue(anvil.isEmpty());
        assertEquals(2, count(player, "crushed", "Copper"));
        assertEquals(200, ToolWear.current(player.getMainHandItem()));
    }

    @Test
    void hammeringTurnsCrushedOreIntoDust(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        anvil.setItem(1, stack("crushed", "Copper", 1));
        ServerPlayer player = TestPlayers.holding(level, hammer());
        clickTop(player, 0.25);
        assertTrue(anvil.isEmpty());
        assertEquals(1, count(player, "dust", "Copper"));
        assertEquals(9, count(player, "dustDiv72", "Copper"));
    }

    @Test
    void fatigueAndHasteChangeTheEffort(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        anvil.setItem(0, stack("oreRaw", "Copper", 2));
        ServerPlayer player = TestPlayers.holding(level, hammer());
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100, 1));
        clickTop(player, 0.25);
        assertEquals(300, ToolWear.current(player.getMainHandItem()));
        assertEquals(1_000_000 - 30_000, anvil.durability());

        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 100, 0));
        clickTop(player, 0.25);
        assertEquals(350, ToolWear.current(player.getMainHandItem()));
        assertEquals(1_000_000 - 35_000, anvil.durability());
    }

    @Test
    void joinsTwoIngotsFromBothHalves(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        anvil.setItem(0, stack("ingot", "Copper", 3));
        anvil.setItem(1, stack("ingot", "Copper", 1));
        ServerPlayer player = TestPlayers.holding(level, hammer());
        clickTop(player, 0.75);
        assertEquals(2, anvil.item(0).getCount());
        assertTrue(anvil.item(1).isEmpty());
        assertEquals(1, count(player, "ingotDouble", "Copper"));
    }

    @Test
    void theEndsBendPlatesDifferently(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze", Direction.NORTH);
        anvil.setItem(0, stack("plate", "Copper", 1));
        ServerPlayer player = TestPlayers.holding(level, hammer());
        click(player, Direction.WEST, new Vec3(0, 0.6, 0.5)); // the thin end
        assertEquals(2, count(player, "foil", "Copper"));
        assertEquals(0, count(player, "plateCurved", "Copper"));

        anvil.setItem(0, stack("plate", "Copper", 1));
        click(player, Direction.EAST, new Vec3(1, 0.6, 0.5));
        assertEquals(1, count(player, "plateCurved", "Copper"));
    }

    @Test
    void theThinEndTurnsWithTheAnvil(MinecraftServer server) {
        clear(server);
        // Which end is thin comes from onToolClick2 in the original. The sides next to an end belong to it as well.
        Map<Direction, Vec3> thinEnds = Map.of(
                Direction.NORTH, new Vec3(0.2, 0.6, 0.25), Direction.SOUTH, new Vec3(0.8, 0.6, 0.25),
                Direction.WEST, new Vec3(0.25, 0.6, 0.2), Direction.EAST, new Vec3(0.25, 0.6, 0.8));
        thinEnds.forEach((facing, location) -> {
            level.removeBlock(POS, false);
            place("Bronze", facing).setItem(0, stack("stick", "Copper", 1));
            ServerPlayer player = TestPlayers.holding(level, hammer());
            click(player, facing.getAxis() == Direction.Axis.Z ? Direction.NORTH : Direction.WEST, location);
            assertEquals(1, count(player, "ring", "Copper"), facing.toString());
        });
    }

    @Test
    void someScrapGetsLost(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        anvil.setItem(0, stack("ingotDouble", "Copper", 50));
        ServerPlayer player = TestPlayers.holding(level, hammer());
        level.random.setSeed(1);
        for (int i = 0; i < 50; i++) clickTop(player, 0.25);
        assertTrue(anvil.isEmpty());
        assertEquals(50, count(player, "plate", "Copper"));
        // 450 pieces with a chance of 90% each: 405 on average, with a standard deviation of 6.4.
        int scrap = count(player, "scrapGt", "Copper");
        assertTrue(scrap > 370 && scrap < 440, "Got " + scrap);
    }

    @Test
    void clicksPlaceTakeAndShareItems(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        ServerPlayer player = TestPlayers.holding(level, stack("ingot", "Copper", 5));
        clickTop(player, 0.75);
        assertTrue(anvil.item(0).isEmpty());
        assertEquals(5, anvil.item(1).getCount());

        click(player, Direction.UP, new Vec3(0.25, TOP, 0.5)); // the empty half
        assertEquals(2, anvil.item(0).getCount());
        assertEquals(2, anvil.item(1).getCount());
        assertEquals(1, count(player, "ingot", "Copper"));

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        clickTop(player, 0.75);
        assertEquals(2, player.getMainHandItem().getCount());
        assertTrue(anvil.item(1).isEmpty());
    }

    @Test
    void refusesUselessItemsAndClicksOnTheFoot(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        ServerPlayer player = TestPlayers.holding(level, new ItemStack(Items.DIRT));
        clickTop(player, 0.25);
        assertTrue(anvil.isEmpty());

        anvil.setItem(0, stack("ingot", "Copper", 2));
        click(player, Direction.NORTH, new Vec3(0.5, 0.1, 0.25));
        assertEquals(2, anvil.item(0).getCount());
    }

    @Test
    void holdsAHammerThatBlocksEverythingElse(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        ServerPlayer player = TestPlayers.holding(level, hammer());
        clickTop(player, 0.75);
        assertTrue(anvil.item(1).is(GTTools.HARD_HAMMER));

        IItemHandler automation = level.getCapability(Capabilities.ItemHandler.BLOCK, POS, Direction.UP);
        assertEquals(1, automation.insertItem(0, stack("oreRaw", "Copper", 1), false).getCount());

        clickTop(player, 0.25);
        assertTrue(anvil.isEmpty());
        assertTrue(player.getMainHandItem().is(GTTools.HARD_HAMMER));
    }

    @Test
    void automationOnlyInserts(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        IItemHandler automation = level.getCapability(Capabilities.ItemHandler.BLOCK, POS, Direction.UP);
        assertTrue(automation.insertItem(0, stack("oreRaw", "Copper", 5), false).isEmpty());
        assertEquals(5, anvil.item(0).getCount());
        assertEquals(1, automation.insertItem(1, new ItemStack(Items.DIRT), false).getCount());
        assertTrue(automation.extractItem(0, 1, false).isEmpty());
    }

    @Test
    void breaksIntoScrapOfItsMaterial(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Stone"); // good for a single hit
        anvil.setItem(0, stack("oreRaw", "Copper", 2));
        ServerPlayer player = TestPlayers.holding(level, hammer());
        clickTop(player, 0.25);

        assertTrue(level.getBlockState(POS).isAir());
        assertEquals(1, count(player, "crushed", "Copper"));
        List<ItemStack> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(2))
                .stream().map(ItemEntity::getItem).toList();
        int scrap = countIn(dropped, "scrapGt", "Stone");
        assertTrue(scrap >= 48 && scrap <= 63, "Got " + scrap);
        assertEquals(1, countIn(dropped, "oreRaw", "Copper"));
    }

    @Test
    void droppedItemKeepsTheDurability(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        BlockState state = level.getBlockState(POS);
        ItemStack unused = Block.getDrops(state, level, POS, anvil).getFirst();
        assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(state.getBlock()), unused));

        anvil.setDurability(123_456);
        ItemStack drop = Block.getDrops(state, level, POS, anvil).getFirst();
        assertEquals(123_456, drop.get(GTDataComponents.ANVIL_DURABILITY));

        level.removeBlock(POS, false);
        AnvilBlockEntity placedAgain = place("Bronze");
        placedAgain.applyComponentsFromItemStack(drop);
        assertEquals(123_456, placedAgain.durability());
    }

    @Test
    void contentsSurviveSaving(MinecraftServer server) {
        clear(server);
        AnvilBlockEntity anvil = place("Bronze");
        anvil.setItem(1, stack("oreRaw", "Copper", 7));
        anvil.setDurability(5);
        AnvilBlockEntity loaded = new AnvilBlockEntity(POS, level.getBlockState(POS));
        loaded.loadWithComponents(anvil.saveWithoutMetadata(server.registryAccess()), server.registryAccess());
        assertEquals(5, loaded.durability());
        assertTrue(loaded.item(0).isEmpty());
        assertEquals(7, loaded.item(1).getCount());
    }

    @Test
    void theOriginalAnvilsExistWithTheirDurability(MinecraftServer server) {
        Pattern values = Pattern.compile("gt\\.durability:(\\d+)L.*gt\\.material:\"(\\w+)\"");
        List<JsonObject> machines = ReferenceRecipes.stream(ReferenceRecipes.read("machines.json").getAsJsonArray())
                .map(JsonElement::getAsJsonObject)
                .filter(machine -> machine.get("class").getAsString().endsWith(".MultiTileEntityAnvil"))
                .toList();
        assertEquals(machines.size(), GTAnvils.byType().size());

        for (JsonObject machine : machines) {
            Matcher matcher = values.matcher(machine.get("parameters").getAsString());
            assertTrue(matcher.find());
            AnvilType type = AnvilType.ALL.stream()
                    .filter(candidate -> candidate.originalId() == machine.get("id").getAsInt())
                    .findAny().orElseThrow();
            assertEquals(Long.parseLong(matcher.group(1)), type.durability());
            assertEquals(matcher.group(2), type.ingredientMaterial());
            ItemStack item = new ItemStack(GTAnvils.byType().get(type).get());
            assertEquals(machine.get("displayName").getAsString(), item.getHoverName().getString());
        }
    }

    @Test
    void allCraftableAnvilsHaveARecipe(MinecraftServer server) {
        clear(server);
        int craftable = 0;
        for (AnvilType type : AnvilType.ALL) {
            boolean stone = type.materialName().equals("Stone");
            if (type.isStone() && !stone) continue;
            ItemStack x = stone ? new ItemStack(Items.STONE) : stack("ingot", type.materialName(), 1);
            CraftingInput input = CraftingInput.of(3, 3, List.of(x, x, x, hammer(), x, ItemStack.EMPTY, x, x, x));
            var recipe = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
            ItemStack result = recipe.value().assemble(input, server.registryAccess());
            assertTrue(result.is(GTAnvils.byType().get(type).asItem()), type.materialName());
            assertEquals(400, ToolWear.current(recipe.value().getRemainingItems(input).get(3)));
            craftable++;
        }
        assertEquals(32, craftable);
    }

    private AnvilBlockEntity place(String material) {
        return place(material, Direction.SOUTH);
    }

    private AnvilBlockEntity place(String material, Direction facing) {
        AnvilType type = AnvilType.ALL.stream().filter(anvil -> anvil.materialName().equals(material)).findAny().orElseThrow();
        level.setBlockAndUpdate(POS, GTAnvils.byType().get(type).get().defaultBlockState().setValue(AnvilBlock.FACING, facing));
        return (AnvilBlockEntity) level.getBlockEntity(POS);
    }

    private void clickTop(ServerPlayer player, double x) {
        click(player, Direction.UP, new Vec3(x, TOP, 0.5));
    }

    private void click(ServerPlayer player, Direction face, Vec3 location) {
        BlockHitResult hit = new BlockHitResult(location.add(Vec3.atLowerCornerOf(POS)), face, POS, false);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static ItemStack hammer() {
        return GTTools.HARD_HAMMER.get().create(ToolMaterials.of("Bronze", "Wood"));
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    private static int count(ServerPlayer player, String form, String material) {
        return countIn(player.getInventory().items, form, material);
    }

    private static int countIn(List<ItemStack> stacks, String form, String material) {
        Content content = new Content(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material));
        return stacks.stream()
                .filter(stack -> MaterialItemLookup.contentOf(stack).filter(content::equals).isPresent())
                .mapToInt(ItemStack::getCount)
                .sum();
    }
}
