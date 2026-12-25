package gregtech.suit;

import gregtech.TestPlayers;
import gregtech.machine.ChemicalDamage;
import gregtech.machine.HeatDamage;
import gregtech.machine.TestSite;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTReactors;
import gregtech.registry.GTSuits;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the suits keep away, and that everything that hurts asks for them. */
@ExtendWith(EphemeralTestServerProvider.class)
class SuitTest {
    private static LivingEntity creature(TestSite site, EntityType<? extends LivingEntity> type) {
        LivingEntity creature = type.create(site.level);
        creature.setPos(site.center().getCenter());
        return creature;
    }

    private static void wear(LivingEntity creature, SuitKind kind) {
        GTSuits.suit(kind).forEach((piece, item) -> creature.setItemSlot(piece.getSlot(), item.toStack()));
    }

    private static Set<Protection> protections(LivingEntity creature) {
        Set<Protection> all = EnumSet.noneOf(Protection.class);
        for (Protection protection : Protection.values()) if (protection.covers(creature)) all.add(protection);
        return all;
    }

    @Test
    void everySuitProtectsFromItsOwn(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (SuitKind kind : SuitKind.values()) {
                LivingEntity villager = creature(site, EntityType.VILLAGER);
                wear(villager, kind);
                assertEquals(kind.protections(), protections(villager), kind.path());
                villager.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
                assertEquals(Set.of(), protections(villager), "Without boots it is worthless");
            }
            LivingEntity mixed = creature(site, EntityType.VILLAGER);
            wear(mixed, SuitKind.HEAT);
            mixed.setItemSlot(EquipmentSlot.HEAD, GTSuits.suit(SuitKind.UNIVERSAL).get(ArmorItem.Type.HELMET).toStack());
            assertEquals(Set.of(Protection.HEAT), protections(mixed));
            GTReactors.radiationSuit().forEach((piece, item) -> mixed.setItemSlot(piece.getSlot(), item.toStack()));
            assertEquals(Set.of(Protection.RADIATION), protections(mixed));
        });
    }

    @Test
    void someNeedNoSuit(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertEquals(Set.of(Protection.RADIATION, Protection.GAS, Protection.INSECTS), protections(creature(site, EntityType.IRON_GOLEM)));
            assertFalse(Protection.GAS.isWornBy(creature(site, EntityType.IRON_GOLEM)), "Acid eats iron");
            assertEquals(Set.of(Protection.HEAT), protections(creature(site, EntityType.MAGMA_CUBE)));
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            assertEquals(Set.of(), protections(player));
            player.setGameMode(GameType.CREATIVE);
            assertEquals(Set.of(Protection.values()), protections(player));
        });
    }

    @Test
    void whatHurtsAsksForSuits(MinecraftServer server) {
        TestSite.on(server, site -> {
            LivingEntity bare = creature(site, EntityType.VILLAGER);
            assertTrue(HeatDamage.touch(bare, 1000, 5));
            assertTrue(HeatDamage.touch(bare, 100, 5));
            assertTrue(ChemicalDamage.apply(bare, 1));
            assertTrue(bare.hasEffect(MobEffects.POISON));
            assertTrue(bare.getHealth() < bare.getMaxHealth());

            LivingEntity hot = creature(site, EntityType.VILLAGER);
            wear(hot, SuitKind.HEAT);
            assertFalse(HeatDamage.touch(hot, 1000, 5));
            assertTrue(HeatDamage.touch(hot, 100, 5));
            LivingEntity cold = creature(site, EntityType.VILLAGER);
            wear(cold, SuitKind.FROST);
            assertFalse(HeatDamage.touch(cold, 100, 5));
            assertEquals(cold.getMaxHealth(), cold.getHealth());
            LivingEntity chemist = creature(site, EntityType.VILLAGER);
            wear(chemist, SuitKind.GAS);
            assertFalse(ChemicalDamage.apply(chemist, 1));
            assertFalse(chemist.hasEffect(MobEffects.POISON));
        });
    }

    @Test
    void hotIngotsBurnWhoCarriesThem(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack hot = MaterialCatalog.get().materials().stream().map(material -> MaterialItemLookup.stack("ingotHot", material, 1))
                    .filter(stack -> !stack.isEmpty()).findFirst().orElseThrow();
            assertEquals(3, HotItems.damageOf(hot));
            assertEquals(0, HotItems.damageOf(MaterialItemLookup.stack("ingot", MaterialCatalog.get().material("Steel"), 1)));
            assertEquals(0, HotItems.damageOf(ItemStack.EMPTY));
        });
    }

    @Test
    void theyWearOutAndMeltDown(MinecraftServer server) {
        GTSuits.suit(SuitKind.HEAT).forEach((piece, item) -> {
            ItemStack stack = item.toStack();
            assertEquals(128, stack.getMaxDamage());
            assertEquals(1, item.get().getDefense());
            assertEquals(0, item.get().getEnchantmentValue());
            assertFalse(item.get().isValidRepairItem(stack, MaterialItemLookup.stack("foil", MaterialCatalog.get().material("Aluminium"), 1)));
        });
        // Eight foils of a quarter each, as the exported smelter recipe says.
        ItemStack shirt = GTSuits.suit(SuitKind.HEAT).get(ArmorItem.Type.CHESTPLATE).toStack();
        assertEquals(List.of(new MaterialAmount("Aluminium", 2 * MaterialUnits.UNIT)), ItemContents.of(shirt).orElseThrow());
        shirt.setDamageValue(64);
        assertEquals(List.of(new MaterialAmount("Aluminium", MaterialUnits.UNIT)), ItemContents.of(shirt).orElseThrow());
        assertEquals(6, ItemContents.of(GTSuits.suit(SuitKind.UNIVERSAL).get(ArmorItem.Type.HELMET).toStack()).orElseThrow().size(),
                "Rubber, asbestos, aluminium, lead, glass and steel");
    }
}
