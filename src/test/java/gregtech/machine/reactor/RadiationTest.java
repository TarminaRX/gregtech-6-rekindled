package gregtech.machine.reactor;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTReactors;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What radiation does to players and animals. */
@ExtendWith(EphemeralTestServerProvider.class)
class RadiationTest {
    private static ItemStack dust(String material, int count) {
        return MaterialItemLookup.stack("dust", MaterialCatalog.get().material(material), count);
    }

    private static int dose(ServerPlayer player) {
        return player.getData(GTReactors.RADIATION_DOSE);
    }

    private static void wearSuit(ServerPlayer player) {
        GTReactors.radiationSuit().forEach((type, piece) -> player.setItemSlot(type.getSlot(), piece.toStack()));
    }

    @Test
    void allRadioactiveMaterialsExist() {
        assertEquals(14, Radiation.levels().size());
        Radiation.levels().keySet().forEach(material -> MaterialCatalog.get().material(material));
    }

    @Test
    void itemsRadiateLikeTheirMaterial(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            assertEquals(1, Radiation.levelOf(dust("Plutonium", 1)));
            assertEquals(3, Radiation.levelOf(dust("Plutonium241", 1)));
            assertEquals(0, Radiation.levelOf(dust("Uranium", 1)), "Uranium-238 is harmless");
            assertEquals(2, Radiation.levelOf(GTTools.SWORD.get().create(ToolMaterials.of("Uranium235", "Wood"))));
            assertEquals(0, Radiation.levelOf(ReactorSite.rod(ReactorSite.NAQUADRIA)), "As in the original, rods are shielded");
            assertEquals(0, Radiation.levelOf(ItemStack.EMPTY));
        });
    }

    @Test
    void whoCarriesItGetsIll(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            ServerPlayer player = site.player(dust("Plutonium", 10));
            RadiationSickness.irradiateByInventory(player);
            assertEquals(10, dose(player));
            RadiationSickness.attack(player);
            assertTrue(player.getActiveEffects().isEmpty(), "That little is harmless");

            player.getInventory().setItem(20, dust("Naquadria", 4));
            RadiationSickness.irradiateByInventory(player);
            assertEquals(40, dose(player));
            RadiationSickness.attack(player);
            assertTrue(player.hasEffect(MobEffects.POISON));
            assertFalse(player.hasEffect(MobEffects.WEAKNESS));

            RadiationSickness.irradiateByInventory(player);
            RadiationSickness.attack(player);
            assertEquals(70, dose(player));
            assertEquals(0, player.getEffect(MobEffects.WEAKNESS).getAmplifier());
            for (int i = 0; i < 5; i++) RadiationSickness.irradiateByInventory(player);
            assertEquals(Radiation.HIGHEST_DOSE, dose(player));
            RadiationSickness.attack(player);
            assertTrue(player.hasEffect(MobEffects.WITHER));
            assertEquals(2, player.getEffect(MobEffects.WEAKNESS).getAmplifier());
        });
    }

    @Test
    void aFullSuitProtects(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            ServerPlayer player = site.player(dust("Naquadria", 64));
            wearSuit(player);
            RadiationSickness.irradiateByInventory(player);
            assertEquals(0, dose(player));
            player.setItemSlot(ArmorItem.Type.BOOTS.getSlot(), ItemStack.EMPTY);
            RadiationSickness.irradiateByInventory(player);
            assertEquals(Radiation.HIGHEST_DOSE, dose(player));

            ServerPlayer creative = site.player(dust("Naquadria", 64));
            creative.setGameMode(GameType.CREATIVE);
            RadiationSickness.irradiateByInventory(creative);
            assertEquals(0, dose(creative));
        });
    }

    @Test
    void distanceMakesItWeaker(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos source = site.center();
            LivingEntity near = animal(site, EntityType.COW, 2);
            LivingEntity far = animal(site, EntityType.COW, 5);
            LivingEntity zombie = animal(site, EntityType.ZOMBIE, 2);
            LivingEntity spider = animal(site, EntityType.SPIDER, 2);
            Radiation.spread(site.site.level, source, 5, 200);
            // Three are left after two blocks, which is a level of 1.
            assertEquals(3 * 130, near.getEffect(MobEffects.WITHER).getDuration());
            assertEquals(0, near.getEffect(MobEffects.WITHER).getAmplifier());
            assertNull(far.getEffect(MobEffects.WITHER));
            assertTrue(zombie.getActiveEffects().isEmpty() && spider.getActiveEffects().isEmpty());
            Radiation.spread(site.site.level, source, 32, 200);
            assertEquals(3 * 130 + 3 * 130 * 30, near.getEffect(MobEffects.WITHER).getDuration());
            assertEquals(2, near.getEffect(MobEffects.WITHER).getAmplifier());
            assertTrue(far.hasEffect(MobEffects.WITHER));
        });
    }

    private static LivingEntity animal(ReactorSite site, EntityType<? extends LivingEntity> type, int distance) {
        LivingEntity animal = type.create(site.site.level);
        animal.setPos(site.center().getX() + distance, site.center().getY(), site.center().getZ());
        site.site.level.addFreshEntity(animal);
        return animal;
    }

    @Test
    void touchingARunningCoreHurts(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            ReactorCoreBlockEntity core = site.core(site.center(), 1, ReactorSite.URANIUM_235);
            ServerPlayer player = site.player(ItemStack.EMPTY);
            core.touch(player);
            assertEquals(0, dose(player));
            core.process().setCoolant(Coolant.HELIUM, 1_000);
            site.tick(1, core);
            core.touch(player);
            assertEquals(3, dose(player));
        });
    }

    @Test
    void radioactiveSwordsMakeIll(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            LivingEntity cow = animal(site, EntityType.COW, 1);
            ServerPlayer player = site.player(GTTools.SWORD.get().create(ToolMaterials.of("Plutonium", "Wood")));
            cow.hurt(site.site.level.damageSources().playerAttack(player), 1);
            assertTrue(cow.hasEffect(MobEffects.WITHER));
        });
    }
}
