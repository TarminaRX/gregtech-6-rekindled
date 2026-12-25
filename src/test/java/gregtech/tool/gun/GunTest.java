package gregtech.tool.gun;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Loading, shooting and what bullets do on their way. Steel has a tool quality of 2 and a density of 7.874, so a small bullet of it weighs
 * 97.2 kg, and a pistol of it hits for 2 × (2 × 0.5 + 97.2 / 50) = 5.888 at full speed, right in front of it.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class GunTest {
    private static final float VILLAGER_HEALTH = 20;
    private static final float FULL_STEEL_PISTOL = 2 * (1 + 1.9441975F);
    /** What Sharpness II adds, which steel gives its bullets. */
    private static final float SHARPNESS = 1.5F;

    @Test
    void magazinesHoldAsManyAsTheOriginal() {
        assertEquals(List.of(16, 8, 4), List.of(GunType.PISTOL.magazine(), GunType.CARBINE.magazine(), GunType.RIFLE.magazine()));
        assertEquals(List.of(10000L, 17500L, 25000L), List.of(GunType.PISTOL.power(), GunType.CARBINE.power(), GunType.RIFLE.power()));
        assertEquals(List.of(1F, 2F, 3F), List.of(GunType.PISTOL.magic(), GunType.CARBINE.magic(), GunType.RIFLE.magic()));
    }

    @Test
    void damageGrowsWithSpeedQualityAndWeight() {
        var steel = MaterialCatalog.get().material("Steel");
        var lead = MaterialCatalog.get().material("Lead");
        float steelBullet = BulletHit.massFactor(gregtech.projectile.ProjectileForm.SMALL_BULLET, steel);
        assertEquals(1.9441975F, steelBullet, 1e-6);
        assertEquals(FULL_STEEL_PISTOL, BulletHit.damage(10000, steel, steelBullet), 1e-5);
        // A carbine is no faster in effect, but its bullets are twice as heavy.
        float steelMedium = BulletHit.massFactor(gregtech.projectile.ProjectileForm.MEDIUM_BULLET, steel);
        assertEquals(2 * (1 + 2 * 1.9441975F), BulletHit.damage(17500, steel, steelMedium), 1e-5);
        // Lead is a quality lower, but heavier.
        assertEquals(1.5F * (0.5F + 2.8004937F), BulletHit.damage(7500, lead, BulletHit.massFactor(gregtech.projectile.ProjectileForm.SMALL_BULLET, lead)), 1e-5);
    }

    @Test
    void reloadingTakesFromTheColumnBelowOrElseFromTheBack(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack gun = plainPistol();
            ServerPlayer player = TestPlayers.holding(site.level, gun);
            player.getInventory().setItem(27, bullets("Steel", 64));
            player.setShiftKeyDown(true);
            gun.use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(16, Magazine.loaded(gun).getCount());
            assertEquals(48, player.getInventory().getItem(27).getCount());
            // Loaded already: sneaking takes them out again.
            gun.use(site.level, player, InteractionHand.MAIN_HAND);
            assertTrue(Magazine.loaded(gun).isEmpty());
            assertEquals(64, player.getInventory().getItem(27).getCount());

            // The column counts only if its lowest slot holds bullets. Then the nearest of them comes first.
            player.getInventory().setItem(27, ItemStack.EMPTY);
            player.getInventory().setItem(9, bullets("Steel", 3));
            player.getInventory().setItem(35, bullets("Lead", 5));
            gun.use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(5, Magazine.loaded(gun).getCount());
            assertTrue(player.getInventory().getItem(35).isEmpty());
            assertEquals(3, player.getInventory().getItem(9).getCount());
            gun.use(site.level, player, InteractionHand.MAIN_HAND);
            player.getInventory().setItem(18, bullets("Steel", 2));
            player.getInventory().setItem(27, bullets("Steel", 7));
            gun.use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(3, Magazine.loaded(gun).getCount());
            assertTrue(player.getInventory().getItem(9).isEmpty());

            // Bullets of another size do not fit.
            ItemStack rifle = Guns.RIFLE.get().create(ToolMaterials.of("Steel", "Wood"));
            ServerPlayer rifleman = TestPlayers.holding(site.level, rifle);
            rifleman.getInventory().setItem(20, bullets("Steel", 8));
            rifleman.setShiftKeyDown(true);
            rifle.use(site.level, rifleman, InteractionHand.MAIN_HAND);
            assertTrue(Magazine.loaded(rifle).isEmpty());
        });
    }

    @Test
    void shotsHurtUseUpABulletReturnTheBrassAndWearTheGun(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = shooter(site);
            Villager villager = villagerAt(site, 1);
            site.level.setBlockAndUpdate(new BlockPos(7, 201, 8), Blocks.STONE.defaultBlockState());
            ItemStack gun = player.getMainHandItem();
            gun.use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(VILLAGER_HEALTH - FULL_STEEL_PISTOL - SHARPNESS, villager.getHealth(), 1e-4);
            assertEquals(15, Magazine.loaded(gun).getCount());
            assertEquals(100, ToolWear.current(gun));
            ItemStack scrap = player.getInventory().items.stream().filter(stack -> stack.is(MaterialItemLookup.stack("scrapGt",
                    MaterialCatalog.get().material("Brass"), 1).getItem())).findFirst().orElseThrow();
            assertEquals(1, scrap.getCount());
        });
    }

    /** Each block of air on the way costs 200 of the pistol's 10,000. */
    @Test
    void bulletsSlowDownOnTheirWay(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = shooter(site);
            Villager villager = villagerAt(site, 7);
            site.level.setBlockAndUpdate(new BlockPos(12, 201, 8), Blocks.STONE.defaultBlockState());
            player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(VILLAGER_HEALTH - 8800 / 5000F * (1 + 1.9441975F) - SHARPNESS, villager.getHealth(), 1e-4);
        });
    }

    /** Water halves a bullet that is not faster than a pistol's, and stops any faster one. */
    @Test
    void waterSlowsBulletsDown(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = shooter(site);
            site.level.setBlock(new BlockPos(5, 201, 8), Blocks.WATER.defaultBlockState(), 2);
            Villager villager = villagerAt(site, 3);
            site.level.setBlockAndUpdate(new BlockPos(9, 201, 8), Blocks.STONE.defaultBlockState());
            player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(VILLAGER_HEALTH - 4800 / 5000F * (1 + 1.9441975F) - SHARPNESS, villager.getHealth(), 1e-4);
        });
    }

    /** Steel gives a gun Power II, so its bullets are 4,000 faster and water stops them. */
    @Test
    void theMaterialOfTheGunMakesItStronger(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack steel = Guns.PISTOL.get().create(ToolMaterials.of("Steel", "Wood"));
            var power = site.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.POWER);
            assertEquals(2, steel.getEnchantmentLevel(power));
            assertEquals(0, plainPistol().getEnchantmentLevel(power));
            Magazine.load(steel, bullets("Steel", 16));
            ServerPlayer player = TestPlayers.holding(site.level, steel);
            player.moveTo(4.5, 200, 8.5, -90, 0);
            site.level.setBlock(new BlockPos(5, 201, 8), Blocks.WATER.defaultBlockState(), 2);
            Villager villager = villagerAt(site, 3);
            site.level.setBlockAndUpdate(new BlockPos(9, 201, 8), Blocks.STONE.defaultBlockState());
            steel.use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(VILLAGER_HEALTH, villager.getHealth());
        });
    }

    @Test
    void stoneStopsBullets(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = shooter(site);
            site.level.setBlockAndUpdate(new BlockPos(6, 201, 8), Blocks.STONE.defaultBlockState());
            Villager villager = villagerAt(site, 7);
            player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(VILLAGER_HEALTH, villager.getHealth());
        });
    }

    @Test
    void glassShattersIntoScrapAndMelonsBurst(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = shooter(site);
            site.level.setBlockAndUpdate(new BlockPos(5, 201, 8), Blocks.GLASS.defaultBlockState());
            site.level.setBlockAndUpdate(new BlockPos(6, 201, 8), Blocks.MELON.defaultBlockState());
            site.level.setBlockAndUpdate(new BlockPos(7, 201, 8), Blocks.WHITE_WOOL.defaultBlockState());
            site.level.setBlockAndUpdate(new BlockPos(9, 201, 8), Blocks.STONE.defaultBlockState());
            List<ItemEntity> drops = site.itemsDroppedBy(() -> player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND));
            assertTrue(site.level.getBlockState(new BlockPos(5, 201, 8)).isAir());
            assertTrue(site.level.getBlockState(new BlockPos(6, 201, 8)).isAir());
            // Wool only slows it down, unless the bullet burns.
            assertTrue(site.level.getBlockState(new BlockPos(7, 201, 8)).is(Blocks.WHITE_WOOL));
            // A glass block holds nine units of glass, and a scrap a ninth of one.
            ItemStack glassScrap = MaterialItemLookup.stack("scrapGt", MaterialCatalog.get().material("Glass"), 1);
            assertEquals(81, drops.stream().filter(drop -> drop.getItem().is(glassScrap.getItem())).count());
            int slices = drops.stream().filter(drop -> drop.getItem().is(Items.MELON_SLICE)).mapToInt(drop -> drop.getItem().getCount()).sum();
            int seeds = drops.stream().filter(drop -> drop.getItem().is(Items.MELON_SEEDS)).mapToInt(drop -> drop.getItem().getCount()).sum();
            assertTrue(slices >= 1 && slices <= 6, "slices: " + slices);
            assertTrue(seeds >= 1 && seeds <= 3, "seeds: " + seeds);
        });
    }

    /** A rifle needs the Power enchantment to get above 25,000. */
    @Test
    void onlyTheFastestBulletsGoThroughArmour(MinecraftServer server) {
        TestSite.on(server, site -> {
            List<String> types = new ArrayList<>();
            Consumer<LivingIncomingDamageEvent> listener = event -> types.add(event.getSource().typeHolder().unwrapKey().orElseThrow().location().getPath());
            NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, listener);
            try {
                for (int power = 0; power <= 1; power++) {
                    ItemStack rifle = Guns.RIFLE.get().create(ToolMaterials.of("Nickel", "Wood"));
                    if (power > 0) rifle.enchant(site.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.POWER), power);
                    Magazine.load(rifle, MaterialItemLookup.stack("bulletGtLarge", MaterialCatalog.get().material("Steel"), 4));
                    ServerPlayer player = TestPlayers.holding(site.level, rifle);
                    player.moveTo(4.5, 200, 8.5, -90, 0);
                    Villager villager = villagerAt(site, 1);
                    site.level.setBlockAndUpdate(new BlockPos(7, 201, 8), Blocks.STONE.defaultBlockState());
                    rifle.use(site.level, player, InteractionHand.MAIN_HAND);
                    villager.discard();
                }
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
            }
            assertEquals(List.of("bullet", "piercing_bullet"), types);
        });
    }

    @Test
    void anEmptyGunOnlyClicks(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack gun = plainPistol();
            ServerPlayer player = TestPlayers.holding(site.level, gun);
            Villager villager = villagerAt(site, 5);
            player.moveTo(4.5, 200, 8.5, -90, 0);
            gun.use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(VILLAGER_HEALTH, villager.getHealth());
            assertEquals(0, ToolWear.current(gun));
        });
    }

    private static ServerPlayer shooter(TestSite site) {
        ItemStack gun = plainPistol();
        Magazine.load(gun, bullets("Steel", 16));
        ServerPlayer player = TestPlayers.holding(site.level, gun);
        player.moveTo(4.5, 200, 8.5, -90, 0);
        return player;
    }

    /** Standing in the line of fire, as many blocks ahead of the shooter. */
    private static Villager villagerAt(TestSite site, int blocksAhead) {
        Villager villager = EntityType.VILLAGER.create(site.level);
        villager.moveTo(4.5 + blocksAhead, 200, 8.5, 0, 0);
        site.level.addFreshEntity(villager);
        return villager;
    }

    /** As good as one of steel, but nickel gives a gun no enchantments. */
    private static ItemStack plainPistol() {
        return Guns.PISTOL.get().create(ToolMaterials.of("Nickel", "Wood"));
    }

    private static ItemStack bullets(String material, int count) {
        return MaterialItemLookup.stack("bulletGtSmall", MaterialCatalog.get().material(material), count);
    }
}
