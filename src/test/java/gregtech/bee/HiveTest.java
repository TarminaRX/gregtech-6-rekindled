package gregtech.bee;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTBees;
import gregtech.suit.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What falls out of a hive, and what its bees do to whom. */
@ExtendWith(EphemeralTestServerProvider.class)
class HiveTest {
    private static final int COLOR = 0x604000;

    private static List<ItemStack> family() {
        Genes genes = Genes.ofAnybody(new Random(1));
        return List.of(new ItemStack(GTBees.comb(Comb.HONEY), 4), BeeStacks.create(BeeKind.of(0), BeeStage.PRINCESS, 1, genes),
                BeeStacks.create(BeeKind.of(0), BeeStage.DRONE, 3, genes));
    }

    private static HiveBlockEntity place(TestSite site) {
        HiveBlockEntity hive = site.place(site.center(), "bumblehive", HiveBlockEntity.class);
        hive.settle(COLOR, family());
        return hive;
    }

    private static int count(List<ItemEntity> items, Item item) {
        return items.stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @Test
    void everybodyGetsTheBeesButOnlyAScoopTheHive(MinecraftServer server) {
        TestSite.on(server, site -> {
            try (StandIn scoop = StandIn.scoop()) {
                for (boolean hasScoop : new boolean[] {false, true}) {
                    place(site);
                    ServerPlayer player = TestPlayers.holding(site.level, hasScoop ? StandIn.scoopItem() : new ItemStack(Items.IRON_AXE));
                    List<ItemEntity> dropped = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center()));
                    for (ItemStack stack : family()) assertEquals(stack.getCount(), count(dropped, stack.getItem()), stack.toString());
                    List<ItemStack> hives = dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(GTBees.HIVE.asItem())).toList();
                    assertEquals(hasScoop ? 1 : 0, hives.size());
                    if (hasScoop) assertEquals(COLOR, hives.getFirst().get(GTBees.HIVE_COLOR));
                }
                place(site);
                ServerPlayer creative = TestPlayers.holding(site.level, ItemStack.EMPTY);
                creative.setGameMode(GameType.CREATIVE);
                List<ItemEntity> dropped = site.itemsDroppedBy(() -> creative.gameMode.destroyBlock(site.center()));
                assertEquals(4, count(dropped, GTBees.comb(Comb.HONEY)));
            }
        });
    }

    @Test
    void withoutAPlayerTheBeesAreLost(MinecraftServer server) {
        TestSite.on(server, site -> {
            place(site);
            assertTrue(site.itemsDroppedBy(() -> site.level.removeBlock(site.center(), false)).isEmpty());
            place(site);
            Vec3 center = Vec3.atCenterOf(site.center());
            List<ItemEntity> dropped = site.itemsDroppedBy(() ->
                    site.level.explode(null, center.x, center.y + 1, center.z, 4, Level.ExplosionInteraction.TNT));
            assertTrue(site.level.getBlockState(site.center()).isAir());
            assertEquals(0, count(dropped, GTBees.comb(Comb.HONEY)));
        });
    }

    @Test
    void theSunStandsStillElsewhere(MinecraftServer server) {
        var dimensions = server.registryAccess().registryOrThrow(Registries.DIMENSION_TYPE);
        assertTrue(HiveClimate.isAlwaysDay(dimensions.getOrThrow(BuiltinDimensionTypes.END)));
        assertFalse(HiveClimate.isAlwaysDay(dimensions.getOrThrow(BuiltinDimensionTypes.NETHER)));
    }

    @Test
    void clientsOnlyLearnItsColour(MinecraftServer server) {
        TestSite.on(server, site -> {
            HiveBlockEntity hive = place(site);
            CompoundTag sent = hive.getUpdateTag(site.level.registryAccess());
            assertEquals(1, sent.size());
            assertEquals(COLOR, sent.getInt("color"));
            HiveBlockEntity copy = new HiveBlockEntity(site.center(), hive.getBlockState());
            copy.loadWithComponents(hive.saveWithoutMetadata(site.level.registryAccess()), site.level.registryAccess());
            assertEquals(COLOR, copy.color());
            assertEquals(3, copy.contents().size());
            for (int i = 0; i < 3; i++) assertTrue(ItemStack.matches(family().get(i), copy.contents().get(i)));
        });
    }

    private static boolean isStung(TestSite site, EntityType<? extends LivingEntity> type, int kind) {
        LivingEntity target = type.create(site.level);
        target.setPos(Vec3.atCenterOf(site.center()));
        float before = target.getHealth();
        boolean hurt = Stings.sting(target, BeeKind.of(kind));
        assertEquals(hurt, target.getHealth() < before || target.isDeadOrDying(), type + " and " + kind);
        return hurt;
    }

    @Test
    void stingsHurtWhomTheyShould(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertTrue(isStung(site, EntityType.COW, 0));
            assertFalse(isStung(site, EntityType.COW, 800), "Bumbleshrooms are peaceful");
            for (int kind : new int[] {0, 600, 900}) {
                assertFalse(isStung(site, EntityType.SKELETON, kind));
                assertFalse(isStung(site, EntityType.SNOW_GOLEM, kind));
                assertFalse(isStung(site, EntityType.SKELETON_HORSE, kind));
            }
            assertFalse(isStung(site, EntityType.SKELETON, 300));
            assertTrue(isStung(site, EntityType.SNOW_GOLEM, 300));
            assertFalse(isStung(site, EntityType.BLAZE, 300), "It is fire");
            for (int kind : new int[] {10500, 20000, 20100, 20200, 20300}) assertTrue(isStung(site, EntityType.SKELETON, kind));
            for (int kind : new int[] {0, 300, 10500}) {
                assertFalse(isStung(site, EntityType.IRON_GOLEM, kind));
                assertFalse(isStung(site, EntityType.WITHER, kind));
            }
            Map.of(0, 1, 30, 4, 610, 8, 910, 4, 320, 6).forEach((kind, damage) -> {
                LivingEntity cow = EntityType.HORSE.create(site.level);
                cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
                cow.setHealth(100);
                cow.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.DIAMOND_HORSE_ARMOR));
                assertTrue(Stings.sting(cow, BeeKind.of(kind)));
                assertEquals(100 - damage, cow.getHealth(), 0.001, "Armour does not help against " + kind);
                assertEquals(kind == 320, cow.isOnFire());
            });
        });
    }

    @Test
    void aWholeSuitKeepsThemOff(MinecraftServer server) {
        TestSite.on(server, site -> {
            List<Item> suit = List.of(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS);
            List<EquipmentSlot> places = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
            try (StandIn tags = new StandIn()) {
                suit.forEach(piece -> tags.tag(piece, Protection.INSECTS.tag()));
                Mob zombie = EntityType.ZOMBIE.create(site.level);
                for (int piece = 0; piece < 3; piece++) zombie.setItemSlot(places.get(piece), new ItemStack(suit.get(piece)));
                assertTrue(Stings.sting(zombie, BeeKind.of(0)));
                zombie.invulnerableTime = 0;
                zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
                assertFalse(Stings.sting(zombie, BeeKind.of(0)));
            }
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            player.setGameMode(GameType.CREATIVE);
            assertFalse(Stings.sting(player, BeeKind.of(0)));
        });
    }

    @Test
    void anAngryQueenStingsAllAround(MinecraftServer server) {
        TestSite.on(server, site -> {
            BumbliaryBlockEntity hive = site.place(site.center(), "bumbliary", BumbliaryBlockEntity.class);
            Mob near = EntityType.PIG.create(site.level);
            Mob far = EntityType.PIG.create(site.level);
            BlockPos center = site.center();
            near.setPos(center.getX() + 4.5, center.getY(), center.getZ() + 0.5);
            far.setPos(center.getX() + 0.5, center.getY() + 5.5, center.getZ() + 0.5);
            assertTrue(site.level.addFreshEntity(near) && site.level.addFreshEntity(far));
            hive.sting(BeeKind.of(10));
            assertEquals(near.getMaxHealth() - 2, near.getHealth());
            assertEquals(far.getMaxHealth(), far.getHealth());
            assertNull(near.getLastHurtByMob());
        });
    }
}
