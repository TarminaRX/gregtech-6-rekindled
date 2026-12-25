package gregtech.food;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTFood;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Food for others than players. */
@ExtendWith(EphemeralTestServerProvider.class)
class AnimalFeedingTest {
    private static <T extends Entity> T place(TestSite site, EntityType<T> type) {
        T entity = type.create(site.level);
        entity.setPos(site.center().getCenter());
        return entity;
    }

    private static ItemStack can(int number) {
        return GTFood.items().entrySet().stream().filter(entry -> entry.getKey().isCan() && entry.getKey().meta() == number)
                .findFirst().orElseThrow().getValue().toStack(2);
    }

    @Test
    void dogsEatRibsAndCannedMeat(MinecraftServer server) {
        TestSite.on(server, site -> {
            Wolf wolf = place(site, EntityType.WOLF);
            ServerPlayer player = TestPlayers.holding(site.level, GTFood.food(1200).toStack(2));
            wolf.tame(player);
            wolf.setHealth(5);
            assertTrue(wolf.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction());
            assertEquals(5 + 2 * 3, wolf.getHealth(), "Twice as much as in the original, like the health of dogs since then");
            assertEquals(1, player.getMainHandItem().getCount());
            wolf.setHealth(wolf.getMaxHealth());
            player.setItemInHand(InteractionHand.MAIN_HAND, can(51));
            wolf.mobInteract(player, InteractionHand.MAIN_HAND);
            assertTrue(wolf.isInLove());
        });
    }

    @Test
    void catsAndPigsHaveTheirFood(MinecraftServer server) {
        TestSite.on(server, site -> {
            Cat cat = place(site, EntityType.CAT);
            Pig pig = place(site, EntityType.PIG);
            assertTrue(cat.isFood(can(61)));
            assertTrue(cat.isFood(can(56)));
            assertFalse(cat.isFood(can(21)));
            assertTrue(pig.isFood(GTFood.appleCore()));
            assertFalse(pig.isFood(GTFood.food(1200).toStack()));
        });
    }

    @Test
    void chocolateIsPoison(MinecraftServer server) {
        TestSite.on(server, site -> {
            Wolf wolf = place(site, EntityType.WOLF);
            ServerPlayer player = TestPlayers.holding(site.level, GTFood.food(32109).toStack(2));
            assertTrue(AnimalFeeding.feed(player, InteractionHand.MAIN_HAND, wolf).consumesAction());
            assertEquals(120, wolf.getEffect(MobEffects.POISON).getDuration());
            assertEquals(1, player.getMainHandItem().getCount());
            assertEquals(InteractionResult.PASS, AnimalFeeding.feed(player, InteractionHand.MAIN_HAND, place(site, EntityType.VILLAGER)));
        });
    }

    @Test
    void aPillCuresZombies(MinecraftServer server) {
        TestSite.on(server, site -> {
            ZombieVillager villager = place(site, EntityType.ZOMBIE_VILLAGER);
            ServerPlayer player = TestPlayers.holding(site.level, GTFood.food(31999).toStack());
            assertTrue(AnimalFeeding.feed(player, InteractionHand.MAIN_HAND, villager).consumesAction());
            assertTrue(villager.isConverting());
            assertTrue(player.getMainHandItem().isEmpty());
        });
    }
}
