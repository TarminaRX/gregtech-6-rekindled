package gregtech.drink;

import com.google.gson.JsonObject;
import gregtech.TestPlayers;
import gregtech.drink.Drinks.Container;
import gregtech.fluid.FluidContainers;
import gregtech.food.FoodStat;
import gregtech.machine.TestSite;
import gregtech.registry.GTBottles;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSmallTanks;
import gregtech.registry.GTWoodenBuckets;
import gregtech.registry.OldItems;
import gregtech.recipe.ReferenceRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drinks, bottles and wooden buckets, compared with the original, and used by a player. */
@ExtendWith(EphemeralTestServerProvider.class)
class DrinksTest {
    private static ItemStack bottle(int id) {
        return new ItemStack(OldItems.find(GTBottles.ORIGINAL_ID, id).iterator().next());
    }

    private static ItemStack bucket(int id) {
        return GTWoodenBuckets.byId().get(id).toStack();
    }

    @Test
    void drinksDoWhatTheExportSays(MinecraftServer server) {
        JsonObject export = ReferenceRecipes.read("drink-stats.json").getAsJsonObject();
        assertEquals(export.getAsJsonArray("drinks").size(), Drinks.all().size());
        ReferenceRecipes.stream(export.getAsJsonArray("drinks")).map(drink -> drink.getAsJsonObject()).forEach(drink -> {
            FoodStat stat = Drinks.named(drink.get("fluid").getAsString()).orElseThrow().stat();
            assertEquals(drink.get("food").getAsInt(), stat.hunger());
            assertEquals(drink.get("saturation").getAsFloat(), stat.saturation());
            assertEquals(drink.get("effects").getAsJsonArray().size(), stat.effects().size());
            assertEquals(drink.get("alcohol").getAsInt(), stat.doses().alcohol());
        });
        FoodStat milk = Drinks.of(GTFluids.get("milk")).orElseThrow().stat();
        assertTrue(milk.cures());
        assertTrue(Drinks.of(Fluids.WATER).isPresent());
    }

    @Test
    void everyContainerIsThereAndHoldsItsFluids(MinecraftServer server) {
        assertEquals(218, Drinks.bottles().size());
        assertEquals(9 * 19, GTWoodenBuckets.byId().size());
        Set<Item> items = new HashSet<>();
        for (Container bottle : Drinks.bottles()) {
            ItemStack full = bottle(bottle.id());
            assertTrue(items.add(full.getItem()), "Twice: " + full);
            check(bottle, new ItemStack(Items.GLASS_BOTTLE), full);
        }
        for (Container bucket : Drinks.buckets()) check(bucket, bucket(bucket.id() - bucket.id() % 100), bucket(bucket.id()));
    }

    private static void check(Container container, ItemStack empty, ItemStack full) {
        assertEquals(container.contents() == null, FluidContainers.contentsOf(full).isEmpty(), full.toString());
        if (container.contents() == null) return;
        FluidStack contents = new FluidStack(GTFluids.get(container.contents().fluid()), container.contents().amount());
        assertTrue(FluidStack.matches(contents, FluidContainers.contentsOf(full)), full.toString());
        assertTrue(ItemStack.matches(empty, FluidContainers.drain(full, contents.getAmount()).orElseThrow()), full.toString());
        container.filledFrom().forEach((fluid, amount) -> {
            var filled = FluidContainers.fill(empty, new FluidStack(GTFluids.get(fluid), amount)).orElseThrow();
            assertTrue(filled.container().is(full.getItem()), fluid);
            assertEquals(amount, filled.amount());
            assertTrue(FluidContainers.fill(empty, new FluidStack(GTFluids.get(fluid), amount - 1)).isEmpty());
        });
    }

    @Test
    void aBottleIsDrunkAndComesBack(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, bottle(905).copyWithCount(3));
            assertFalse(player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "Not hungry");
            player.getFoodData().setFoodLevel(10);
            assertTrue(player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND).getResult().consumesAction());
            assertEquals(32, player.getMainHandItem().getUseDuration(player));
            player.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem().finishUsingItem(site.level, player));
            assertEquals(2, player.getMainHandItem().getCount());
            assertEquals(1, player.getInventory().countItem(Items.GLASS_BOTTLE));
            assertEquals(14, player.getFoodData().getFoodLevel());

            // The last one leaves the bottle in the hand. Nothing is used up in creative mode.
            player.setItemInHand(InteractionHand.MAIN_HAND, bottle(905).finishUsingItem(site.level, player));
            assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE));
            player.setGameMode(GameType.CREATIVE);
            assertEquals(1, bottle(905).finishUsingItem(site.level, player).getCount());
            // Nobody drinks ink.
            assertFalse(bottle(32_000).use(site.level, player, InteractionHand.MAIN_HAND).getResult().consumesAction());
        });
    }

    @Test
    void whatOneDrinksFromAJugIsGone(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack jug = GTSmallTanks.byId().get(32_740).toStack();
            jug = FluidContainers.fill(jug, new FluidStack(GTFluids.get("milk"), 600)).orElseThrow().container();
            ServerPlayer player = TestPlayers.holding(site.level, jug);
            player.getFoodData().setFoodLevel(10);
            player.setXRot(-90); // Up into the sky.
            assertTrue(jug.use(site.level, player, InteractionHand.MAIN_HAND).getResult().consumesAction());
            assertEquals(32, jug.getUseDuration(player));
            jug = jug.finishUsingItem(site.level, player);
            jug = jug.finishUsingItem(site.level, player);
            assertEquals(100, FluidContainers.contentsOf(jug).getAmount());
            assertFalse(jug.use(site.level, player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "Not enough for a gulp");
        });
    }

    @Test
    void holyWaterCuresAndCloudedBottlesSurprise(MinecraftServer server) {
        TestSite.on(server, site -> {
            ZombieVillager villager = EntityType.ZOMBIE_VILLAGER.create(site.level);
            ServerPlayer player = TestPlayers.holding(site.level, bottle(1700).copyWithCount(2));
            assertFalse(player.getMainHandItem().interactLivingEntity(player, villager, InteractionHand.MAIN_HAND).consumesAction());
            villager.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
            assertTrue(player.getMainHandItem().interactLivingEntity(player, villager, InteractionHand.MAIN_HAND).consumesAction());
            assertTrue(villager.isConverting());
            assertFalse(villager.hasEffect(MobEffects.WEAKNESS));
            assertEquals(1, player.getMainHandItem().getCount());
        });
        Drinks.loot().forEach(loot -> assertFalse(CloudedBottleItem.stackOf(loot.item()).isEmpty()));
        RandomSource random = RandomSource.create(1);
        for (int i = 0; i < 100; i++) assertFalse(CloudedBottleItem.draw(random).isEmpty());
    }

    private static ItemStack use(TestSite site, ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack.use(site.level, player, InteractionHand.MAIN_HAND).getObject();
    }

    @Test
    void woodenBucketsScoopAndPour(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos ground = site.center().below();
            site.level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            player.setPos(Vec3.atBottomCenterOf(site.center().above()));
            player.setXRot(90);
            ItemStack empty = use(site, player, bucket(2301));
            assertTrue(empty.is(GTWoodenBuckets.byId().get(2300)), "The same metal: " + empty);
            assertTrue(site.level.getFluidState(site.center()).is(Fluids.WATER));
            assertTrue(use(site, player, empty).is(GTWoodenBuckets.byId().get(2301)));
            assertTrue(site.level.getBlockState(site.center()).isAir());
            // Milk stays where it is, and lava is too much for wood.
            assertTrue(use(site, player, bucket(2002)).is(GTWoodenBuckets.byId().get(2002)));
            site.level.setBlockAndUpdate(site.center(), Blocks.LAVA.defaultBlockState());
            assertTrue(use(site, player, bucket(2000)).isEmpty());
            assertTrue(site.level.getBlockState(site.center()).isAir());

            Cow cow = EntityType.COW.create(site.level);
            player.setItemInHand(InteractionHand.MAIN_HAND, bucket(2800));
            assertTrue(player.getMainHandItem().interactLivingEntity(player, cow, InteractionHand.MAIN_HAND).consumesAction());
            assertTrue(player.getMainHandItem().is(GTWoodenBuckets.byId().get(2802)));

            site.level.setBlockAndUpdate(ground, Blocks.CAULDRON.defaultBlockState());
            useFirst(site, player, bucket(2001), ground);
            assertTrue(player.getMainHandItem().is(GTWoodenBuckets.byId().get(2000)));
            assertEquals(3, site.level.getBlockState(ground).getValue(LayeredCauldronBlock.LEVEL));
            useFirst(site, player, bucket(2005), ground);
            assertTrue(player.getMainHandItem().is(GTWoodenBuckets.byId().get(2005)));
            player.setShiftKeyDown(true);
            useFirst(site, player, bucket(2005), ground);
            assertTrue(player.getMainHandItem().is(GTWoodenBuckets.byId().get(2000)), "Thrown away");
            assertTrue(bucket(2015).getCraftingRemainingItem().is(GTWoodenBuckets.byId().get(2000)));
        });
    }

    private static void useFirst(TestSite site, ServerPlayer player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atBottomCenterOf(pos.above()), Direction.UP, pos, false)));
    }
}
