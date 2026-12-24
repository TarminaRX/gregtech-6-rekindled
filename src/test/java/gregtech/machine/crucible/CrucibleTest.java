package gregtech.machine.crucible;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class CrucibleTest {
    private static final long UNIT = MaterialUnits.UNIT;

    @Test
    void hoppersThrowItemsInFromAboveOnly(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            var above = site.level.getCapability(Capabilities.ItemHandler.BLOCK, crucible.getBlockPos(), Direction.UP);
            var beside = site.level.getCapability(Capabilities.ItemHandler.BLOCK, crucible.getBlockPos(), Direction.NORTH);
            ItemStack ingots = MaterialItemLookup.stack("ingot", MaterialCatalog.get().material("Copper"), 3);
            assertEquals(3, beside.insertItem(0, ingots, false).getCount());
            assertTrue(above.insertItem(0, ingots, false).isEmpty());
            assertEquals(1, above.insertItem(0, ingots.copyWithCount(1), false).getCount(), "Only when the last ones have melted");
            // One item goes in per tick.
            site.tick(2, crucible);
            assertEquals(2 * UNIT, amountOf(crucible, "Copper"));
            site.tick(1, crucible);
            assertEquals(3 * UNIT, amountOf(crucible, "Copper"));
            assertTrue(crucible.inventory().getStackInSlot(0).isEmpty());
        });
    }

    @Test
    void itemsFallInFromAbove(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            Vec3 above = Vec3.atBottomCenterOf(crucible.getBlockPos()).add(0, 1, 0);
            Vec3 beside = above.add(1, 0, 0);
            for (Vec3 pos : List.of(above, beside)) {
                site.level.addFreshEntity(new ItemEntity(site.level, pos.x, pos.y, pos.z, new ItemStack(Items.IRON_INGOT, 5), 0, 0, 0));
            }
            site.tick(8, crucible);
            assertEquals(5 * UNIT, amountOf(crucible, "Iron"));
        });
    }

    @Test
    void knowsWhatItemsAreMadeOf(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertEquals(List.of(new MaterialAmount("Iron", 3 * UNIT)), ItemContents.of(new ItemStack(Items.BUCKET)).orElseThrow());
            assertEquals(List.of(new MaterialAmount("Iron", 8 * UNIT)), ItemContents.of(new ItemStack(Items.IRON_CHESTPLATE)).orElseThrow());
            ItemStack worn = new ItemStack(Items.IRON_CHESTPLATE);
            worn.setDamageValue(worn.getMaxDamage() / 2);
            assertEquals(4 * UNIT, ItemContents.of(worn).orElseThrow().getFirst().amount());
            assertEquals("Spruce", ItemContents.of(new ItemStack(Items.SPRUCE_PLANKS)).orElseThrow().getFirst().material());
            assertEquals("Ceramic", ItemContents.of(item("mold/ceramic")).orElseThrow().getFirst().material());
            assertEquals(List.of(new MaterialAmount("Clay", 5 * UNIT)), ItemContents.of(item("clay_mold/ingot")).orElseThrow());
            // Raw ore gives as many pieces as crushing it would.
            assertEquals(List.of(new MaterialAmount("Cassiterite", 2 * UNIT)),
                    ItemContents.of(MaterialItemLookup.stack("oreRaw", MaterialCatalog.get().material("Cassiterite"), 1)).orElseThrow());
            assertEquals(List.of(new MaterialAmount("Copper", UNIT)), ItemContents.of(new ItemStack(Items.COPPER_INGOT)).orElseThrow());
            assertEquals(List.of(new MaterialAmount("Copper", 9 * UNIT)), ItemContents.of(new ItemStack(Items.COPPER_BLOCK)).orElseThrow());
            assertEquals(ItemContents.of(MaterialItemLookup.stack("oreRaw", MaterialCatalog.get().material("Iron"), 1)),
                    ItemContents.of(new ItemStack(Items.RAW_IRON)));
            assertEquals(9 * ItemContents.of(new ItemStack(Items.RAW_IRON)).orElseThrow().getFirst().amount(),
                    ItemContents.of(new ItemStack(Items.RAW_IRON_BLOCK)).orElseThrow().getFirst().amount());
            assertTrue(ItemContents.of(new ItemStack(Items.ELYTRA)).isEmpty());
        });
    }

    /** An old name that leads nowhere would silently destroy that item instead of melting it. */
    @Test
    void everyOldItemIsFound(MinecraftServer server) {
        Set<String> unknown = new TreeSet<>();
        ReferenceRecipes.readMatching("item-contents.json", entry -> entry.get("item").getAsString().startsWith("minecraft:")).forEach(entry -> {
            String meta = entry.get("meta").getAsString();
            if (OldItems.find(entry.get("item").getAsString(), meta.equals("any") ? OldItems.ANY_META : Integer.parseInt(meta)).isEmpty()) {
                unknown.add(entry.get("item").getAsString() + " " + meta);
            }
        });
        // These were blocks that nobody could hold.
        unknown.removeIf(item -> item.startsWith("minecraft:double_stone_slab") || item.startsWith("minecraft:lit_furnace"));
        assertEquals(Set.of(), unknown);
    }

    @Test
    void unknownItemsAreLost(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            crucible.inventory().setStackInSlot(0, new ItemStack(Items.EGG, 16));
            site.tick(1, crucible);
            assertTrue(crucible.inventory().getStackInSlot(0).isEmpty());
            assertTrue(crucible.process().contents().isEmpty());
        });
    }

    @Test
    void takesHeatAndAirThroughEverySide(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            for (Direction side : Direction.values()) {
                var receiver = site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, crucible.getBlockPos(), side);
                assertNotNull(receiver);
                assertEquals(2, receiver.insert(EnergyType.HEAT, 8, 2, true));
                assertEquals(2, receiver.insert(EnergyType.HEAT, 8, 2, false));
                assertEquals(0, receiver.insert(EnergyType.ELECTRICITY, 8, 2, false));
            }
            assertEquals(6 * 16, crucible.process().energy());
            // Engines push and pull in turns. Only pushing blows air in.
            crucible.insert(EnergyType.PISTON, -100, 1, false);
            assertEquals(0, amountOf(crucible, "Air"));
            crucible.insert(EnergyType.PISTON, 100, 1, false);
            assertEquals(UNIT / 10, amountOf(crucible, "Air"));
        });
    }

    @Test
    void solidContentComesOutAsScrapByHand(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            crucible.process().add(List.of(new MaterialAmount("Copper", UNIT / 9 * 2 + 5)), 293);
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            clickTop(site, crucible.getBlockPos(), player);
            assertTrue(ItemStack.matches(scrap("Copper", 1), player.getMainHandItem()), player.getMainHandItem().toString());
            clickTop(site, crucible.getBlockPos(), player);
            assertEquals(2, player.getMainHandItem().getCount());
            // What is left is too little for an item, so it is thrown away.
            clickTop(site, crucible.getBlockPos(), player);
            assertEquals(2, player.getMainHandItem().getCount());
            assertEquals(0, amountOf(crucible, "Copper"));
        });
    }

    @Test
    void aShovelTakesAStackAtOnce(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            crucible.process().add(List.of(new MaterialAmount("Copper", 2 * UNIT)), 293);
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.SHOVEL.get().create(ToolMaterials.of("Bronze", "Wood")));
            clickTop(site, crucible.getBlockPos(), player);
            assertEquals(18, player.getInventory().countItem(scrap("Copper", 1).getItem()));
            assertTrue(ToolWear.current(player.getMainHandItem()) > 0);
        });
    }

    @Test
    void moltenContentCannotBeTakenByHand(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            crucible.process().setTemperature(1400);
            crucible.process().add(List.of(new MaterialAmount("Copper", UNIT)), 1400);
            ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
            clickTop(site, crucible.getBlockPos(), player);
            assertTrue(player.getMainHandItem().isEmpty());
        });
    }

    @Test
    void savesAndLoadsEverything(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            crucible.process().add(List.of(new MaterialAmount("Copper", UNIT), new MaterialAmount("Tin", 5)), 293);
            crucible.process().load(77, 1400, 1399);
            crucible.inventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 7));
            CompoundTag saved = crucible.saveWithoutMetadata(site.level.registryAccess());

            CrucibleBlockEntity loaded = new CrucibleBlockEntity(crucible.getBlockPos(), crucible.getBlockState());
            loaded.loadWithComponents(saved, site.level.registryAccess());
            assertEquals(crucible.process().contents().amounts(), loaded.process().contents().amounts());
            assertEquals(1400, loaded.process().temperature());
            assertEquals(1399, loaded.process().previousTemperature());
            assertEquals(77, loaded.process().energy());
            assertEquals(7, loaded.inventory().getStackInSlot(0).getCount());
        });
    }

    @Test
    void clientsLearnWhatTheySee(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            CrucibleBlockEntity client = new CrucibleBlockEntity(crucible.getBlockPos(), crucible.getBlockState());
            crucible.process().add(List.of(new MaterialAmount("Copper", 8 * UNIT)), 293);
            site.tick(1, crucible);
            client.handleUpdateTag(crucible.getUpdateTag(site.level.registryAccess()), site.level.registryAccess());
            assertEquals(128, client.displayedLevel());
            assertNull(client.displayedMaterial(), "Solid content is only a grey mass");

            // Copper becomes annealed copper, so ask for a metal that stays what it is.
            crucible.process().contents().clear();
            crucible.process().setTemperature(800);
            crucible.process().add(List.of(new MaterialAmount("Tin", 8 * UNIT)), 800);
            site.tick(1, crucible);
            client.handleUpdateTag(crucible.getUpdateTag(site.level.registryAccess()), site.level.registryAccess());
            assertEquals("Tin", client.displayedMaterial().name());
        });
    }

    @Test
    void glowsBeforeItMeltsDownAndThenBecomesLava(MinecraftServer server) {
        with(server, "stone", (site, crucible) -> {
            BlockPos pos = crucible.getBlockPos();
            crucible.process().setTemperature(1370);
            site.tick(1, crucible);
            assertTrue(site.level.getBlockState(pos).getValue(CrucibleBlock.OVERHEATING));
            crucible.process().addHeat(1000);
            site.tick(1, crucible);
            assertTrue(site.level.getBlockState(pos).is(Blocks.LAVA));
        });
    }

    @Test
    void breakingAHotCrucibleSpillsLava(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            BlockPos pos = crucible.getBlockPos();
            crucible.process().setTemperature(1300);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.DIAMOND_PICKAXE));
            player.gameMode.destroyBlock(pos);
            assertTrue(site.level.getBlockState(pos).is(Blocks.LAVA));
        });
        with(server, "ceramic", (site, crucible) -> {
            crucible.process().setTemperature(1299);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.DIAMOND_PICKAXE));
            assertEquals(1, site.itemsDroppedBy(() -> player.gameMode.destroyBlock(crucible.getBlockPos())).size());
            assertTrue(site.level.getBlockState(crucible.getBlockPos()).isAir());
        });
    }

    @Test
    void burnsCreaturesAndMeltsWhatIsLeftOfThem(MinecraftServer server) {
        with(server, "ceramic", (site, crucible) -> {
            var zombie = EntityType.ZOMBIE.create(site.level);
            crucible.touch(zombie);
            assertEquals(zombie.getMaxHealth(), zombie.getHealth());
            crucible.process().setTemperature(1400);
            crucible.touch(zombie);
            // The most it can do at once, minus the two points of armour a zombie has.
            assertTrue(zombie.getHealth() < 11 && zombie.getHealth() > 9, "" + zombie.getHealth());
            zombie.setHealth(1);
            zombie.invulnerableTime = 0;
            crucible.touch(zombie);
            assertFalse(zombie.isAlive());
            assertFalse(crucible.process().contents().isEmpty());
        });
    }

    private static void with(MinecraftServer server, String material, BiConsumer<TestSite, CrucibleBlockEntity> test) {
        TestSite.on(server, site -> test.accept(site, site.place(site.center(), "crucible/" + material, CrucibleBlockEntity.class)));
    }

    private static long amountOf(CrucibleBlockEntity crucible, String material) {
        return crucible.process().contents().amountOf(MaterialCatalog.get().material(material));
    }

    static void clickTop(TestSite site, BlockPos pos, ServerPlayer player) {
        BlockHitResult top = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(0.5, 1, 0.5), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
    }

    private static ItemStack scrap(String material, int count) {
        return MaterialItemLookup.stack("scrapGt", MaterialCatalog.get().material(material), count);
    }

    private static ItemStack item(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id(path)));
    }
}
