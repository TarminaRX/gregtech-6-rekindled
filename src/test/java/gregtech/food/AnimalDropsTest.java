package gregtech.food;

import gregtech.machine.TestSite;
import gregtech.registry.GTFood;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is left of animals. */
@ExtendWith(EphemeralTestServerProvider.class)
class AnimalDropsTest {
    private static final int DEATHS = 4000;

    /** How many of each item one of them leaves on average. */
    private static Map<String, Double> average(TestSite site, EntityType<? extends LivingEntity> type, int looting, boolean isBurning) {
        LivingEntity animal = type.create(site.level);
        RandomSource random = RandomSource.create(5);
        Map<String, Double> average = new TreeMap<>();
        for (int i = 0; i < DEATHS; i++) {
            for (ItemStack stack : AnimalDrops.extra(animal, looting, isBurning, random)) {
                average.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), (double) stack.getCount() / DEATHS, Double::sum);
            }
        }
        return average;
    }

    @Test
    void everyAnimalHasItsOwn(MinecraftServer server) {
        TestSite.on(server, site -> {
            Map<String, Double> cow = average(site, EntityType.COW, 0, false);
            assertEquals(4 * 0.26, cow.get("food/hoof_cow"), 0.05);
            assertEquals(2 * 0.26, cow.get("food/horn_cow"), 0.05);
            assertEquals(2 * 0.41, average(site, EntityType.MOOSHROOM, 3, false).get("food/horn_cow"), 0.05);
            assertEquals(1, average(site, EntityType.WOLF, 0, false).get("food/dog_meat_raw"), 0.05);
            assertEquals(1, average(site, EntityType.WOLF, 0, true).get("food/dog_meat_cooked"), 0.05);
            assertTrue(average(site, EntityType.DONKEY, 0, false).get("food/donkey_raw") >= 2);
            assertTrue(average(site, EntityType.SKELETON_HORSE, 0, false).get("bone") >= 2);
            assertEquals(2 * 0.13, average(site, EntityType.ZOGLIN, 0, false).get("food/tusk_hoglin"), 0.05);
            assertEquals(Map.of(), average(site, EntityType.LLAMA, 0, false));

            Cow calf = EntityType.COW.create(site.level);
            calf.setBaby(true);
            assertEquals(List.of(), AnimalDrops.extra(calf, 3, false, RandomSource.create()));
        });
    }

    @Test
    void porkAndBeefHaveMoreVariety(MinecraftServer server) {
        TestSite.on(server, site -> {
            Map<String, Integer> found = new TreeMap<>();
            RandomSource random = RandomSource.create(5);
            for (int i = 0; i < DEATHS; i++) {
                List<ItemEntity> drops = List.of(new ItemEntity(site.level, 0, 0, 0, new ItemStack(Items.PORKCHOP)), new ItemEntity(site.level, 0, 0, 0, new ItemStack(Items.COOKED_BEEF)),
                        new ItemEntity(site.level, 0, 0, 0, new ItemStack(Items.LEATHER)));
                int scraps = AnimalDrops.improve(drops, false, random).size();
                found.merge("scraps", scraps, Integer::sum);
                drops.forEach(drop -> found.merge(BuiltInRegistries.ITEM.getKey(drop.getItem().getItem()).getPath(), drop.getItem().getCount(), Integer::sum));
            }
            assertEquals(DEATHS, found.get("leather"));
            for (String third : List.of("porkchop", "food/ham_raw", "cooked_beef", "food/rib_cooked", "food/rib_eye_steak_cooked")) assertEquals(DEATHS / 3.0, found.get(third), DEATHS / 15.0, third);
            assertEquals(DEATHS * 4 / 3.0, found.get("food/bacon_raw"), DEATHS / 10.0);
            assertEquals(DEATHS * 2 / 3.0, found.get("scraps"), DEATHS / 10.0);
        });
    }

    @Test
    void horsesAreRibsAsWellButRottenFleshIsNoMeat(MinecraftServer server) {
        TestSite.on(server, site -> {
            Map<String, Integer> found = new TreeMap<>();
            RandomSource random = RandomSource.create(5);
            for (int i = 0; i < DEATHS; i++) {
                List<ItemEntity> drops = List.of(new ItemEntity(site.level, 0, 0, 0, GTFood.food(1500).toStack()),
                        new ItemEntity(site.level, 0, 0, 0, new ItemStack(Items.ROTTEN_FLESH)));
                found.merge("scraps", AnimalDrops.improve(drops, true, random).size(), Integer::sum);
                drops.forEach(drop -> found.merge(BuiltInRegistries.ITEM.getKey(drop.getItem().getItem()).getPath(), drop.getItem().getCount(), Integer::sum));
            }
            assertEquals(DEATHS, found.get("rotten_flesh"));
            assertEquals(DEATHS / 2.0, found.get("food/rib_cooked"), DEATHS / 15.0);
            assertEquals(DEATHS / 2.0, found.get("food/horse_raw"), DEATHS / 15.0);
            assertEquals(DEATHS / 3.0, found.get("scraps"), DEATHS / 15.0);
        });
    }

    @Test
    void rabbitsSometimesLeaveACarrot(MinecraftServer server) {
        TestSite.on(server, site -> assertEquals(0.11, average(site, EntityType.RABBIT, 0, false).get("carrot"), 0.03));
    }

    @Test
    void breadNeedsDough(MinecraftServer server) {
        for (String removed : List.of("bread", "cookie", "cake", "golden_apple", "golden_carrot", "sugar_from_sugar_cane")) {
            assertFalse(server.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace(removed)).isPresent(), removed);
        }
        assertTrue(GTFood.food(6000).get().getDescriptionId().endsWith("bread_raw"));
    }
}
