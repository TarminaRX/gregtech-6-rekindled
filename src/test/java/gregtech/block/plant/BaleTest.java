package gregtech.block.plant;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTBales;
import gregtech.registry.GTBales.Bale;
import gregtech.registry.GTBushes;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class BaleTest {
    private static final BlockPos POS = new BlockPos(8, 101, 8);

    /** What a bale has become after so many looks at the weather. */
    private static Map<Block, Integer> weather(ServerLevel level, Bale bale, boolean atWater, int looks) {
        Map<Block, Integer> results = new HashMap<>();
        RandomSource random = RandomSource.create(42);
        for (int i = 0; i < 300; i++) {
            BlockState state = bale.block().get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            level.setBlock(POS.below(), (atWater ? Blocks.WATER : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.setBlock(POS, state, Block.UPDATE_CLIENTS);
            for (int look = 0; look < looks && level.getBlockState(POS) == state; look++) state.tick(level, POS, random);
            assertEquals(Direction.Axis.X, level.getBlockState(POS).getValue(RotatedPillarBlock.AXIS));
            results.merge(level.getBlockState(POS).getBlock(), 1, Integer::sum);
        }
        level.setBlockAndUpdate(POS, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(POS.below(), Blocks.STONE.defaultBlockState());
        return results;
    }

    @Test
    void grassDriesOrRots(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(Map.of(GTBales.DRY_BALE.block().get(), 300), weather(level, GTBales.GRASS_BALE, false, 1000));
        assertEquals(Map.of(GTBales.MOLDY_BALE.block().get(), 300), weather(level, GTBales.GRASS_BALE, true, 1000));
        assertEquals(Map.of(GTBales.ROTTEN_BALE.block().get(), 300), weather(level, GTBales.MOLDY_BALE, true, 1000));
        // In dry weather mold needs 42 times as long.
        Map<Block, Integer> dry = weather(level, GTBales.MOLDY_BALE, false, 42);
        int rotten = dry.getOrDefault(GTBales.ROTTEN_BALE.block().get(), 0);
        assertTrue(rotten > 10 && rotten < 150, dry.toString());
        for (Bale bale : GTBales.BALES) {
            if (bale != GTBales.GRASS_BALE && bale != GTBales.MOLDY_BALE) assertEquals(Map.of(bale.block().get(), 300), weather(level, bale, true, 20));
        }
    }

    @Test
    void animalsEatGrassButNoMold(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Cow cow = EntityType.COW.create(level);
        ServerPlayer player = TestPlayers.holding(level, new ItemStack(GTBales.MOLDY_GRASS, 2));
        assertFalse(feed(player, cow));
        assertFalse(cow.isInLove());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GTBales.RYE, 2));
        assertTrue(feed(player, cow));
        assertTrue(cow.isInLove());
        assertFalse(feed(player, cow));
        assertEquals(1, player.getMainHandItem().getCount());

        Horse horse = EntityType.HORSE.create(level);
        horse.setTamed(true);
        assertFalse(feed(player, horse));
        horse.setHealth(horse.getMaxHealth() - 3);
        assertTrue(feed(player, horse));
        assertEquals(horse.getMaxHealth() - 2, horse.getHealth());
        assertTrue(player.getMainHandItem().isEmpty());
    }

    private static boolean feed(ServerPlayer player, Entity animal) {
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, animal)).isCanceled();
    }

    /** Whatever happens to a bale, it keeps looking at the weather. */
    @Test
    void theNextLookIsPlanned(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (Bale bale : GTBales.BALES) {
            level.setBlockAndUpdate(POS, bale.block().get().defaultBlockState());
            boolean isDamp = bale == GTBales.GRASS_BALE || bale == GTBales.MOLDY_BALE;
            assertEquals(isDamp, level.getBlockTicks().hasScheduledTick(POS, bale.block().get()), bale.name());
        }
        level.setBlockAndUpdate(POS, Blocks.AIR.defaultBlockState());
    }

    @Test
    void burnsAsLongAsInTheOriginal() {
        Map<Item, Integer> times = Map.of(GTBales.GRASS_BALE.asItem(), 450, GTBales.DRY_BALE.asItem(), 900, GTBales.MOLDY_BALE.asItem(), 450,
                GTBales.ROTTEN_BALE.asItem(), 450, GTBales.BALES.getLast().asItem(), 450, GTBales.GRASS.asItem(), 50, GTBales.DRY_GRASS.asItem(), 100,
                GTBales.PLANT_REMAINS.asItem(), 50, GTWoods.NUT_REMAINS.asItem(), 100);
        times.forEach((item, time) -> assertEquals(time, new ItemStack(item).getBurnTime(null), item.toString()));
    }

    @Test
    void everyBaleDropsItself(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (Bale bale : GTBales.BALES) {
            List<ItemStack> drops = Block.getDrops(bale.block().get().defaultBlockState(), level, POS, null);
            assertEquals(List.of(new ItemStack(bale)).toString(), drops.toString());
        }
        assertEquals(new ItemStack(GTBushes.PLANT_POT).toString(), Block.getDrops(GTBushes.PLANT_POT.get().defaultBlockState(), level, POS, null).getFirst().toString());
    }

    /** All 16 recipes for and from bales, and those for grass, torches and the pot. */
    @Test
    void craftsWhatTheOriginalDoes(MinecraftServer server) {
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", BaleTest::isMine)) {
            JsonArray inputs = recipe.getAsJsonArray("inputs");
            boolean isShaped = recipe.get("type").getAsString().equals("shaped");
            ItemStack[] grid = new ItemStack[inputs.size()];
            for (int i = 0; i < grid.length; i++) grid[i] = ingredient(inputs.get(i));
            JsonObject output = recipe.getAsJsonObject("output");
            Item made = OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt()).iterator().next();
            ItemStack result = Crafting.craft(server, isShaped ? recipe.get("width").getAsInt() : grid.length, isShaped ? recipe.get("height").getAsInt() : 1, grid);
            assertEquals(new ItemStack(made, output.get("count").getAsInt()).toString(), result.toString(), recipe.toString());
            same++;
        }
        assertEquals(19, same);
        ItemStack[] ferns = new ItemStack[9];
        Arrays.fill(ferns, new ItemStack(Items.FERN));
        assertEquals(new ItemStack(GTBales.GRASS_BALE).toString(), Crafting.craft(server, 3, 3, ferns).toString());
    }

    private static boolean isMine(JsonObject recipe) {
        if (!recipe.has("inputs") || !recipe.has("output")) return false;
        String output = recipe.getAsJsonObject("output").get("item").getAsString();
        int meta = recipe.getAsJsonObject("output").get("meta").getAsInt();
        return output.startsWith("gregtech:gt.block.bale.") || output.equals(OldItems.MACHINES) && meta == 32065
                || output.equals("gregtech:gt.multiitem.food") && meta >= 12000 && meta <= 12007
                || output.equals("minecraft:torch") && recipe.get("inputs").toString().contains("itemGrassDry");
    }

    private static ItemStack ingredient(JsonElement old) {
        JsonObject input = old.getAsJsonObject();
        if (!input.has("ore")) return new ItemStack(OldItems.find(input.get("item").getAsString(), input.get("meta").getAsInt()).iterator().next());
        String name = input.get("ore").getAsString();
        return switch (name) {
            case "itemGrassTall" -> new ItemStack(Items.SHORT_GRASS);
            case "stickAnyWood" -> new ItemStack(Items.STICK);
            case "listAllmushroom" -> new ItemStack(Items.RED_MUSHROOM);
            case "dustBone" -> new ItemStack(Items.BONE_MEAL);
            case "itemMud" -> new ItemStack(OldItems.find("gregtech:gt.multiitem.food", 12300).iterator().next());
            default -> {
                if (name.startsWith("dust")) {
                    String material = name.equals("dustAnyStone") ? "Stone" : name.equals("dustAnyClay") ? "ClayRed" : name.substring(4);
                    yield MaterialItemLookup.stack("dust", MaterialCatalog.get().material(material), 1);
                }
                for (Bale bale : GTBales.BALES) {
                    String kind = bale.dictionaryName();
                    if (name.equals("bale" + kind)) yield new ItemStack(bale);
                    if (name.equals("item" + kind) || name.equals("crop" + kind)) yield new ItemStack(bale.content());
                }
                throw new AssertionError("What is " + name + "?");
            }
        };
    }
}
