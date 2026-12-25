package gregtech.projectile;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialEnchantments;
import gregtech.material.MaterialEnchantments.Leveled;
import gregtech.material.MaterialEnchantments.Use;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Arrows and bullets of materials outside guns. Steel has a tool quality of 2, lead one of 1. */
@ExtendWith(EphemeralTestServerProvider.class)
class ProjectileTest {
    private static final double FULL_DRAW = 3;

    @Test
    void formsHaveTheNumbersOfTheOriginal() {
        assertEquals(List.of(1.00F, 1.50F, 1.50F, 1.75F, 2.00F), speeds());
        assertEquals(List.of(6F, 6F, 3F, 2.5F, 2F), List.of(ProjectileForm.values()).stream().map(ProjectileForm::precision).toList());
        assertEquals(List.of(1, 2, 1, 2, 3), List.of(ProjectileForm.values()).stream().map(ProjectileForm::lootingMultiplier).toList());
        assertEquals(List.of(true, true, false, false, false), List.of(ProjectileForm.values()).stream().map(ProjectileForm::dispensable).toList());
    }

    /** Looting counts more on bigger bullets, the rest is the same on all. */
    @Test
    void ammunitionHasTheEnchantmentsOfItsMaterial(MinecraftServer server) {
        ItemStack steel = arrows("Steel", 1);
        assertEquals(2, Enchanted.level(steel, Enchantments.SHARPNESS, server.registryAccess()));
        assertFalse(steel.isEnchanted(), "Nothing is stored");
        int looting = 0;
        for (Material material : MaterialCatalog.get().materials()) {
            for (Leveled given : MaterialEnchantments.of(material, Use.AMMO)) {
                if (!given.id().equals("minecraft:looting")) continue;
                for (ProjectileForm form : ProjectileForm.values()) {
                    ItemStack stack = MaterialItemLookup.stack(form.formName(), material, 1);
                    if (stack.isEmpty()) continue;
                    assertEquals(given.level() * form.lootingMultiplier(), Enchanted.level(stack, Enchantments.LOOTING, server.registryAccess()), stack.toString());
                    looting++;
                }
            }
        }
        assertTrue(looting >= 5, "Only " + looting);
    }

    @Test
    void bulletsTellTheirDamageInHearts() {
        assertEquals("2.0", BulletTooltip.damage(ProjectileForm.SMALL_BULLET, material("Steel")));
        assertEquals("4.0", BulletTooltip.damage(ProjectileForm.MEDIUM_BULLET, material("Steel")));
        assertEquals("6.0", BulletTooltip.damage(ProjectileForm.LARGE_BULLET, material("Steel")));
        assertEquals("3.0", BulletTooltip.damage(ProjectileForm.SMALL_BULLET, material("Lead")));
        assertEquals("0.5", BulletTooltip.damage(ProjectileForm.SMALL_BULLET, material("Empty")));
    }

    @Test
    void arrowsHitHarderWithBetterHeads() {
        assertEquals(9, MaterialArrow.normalDamage(FULL_DRAW, 2, material("Steel")));
        assertEquals(6, MaterialArrow.normalDamage(FULL_DRAW, 2, material("Lead")));
        assertEquals(6, MaterialArrow.normalDamage(FULL_DRAW, 2, null));
        assertEquals(3, MaterialArrow.normalDamage(1.0001, 2, material("Lead")));
        assertEquals(1F, BowShooting.power(20));
        assertEquals(1F, BowShooting.power(40));
        assertEquals((0.25F + 1) / 3, BowShooting.power(10), 1e-6);
    }

    @Test
    void headlessArrowsAreNoProjectiles() {
        assertFalse(ProjectileForm.isProjectile(arrows("Empty", 1), ProjectileKind.ARROW));
        assertTrue(ProjectileForm.isProjectile(arrows("Steel", 1), ProjectileKind.ARROW));
        assertFalse(ProjectileForm.isProjectile(arrows("Steel", 1), ProjectileKind.BULLET_SMALL));
        assertTrue(ProjectileForm.isProjectile(MaterialItemLookup.stack("bulletGtLarge", material("Steel"), 1), ProjectileKind.BULLET_LARGE));
    }

    @Test
    void bowsShootArrowsOfMaterialsFirstFromAnywhere(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack bow = new ItemStack(Items.BOW);
            ServerPlayer player = TestPlayers.holding(site.level, bow);
            player.moveTo(8.5, 200, 8.5, -90, 0);
            player.getInventory().setItem(3, new ItemStack(Items.ARROW, 10));
            player.getInventory().setItem(30, arrows("Steel", 5));
            List<Entity> shot = spawnedBy(site, () -> bow.releaseUsing(site.level, player, bow.getUseDuration(player) - 20));
            MaterialArrow arrow = assertInstanceOf(MaterialArrow.class, shot.getFirst());
            assertEquals(1, shot.size());
            assertTrue(ItemStack.isSameItemSameComponents(arrows("Steel", 1), arrow.arrowItem()));
            assertEquals(FULL_DRAW, arrow.getDeltaMovement().length(), 0.05);
            assertTrue(arrow.isCritArrow());
            assertEquals(AbstractArrow.Pickup.ALLOWED, arrow.pickup);
            assertEquals(4, player.getInventory().getItem(30).getCount());
            assertEquals(10, player.getInventory().getItem(3).getCount());
            assertEquals(1, bow.getDamageValue());

            // Light arrows fly half as fast again.
            player.getInventory().setItem(30, ItemStack.EMPTY);
            player.getInventory().setItem(31, MaterialItemLookup.stack("arrowGtPlastic", material("Steel"), 1));
            List<Entity> light = spawnedBy(site, () -> bow.releaseUsing(site.level, player, bow.getUseDuration(player) - 20));
            assertEquals(1.5 * FULL_DRAW, light.getFirst().getDeltaMovement().length(), 0.05);
            assertTrue(player.getInventory().getItem(31).isEmpty());
        });
    }

    @Test
    void arrowsHurtByTheirHead(MinecraftServer server) {
        TestSite.on(server, site -> {
            Villager villager = EntityType.VILLAGER.create(site.level);
            villager.moveTo(8.5, 200, 8.5);
            site.level.addFreshEntity(villager);
            MaterialArrow arrow = new MaterialArrow(site.level, 6.5, 201, 8.5, arrows("Steel", 1));
            arrow.setDeltaMovement(FULL_DRAW, 0, 0);
            arrow.onHitEntity(new EntityHitResult(villager));
            // Steel gives its arrows Sharpness II.
            assertEquals(20 - 9 - 1.5, villager.getHealth(), 1e-5);
            assertTrue(arrow.isRemoved());
        });
    }

    @Test
    void arrowsKeepTheirItemAndVanishAfterTwoAndAHalfMinutes(MinecraftServer server) {
        TestSite.on(server, site -> {
            MaterialArrow arrow = new MaterialArrow(site.level, 8.5, 201, 8.5, arrows("Bronze", 3));
            arrow.setNoGravity(true);
            site.level.addFreshEntity(arrow);
            CompoundTag saved = arrow.saveWithoutId(new CompoundTag());
            MaterialArrow loaded = new MaterialArrow(Projectiles.ARROW.get(), site.level);
            loaded.load(saved);
            assertTrue(ItemStack.isSameItemSameComponents(arrows("Bronze", 1), loaded.arrowItem()));
            assertEquals(1, loaded.arrowItem().getCount());
            for (int tick = 0; tick < MaterialArrow.LIFETIME; tick++) arrow.tick();
            assertFalse(arrow.isRemoved());
            arrow.tick();
            assertTrue(arrow.isRemoved());
        });
    }

    @Test
    void dispensersShootArrowsButDropEverythingElse(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            BlockState state = Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST);
            site.level.setBlockAndUpdate(pos, state);
            BlockSource source = new BlockSource(site.level, pos, state, (DispenserBlockEntity) site.level.getBlockEntity(pos));
            ItemStack stack = arrows("Steel", 5);
            List<Entity> shot = spawnedBy(site, () -> DispenserBlock.DISPENSER_REGISTRY.get(stack.getItem()).dispense(source, stack));
            MaterialArrow arrow = assertInstanceOf(MaterialArrow.class, shot.getFirst());
            assertEquals(4, stack.getCount());
            assertEquals(1.1, arrow.getDeltaMovement().length(), 0.3);
            assertTrue(arrow.getDeltaMovement().x > 0);
            assertFalse(DispenserBlock.DISPENSER_REGISTRY.containsKey(arrows("Empty", 1).getItem()));
            assertFalse(DispenserBlock.DISPENSER_REGISTRY.containsKey(MaterialItemLookup.stack("bulletGtSmall", material("Steel"), 1).getItem()));
        });
    }

    @Test
    void oneInSixteenArrowsOfSkeletonsIsOfTenMaterials() {
        assertEquals(List.of("Steel", "AnnealedCopper", "AstralSilver", "BismuthBronze", "Platinum", "Netherite", "Efrine", "Rubber", "DamascusSteel", "Craponite"),
                SkeletonArrows.MATERIALS);
        RandomSource random = RandomSource.create(6);
        int special = 0;
        Set<String> seen = new HashSet<>();
        int draws = 16 * 1000;
        for (int i = 0; i < draws; i++) {
            ItemStack arrow = SkeletonArrows.choose(random);
            if (arrow.isEmpty()) continue;
            special++;
            seen.add(ProjectileForm.projectile(arrow, ProjectileKind.ARROW).orElseThrow().name());
        }
        assertEquals(1000, special, 100);
        assertEquals(Set.copyOf(SkeletonArrows.MATERIALS), seen);
    }

    @Test
    void skeletonArrowsKeepEverythingButTheirItem(MinecraftServer server) {
        TestSite.on(server, site -> {
            Skeleton skeleton = EntityType.SKELETON.create(site.level);
            skeleton.moveTo(8.5, 200, 8.5);
            Arrow plain = new Arrow(site.level, skeleton, new ItemStack(Items.ARROW), null);
            plain.setDeltaMovement(new Vec3(1, 0.5, 0));
            plain.setBaseDamage(3.5);
            MaterialArrow special = MaterialArrow.replacing(plain, arrows("Platinum", 1));
            assertEquals(plain.getDeltaMovement(), special.getDeltaMovement());
            assertEquals(3.5, special.getBaseDamage());
            assertEquals(skeleton, special.getOwner());
            assertEquals(AbstractArrow.Pickup.DISALLOWED, special.pickup);
            assertTrue(ItemStack.isSameItemSameComponents(arrows("Platinum", 1), special.arrowItem()));
        });
    }

    @Test
    void hittingWithAnArrowUsesItUp(MinecraftServer server) {
        ItemStack[] held = new ItemStack[1];
        TestSite.on(server, site -> {
            held[0] = arrows("Steel", 3);
            ServerPlayer player = TestPlayers.holding(site.level, held[0]);
            Villager villager = EntityType.VILLAGER.create(site.level);
            villager.moveTo(9.5, 200, 8.5);
            site.level.addFreshEntity(villager);
            player.attack(villager);
        });
        // Only once the hit is over.
        server.submit(() -> {}).join();
        assertEquals(2, held[0].getCount());
    }

    private static List<Entity> spawnedBy(TestSite site, Runnable action) {
        List<Entity> spawned = new ArrayList<>();
        Consumer<EntityJoinLevelEvent> listener = event -> {
            if (event.getLevel() == site.level && event.getEntity() instanceof AbstractArrow) spawned.add(event.getEntity());
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, listener);
        action.run();
        NeoForge.EVENT_BUS.unregister(listener);
        return spawned;
    }

    private static List<Float> speeds() {
        return List.of(ProjectileForm.values()).stream().map(ProjectileForm::speed).toList();
    }

    private static Material material(String name) {
        return MaterialCatalog.get().material(name);
    }

    private static ItemStack arrows(String material, int count) {
        return MaterialItemLookup.stack("arrowGtWood", material(material), count);
    }
}
