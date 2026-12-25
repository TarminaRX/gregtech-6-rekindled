package gregtech.food.sandwich;

import gregtech.TestPlayers;
import gregtech.food.Body;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTFood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Building sandwiches on the ground, taking them away and eating them. */
@ExtendWith(EphemeralTestServerProvider.class)
class SandwichTest {
    private static final int TOAST = 14_002;
    private static final int CHEESE = 1001;
    private static final int TOMATO = 11;
    private static final int STEAK = 1211;

    private static ItemStack food(int number, int count) {
        return GTFood.food(number).toStack(count);
    }

    private static SandwichBlockEntity start(TestSite site, ServerPlayer player, int count) {
        BlockPos pos = site.center();
        site.level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        site.level.removeBlock(pos, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, food(TOAST, count));
        player.setShiftKeyDown(true);
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, pos.below(), new BlockHitResult(pos.getBottomCenter(), Direction.UP, pos.below(), false));
        player.setShiftKeyDown(false);
        return (SandwichBlockEntity) site.level.getBlockEntity(pos);
    }

    private static void click(TestSite site, ServerPlayer player, ItemStack ingredient) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ingredient);
        BlockPos pos = site.center();
        site.level.getBlockState(pos).useItemOn(ingredient, site.level, player, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
    }

    @Test
    void ingredientsLieOnEachOther(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            SandwichBlockEntity entity = start(site, player, 20);
            assertEquals(4, player.getMainHandItem().getCount(), "16 slices at most");
            assertEquals(16, entity.sandwich().count());
            click(site, player, food(CHEESE, 15));
            assertEquals(15, player.getMainHandItem().getCount(), "Not enough for all of them");
            click(site, player, food(CHEESE, 20));
            assertEquals(4, player.getMainHandItem().getCount());
            click(site, player, food(CHEESE, 20));
            assertEquals(20, player.getMainHandItem().getCount(), "Not the same twice in a row");
            click(site, player, new ItemStack(Items.STONE, 64));
            assertEquals(3, entity.sandwich().height());
            click(site, player, food(STEAK, 16));
            assertEquals(6, entity.sandwich().height());
            assertEquals(6 / 16.0, site.level.getBlockState(site.center()).getShape(site.level, site.center()).max(Direction.Axis.Y));
            assertEquals(5, site.level.getBlockState(site.center()).getAnalogOutputSignal(site.level, site.center()));

            assertEquals(0, site.level.getBlockState(site.center()).getSignal(site.level, site.center(), Direction.UP));
            click(site, player, new ItemStack(Items.REDSTONE, 16));
            assertTrue(player.getMainHandItem().isEmpty());
            assertEquals(5, site.level.getBlockState(site.center()).getSignal(site.level, site.center(), Direction.UP));
        });
    }

    @Test
    void itCannotGetHigherThanABlock(MinecraftServer server) {
        TestSite.on(server, site -> {
            SandwichBlockEntity entity = start(site, TestPlayers.holding(site.level, ItemStack.EMPTY), 1);
            for (int i = 0; i < 20; i++) entity.add(food(i % 2 == 0 ? CHEESE : TOMATO, 1));
            assertEquals(16, entity.sandwich().height());
            assertEquals(15, entity.sandwich().ingredients().size());
            assertEquals(0, entity.add(food(STEAK, 1)));
        });
    }

    @Test
    void breakingLosesNothing(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            SandwichBlockEntity entity = start(site, player, 3);
            List<ItemStack> plain = Block.getDrops(entity.getBlockState(), site.level, site.center(), entity);
            assertEquals(1, plain.size());
            assertTrue(plain.getFirst().is(GTFood.food(TOAST)) && plain.getFirst().getCount() == 3);

            entity.add(food(CHEESE, 3));
            entity.add(new ItemStack(Items.REDSTONE, 3));
            List<ItemStack> drops = Block.getDrops(entity.getBlockState(), site.level, site.center(), entity);
            assertEquals(1, drops.size());
            assertEquals(3, drops.getFirst().getCount());
            Sandwich one = SandwichItem.contentsOf(drops.getFirst());
            assertTrue(one.isPowered());
            assertEquals(List.of(1, 1), one.ingredients().stream().map(ItemStack::getCount).toList());

            var saved = entity.saveWithoutMetadata(site.level.registryAccess());
            SandwichBlockEntity loaded = new SandwichBlockEntity(site.center(), entity.getBlockState());
            loaded.loadWithComponents(saved, site.level.registryAccess());
            assertEquals(entity.sandwich(), loaded.sandwich());
        });
    }

    @Test
    void eatingCountsEveryIngredient(MinecraftServer server) {
        TestSite.on(server, site -> {
            SandwichBlockEntity entity = start(site, TestPlayers.holding(site.level, ItemStack.EMPTY), 1);
            entity.add(food(CHEESE, 1));
            entity.add(food(TOMATO, 1));
            entity.add(new ItemStack(Items.COOKED_BEEF));
            // A slice of tomato is worth nothing, but counts as one.
            assertEquals(1 + 1 + 1 + 8, entity.sandwich().hunger());
            assertEquals(1.2F + 0.5F, entity.sandwich().saturation(), 1E-4F);

            ItemStack stack = Block.getDrops(entity.getBlockState(), site.level, site.center(), entity).getFirst();
            ServerPlayer player = TestPlayers.holding(site.level, stack);
            player.getFoodData().setFoodLevel(3);
            stack.finishUsingItem(site.level, player);
            assertEquals(14, player.getFoodData().getFoodLevel());
            assertEquals(new Body(0, 0, 2, 1, 2), player.getData(GTFood.BODY));
            assertTrue(stack.isEmpty());
        });
    }

    @Test
    void itIsPutDownWhileSneaking(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack stack = GTFood.SANDWICH_BLOCK.toStack(2);
            Sandwich ordinary = SandwichItem.contentsOf(stack);
            assertTrue(ordinary.ingredients().size() >= 8, "without bottles");
            assertEquals(13, ordinary.height());
            stack.set(GTFood.SANDWICH, new Sandwich(ItemContainerContents.fromItems(List.of(food(TOAST, 1))), true));
            ServerPlayer player = TestPlayers.holding(site.level, stack);
            BlockPos pos = site.center();
            site.level.removeBlock(pos, false);
            site.level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            BlockHitResult hit = new BlockHitResult(pos.getBottomCenter(), Direction.UP, pos.below(), false);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            assertFalse(site.level.getBlockState(pos).is(GTFood.SANDWICH_BLOCK));
            player.setShiftKeyDown(true);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            assertTrue(site.level.getBlockState(pos).is(GTFood.SANDWICH_BLOCK));
            assertTrue(((SandwichBlockEntity) site.level.getBlockEntity(pos)).sandwich().isPowered());
            assertEquals(1, stack.getCount());
        });
    }

    @Test
    void sauceNeedsABottleThatExists(MinecraftServer server) {
        TestSite.on(server, site -> {
            SandwichBlockEntity entity = start(site, TestPlayers.holding(site.level, ItemStack.EMPTY), 1);
            assertEquals(0, entity.pourIn(new FluidStack(GTFluids.get("ic2coolant"), 1000)));
            assertEquals(1, entity.sandwich().ingredients().size());
        });
    }

    @Test
    void aTapPoursAsMuchAsOneBottle(MinecraftServer server) {
        TestSite.on(server, site -> {
            FluidStack ketchup = new FluidStack(GTFluids.get("ketchup"), 1000);
            SandwichBlockEntity four = start(site, TestPlayers.holding(site.level, ItemStack.EMPTY), 4);
            int bottle = four.pourIn(ketchup);
            assertTrue(bottle > 0);
            assertEquals(2, four.sandwich().ingredients().size());
            SandwichBlockEntity two = start(site, TestPlayers.holding(site.level, ItemStack.EMPTY), 2);
            assertEquals(bottle / 2, two.pourIn(ketchup));
            assertEquals(0, start(site, TestPlayers.holding(site.level, ItemStack.EMPTY), 5).pourIn(ketchup));
        });
    }

    @Test
    void everyIngredientHasALook() {
        assertTrue(SandwichLayer.ingredients().size() > 80, SandwichLayer.ingredients().size() + " ingredients");
        SandwichLayer.ingredients().forEach((item, layer) -> assertTrue(layer != null && layer.thickness() > 0, item.toString()));
    }
}
