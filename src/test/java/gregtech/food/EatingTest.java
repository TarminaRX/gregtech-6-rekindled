package gregtech.food;

import gregtech.GregTech;
import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.food.FoodStat.Doses;
import gregtech.registry.GTFood;
import gregtech.registry.GTReactors;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What eating does to players. */
@ExtendWith(EphemeralTestServerProvider.class)
class EatingTest {
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final int RADAWAY = 31001;
    private static final int CURE_ALL = 31999;
    private static final int BUTTER = 32117;

    private static void withPlayer(MinecraftServer server, Consumer<ServerPlayer> test) {
        server.executeBlocking(() -> test.accept(TestPlayers.holding(TestLevels.overworld(server), ItemStack.EMPTY)));
    }

    private static FoodStat food(int meta) {
        return FoodStats.ofItem(FOOD, meta).orElseThrow();
    }

    private static int amplifier(ServerPlayer player, Holder<MobEffect> effect) {
        return player.hasEffect(effect) ? player.getEffect(effect).getAmplifier() : -1;
    }

    private static void have(ServerPlayer player, Doses doses) {
        player.removeAllEffects();
        player.setData(GTFood.BODY, Body.CLEAN.plus(doses));
        Overdose.attack(player);
    }

    @Test
    void foodFillsAndBuildsUp(MinecraftServer server) {
        withPlayer(server, player -> {
            player.getFoodData().setFoodLevel(5);
            player.getFoodData().setSaturation(0);
            Eating.swallow(player, food(BUTTER));
            assertEquals(6, player.getFoodData().getFoodLevel());
            assertEquals(6, player.getFoodData().getSaturationLevel(), "Never more than the food itself");
            assertEquals(new Body(0, 0, 0, 0, 80), player.getData(GTFood.BODY));
            Eating.swallow(player, food(BUTTER));
            assertEquals(Body.MOST, player.getData(GTFood.BODY).fat());
        });
    }

    @Test
    void theBodyRecovers(MinecraftServer server) {
        withPlayer(server, player -> {
            player.setData(GTFood.BODY, new Body(3, 0, 1, 2, 0));
            Overdose.recover(player);
            Overdose.recover(player);
            assertEquals(new Body(1, 0, 0, 0, 0), player.getData(GTFood.BODY));
        });
    }

    @Test
    void tooMuchHasStages(MinecraftServer server) {
        withPlayer(server, player -> {
            have(player, new Doses(24, 24, 24, 24, 24, 0));
            assertTrue(player.getActiveEffects().isEmpty());
            have(player, new Doses(25, 0, 25, 0, 0, 0));
            assertEquals(0, amplifier(player, MobEffects.DAMAGE_BOOST));
            assertEquals(-1, amplifier(player, MobEffects.CONFUSION));
            assertEquals(0, amplifier(player, MobEffects.HUNGER));
            have(player, new Doses(0, 50, 0, 0, 0, 0));
            assertEquals(1, amplifier(player, MobEffects.DIG_SPEED));
            assertEquals(0, amplifier(player, MobEffects.WEAKNESS));
            have(player, new Doses(0, 0, 0, 75, 0, 0));
            assertEquals(2, amplifier(player, MobEffects.MOVEMENT_SPEED));
            assertEquals(2, amplifier(player, MobEffects.JUMP));
            assertEquals(1, amplifier(player, MobEffects.DIG_SLOWDOWN));
            assertEquals(20, player.getHealth());
        });
    }

    @Test
    void anOverdoseKillsThroughArmorAndResistance(MinecraftServer server) {
        withPlayer(server, player -> {
            have(player, new Doses(0, 0, 0, 0, 100, 0));
            assertEquals(3, amplifier(player, MobEffects.DAMAGE_RESISTANCE));
            assertEquals(2, amplifier(player, MobEffects.MOVEMENT_SLOWDOWN));
        });
        for (String death : List.of("alcohol", "caffeine", "dehydration", "sugar", "fat", "exploded")) {
            Holder<DamageType> type = server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(
                    ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id(death)));
            assertTrue(type.is(DamageTypeTags.BYPASSES_ARMOR) && type.is(DamageTypeTags.BYPASSES_EFFECTS), death);
        }
    }

    @Test
    void pillsHelp(MinecraftServer server) {
        withPlayer(server, player -> {
            player.setData(GTReactors.RADIATION_DOSE, 70);
            Eating.swallow(player, food(RADAWAY));
            assertEquals(20, player.getData(GTReactors.RADIATION_DOSE));
            player.setData(GTFood.BODY, new Body(100, 100, 100, 100, 100));
            Overdose.attack(player);
            Eating.swallow(player, food(CURE_ALL));
            assertEquals(Body.CLEAN, player.getData(GTFood.BODY));
            assertEquals(0, player.getData(GTReactors.RADIATION_DOSE));
            assertFalse(player.hasEffect(MobEffects.CONFUSION));
            assertEquals(100, amplifier(player, MobEffects.REGENERATION));
        });
    }

    @Test
    void bottlesAreKnownAsWell() {
        FoodStat ketchup = FoodStats.ofItem("gregtech:gt.multiitem.bottles", 3101).orElseThrow();
        assertTrue(ketchup.isDrink());
        assertFalse(FoodStats.ofItem("gregtech:gt.multiitem.bottles", 2201).isPresent(), "Nobody drinks dye");
    }
}
