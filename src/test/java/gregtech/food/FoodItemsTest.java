package gregtech.food;

import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.registry.GTFood;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Food in the hands of players. */
@ExtendWith(EphemeralTestServerProvider.class)
class FoodItemsTest {
    private static final int GREEN_APPLE = 210;
    private static final int CORE = 212;
    private static final int LARGE_STEAK_SANDWICH = 7015;
    private static final int CHOCOLATE = 32109;

    private static void withPlayer(MinecraftServer server, ItemStack stack, Consumer<ServerPlayer> test) {
        server.executeBlocking(() -> {
            ServerPlayer player = TestPlayers.holding(TestLevels.overworld(server), stack);
            player.getFoodData().setFoodLevel(2);
            test.accept(player);
        });
    }

    /** What the game does once somebody has chewed for long enough. */
    private static void eat(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        ItemStack before = stack.copy();
        ItemStack result = stack.finishUsingItem(player.level(), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, EventHooks.onItemUseFinish(player, before, 0, result));
    }

    private static Item can(String path) {
        return GTFood.items().entrySet().stream().filter(entry -> entry.getKey().path().equals("can/" + path)).findFirst().orElseThrow().getValue().get();
    }

    @Test
    void everythingIsLikeInTheOriginal() {
        assertEquals(57, GTFood.items().keySet().stream().filter(FoodType::isCan).count());
        assertEquals(223, GTFood.items().keySet().stream().filter(type -> !type.isCan()).count());
        GTFood.items().forEach((type, item) -> {
            ItemStack stack = item.toStack();
            assertEquals(type.stackSize(), stack.getMaxStackSize(), type.path());
            assertEquals(type.stat().isPresent(), stack.getFoodProperties(null) != null, type.path());
            assertEquals(type.burnTime(), stack.getBurnTime(null), type.path());
            type.stat().ifPresent(food -> {
                assertEquals(food.hunger(), stack.getFoodProperties(null).nutrition());
                assertEquals(food.isAlwaysEdible(), stack.getFoodProperties(null).canAlwaysEat());
            });
        });
    }

    @Test
    void eatingTakesTime(MinecraftServer server) {
        withPlayer(server, GTFood.food(LARGE_STEAK_SANDWICH).toStack(), player -> {
            assertEquals(160, player.getMainHandItem().getUseDuration(player));
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            assertTrue(player.isUsingItem());
            eat(player);
            assertEquals(20, player.getFoodData().getFoodLevel());
            assertEquals(new Body(0, 0, 12, 0, 32), player.getData(GTFood.BODY));
            assertTrue(player.getMainHandItem().isEmpty());
        });
    }

    @Test
    void applesLeaveTheirCore(MinecraftServer server) {
        withPlayer(server, GTFood.food(GREEN_APPLE).toStack(2), player -> {
            eat(player);
            assertEquals(1, player.getMainHandItem().getCount());
            assertEquals(1, player.getInventory().countItem(GTFood.food(CORE).get()));
            eat(player);
            assertEquals(2, player.getInventory().countItem(GTFood.food(CORE).get()));
        });
        withPlayer(server, new ItemStack(Items.APPLE, 2), player -> {
            eat(player);
            eat(player);
            assertEquals(2, player.getInventory().countItem(GTFood.appleCore().getItem()));
            assertEquals(16, player.getData(GTFood.BODY).sugar());
        });
    }

    @Test
    void cansStay(MinecraftServer server) {
        withPlayer(server, new ItemStack(can("air")), player -> {
            player.setAirSupply(20);
            eat(player);
            assertEquals(420, player.getAirSupply());
            ItemStack empty = player.getMainHandItem();
            assertTrue(empty.is(GTFood.EMPTY_CAN));
            assertTrue(new ItemStack(can("meat_3")).getCraftingRemainingItem().is(GTFood.EMPTY_CAN));
        });
    }

    @Test
    void ingotsAreFoodAsWell(MinecraftServer server) {
        withPlayer(server, GTFood.food(CHOCOLATE).toStack(), player -> {
            eat(player);
            assertEquals(40, player.getData(GTFood.BODY).sugar());
            assertEquals(6, player.getFoodData().getFoodLevel());
        });
    }

    @Test
    void tooltipsSayWhatItDoes(MinecraftServer server) {
        withPlayer(server, ItemStack.EMPTY, player -> {
            List<String> lines = GTFood.food(CHOCOLATE).toStack().getTooltipLines(Item.TooltipContext.of(player.level()), player, TooltipFlag.NORMAL)
                    .stream().map(Component::getString).toList();
            assertTrue(lines.size() >= 4, lines.toString());
        });
    }
}
