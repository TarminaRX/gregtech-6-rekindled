package gregtech.machine.basic;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMachines;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class OvenTest {
    private static final int INPUT = 0;
    private static final int OUTPUT = 1;
    /** Machines keep their progress for this long after they were placed or loaded. */
    private static final int START_UP_TICKS = 40;

    @Test
    void thereAreFourTiers(MinecraftServer server) {
        assertEquals(List.of("gregtech:oven/steel", "gregtech:oven/invar", "gregtech:oven/titanium", "gregtech:oven/tungsten_carbide"),
                GTMachines.basicMachines("oven").stream().map(oven -> oven.getId().toString()).toList());
        assertEquals(List.of(32L, 128L, 512L, 2048L),
                GTMachines.basicMachines("oven").stream().map(oven -> oven.get().processSettings().limits().recommended()).toList());
    }

    /** The first ore chain: coal in a brick burning box heats a steel oven that smelts copper dust. */
    @Test
    void coalSmeltsCopper(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos boxPos = site.center();
            SolidBurningBoxBlockEntity box = site.place(boxPos, "burning_box/solid/brick", SolidBurningBoxBlockEntity.class);
            BasicMachineBlockEntity oven = closedOven(site, boxPos.above(), "oven/steel");
            box.inventory().setStackInSlot(0, new ItemStack(Items.COAL));
            oven.inventory().setStackInSlot(INPUT, copper("dust", 64));

            ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
            lighter.useOn(new UseOnContext(site.level, null, InteractionHand.MAIN_HAND, lighter,
                    new BlockHitResult(Vec3.atCenterOf(boxPos), Direction.NORTH, boxPos, false)));

            // Tick 1 lights the coal, ticks 2 to 17 deliver 16 heat each: 256 in total for one ingot.
            site.tick(16, box, oven);
            assertEquals(MachineActivity.ACTIVE, oven.activity());
            assertTrue(output(oven).isEmpty());
            assertEquals(63, oven.inventory().getStackInSlot(INPUT).getCount());
            site.tick(1, box, oven);
            assertTrue(ItemStack.matches(copper("ingot", 1), output(oven)));

            // One coal is 1600 * 25 * 25% = 10000 heat, given off in 625 ticks. That is enough for 39 ingots.
            site.tick(609, box, oven);
            assertEquals(39, output(oven).getCount());
            assertEquals(0, box.storedEnergy());
            assertEquals("dustSmall", MaterialItemLookup.contentOf(box.inventory().getStackInSlot(1)).orElseThrow().form().name());

            // The 40th dust was started, and without heat its progress is lost.
            assertEquals(24, oven.inventory().getStackInSlot(INPUT).getCount());
            site.tick(1, box, oven);
            assertEquals(MachineActivity.INACTIVE, oven.activity());
            assertEquals(0, oven.process().state().progress());
        });
    }

    @Test
    void higherTiersNeedMoreHeatButWorkFaster(MinecraftServer server) {
        TestSite.on(server, site -> {
            // Invar: 64 heat per tick for 512 in total.
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/invar");
            oven.inventory().setStackInSlot(INPUT, copper("dust", 1));
            heat(site, oven, 63, 100);
            assertEquals(1, oven.inventory().getStackInSlot(INPUT).getCount());
            heat(site, oven, 64, 7);
            assertTrue(output(oven).isEmpty());
            heat(site, oven, 64, 1);
            assertEquals(1, output(oven).getCount());
        });
    }

    @Test
    void twiceTheHeatHalvesTheTime(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/steel");
            oven.inventory().setStackInSlot(INPUT, copper("dust", 2));
            heat(site, oven, 48, 5);
            assertTrue(output(oven).isEmpty());
            // 6 * 48 = 288 finishes the first and gives the second 32 in advance: 32 + 5 * 48 = 272.
            heat(site, oven, 48, 1);
            assertEquals(1, output(oven).getCount());
            heat(site, oven, 48, 5);
            assertEquals(2, output(oven).getCount());
        });
    }

    @Test
    void acceptsHeatOnlyFromBelow(MinecraftServer server) {
        TestSite.on(server, site -> {
            closedOven(site, site.center(), "oven/steel");
            for (Direction side : Direction.values()) {
                EnergyReceiver receiver = receiver(site, side);
                if (side != Direction.DOWN) assertNull(receiver);
                else {
                    assertEquals(0, receiver.insert(EnergyType.ELECTRICITY, 32, 1, false));
                    assertEquals(64, receiver.insert(EnergyType.HEAT, 1, 100, false));
                }
            }
        });
    }

    /** The original can be set to break or explode machines here, but by default it does neither. */
    @Test
    void tooLargePacketsAreWasted(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/steel");
            oven.inventory().setStackInSlot(INPUT, copper("dust", 1));
            assertEquals(3, receiver(site, Direction.DOWN).insert(EnergyType.HEAT, 65, 3, false));
            assertEquals(0, oven.process().state().storedEnergy());
            site.tick(1, oven);
            assertEquals(oven, site.level.getBlockEntity(site.center()));
            assertEquals(1, oven.inventory().getStackInSlot(INPUT).getCount());
        });
    }

    @Test
    void doesNotStartWhenTheOutputHasNoRoom(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/steel");
            oven.inventory().setStackInSlot(INPUT, copper("dust", 5));
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.DIRT));
            heat(site, oven, 16, 50);
            assertEquals(5, oven.inventory().getStackInSlot(INPUT).getCount());
            assertEquals(MachineActivity.RUNNING, oven.activity());

            oven.inventory().setStackInSlot(OUTPUT, copper("ingot", 63));
            heat(site, oven, 16, 50);
            assertEquals(64, output(oven).getCount());
            assertEquals(4, oven.inventory().getStackInSlot(INPUT).getCount());
        });
    }

    @Test
    void waitsWhenTheOutputFillsUpMeanwhile(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/steel");
            oven.inventory().setStackInSlot(INPUT, copper("dust", 1));
            heat(site, oven, 16, 5);
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.DIRT));
            heat(site, oven, 16, 30);
            assertTrue(output(oven).is(Items.DIRT));
            oven.inventory().setStackInSlot(OUTPUT, ItemStack.EMPTY);
            heat(site, oven, 16, 1);
            assertTrue(ItemStack.matches(copper("ingot", 1), output(oven)));
        });
    }

    @Test
    void losesProgressWithoutConstantHeat(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/steel");
            site.tick(START_UP_TICKS, oven);
            oven.inventory().setStackInSlot(INPUT, copper("dust", 1));
            heat(site, oven, 16, 15);
            site.tick(1, oven);
            assertEquals(0, oven.process().state().progress());
            // The dust is already inside, but smelting starts from the beginning.
            heat(site, oven, 16, 15);
            assertTrue(output(oven).isEmpty());
            heat(site, oven, 16, 1);
            assertEquals(1, output(oven).getCount());
        });
    }

    @Test
    void breakingItDropsOnlyTheSlots(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/steel");
            oven.inventory().setStackInSlot(INPUT, copper("dust", 3));
            heat(site, oven, 16, 5);
            // One of the three is being smelted, and is lost like in the original.
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> site.level.removeBlock(site.center(), false));
            assertEquals(2, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum());
        });
    }

    @Test
    void keepsProgressWhileTheWorldLoads(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/steel");
            oven.inventory().setStackInSlot(INPUT, copper("dust", 1));
            heat(site, oven, 16, 10);
            CompoundTag saved = oven.saveWithoutMetadata(site.level.registryAccess());

            BasicMachineBlockEntity loaded = closedOven(site, site.center().above(), "oven/steel");
            loaded.loadWithComponents(saved, site.level.registryAccess());
            site.tick(START_UP_TICKS, loaded);
            assertEquals(160, loaded.process().state().progress());
            // Heat arrives just in time. 256 - 160 = 96 is left, which takes 6 ticks.
            for (int tick = 0; tick < 6; tick++) {
                loaded.process().insert(1, 16, false);
                site.tick(1, loaded);
            }
            assertTrue(ItemStack.matches(copper("ingot", 1), output(loaded)));
        });
    }

    @Test
    void movesItemsFromLeftToRight(MinecraftServer server) {
        TestSite.on(server, site -> {
            // Facing north, the left side as seen from the front is east.
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            ChestBlockEntity source = chest(site, site.center().east());
            ChestBlockEntity target = chest(site, site.center().west());
            source.setItem(3, copper("dust", 3));
            source.setItem(4, new ItemStack(Items.DIRT));
            heat(site, oven, 64, 20);
            assertEquals(3, target.getItem(0).getCount());
            assertTrue(source.getItem(3).isEmpty());
            assertTrue(source.getItem(4).is(Items.DIRT));
        });
    }

    @Test
    void dropsResultsIntoOpenSpace(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            oven.inventory().setStackInSlot(INPUT, copper("dust", 1));
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> heat(site, oven, 16, 16));
            assertTrue(output(oven).isEmpty());
            assertEquals(1, dropped.size());
            assertEquals(site.center().west(), dropped.getFirst().blockPosition());
            assertTrue(ItemStack.matches(copper("ingot", 1), dropped.getFirst().getItem()));
        });
    }

    @Test
    void menuMovesItemsAndShowsProgress(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = closedOven(site, site.center(), "oven/steel");
            Player player = FakePlayerFactory.getMinecraft(site.level);
            player.getInventory().clearContent();
            player.getInventory().setItem(9, copper("dust", 2));
            BasicMachineMenu menu = oven.createMenu(1, player.getInventory(), player);
            assertEquals(-1, menu.progress());
            menu.quickMoveStack(player, 2);
            assertEquals(2, oven.inventory().getStackInSlot(INPUT).getCount());
            heat(site, oven, 16, 8);
            assertEquals(16384, menu.progress()); // half of 32767, rounded up
            heat(site, oven, 16, 8);
            assertEquals(BasicMachineMenu.FULL_PROGRESS, menu.progress());
            menu.quickMoveStack(player, OUTPUT);
            assertTrue(output(oven).isEmpty());
            assertTrue(player.getInventory().contains(copper("ingot", 1)));
            player.getInventory().clearContent();
        });
    }

    /** An oven with a wall on its output side, so that results stay inside. */
    private static BasicMachineBlockEntity closedOven(TestSite site, BlockPos pos, String path) {
        site.level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
        return site.place(pos, path, BasicMachineBlockEntity.class);
    }

    private static ChestBlockEntity chest(TestSite site, BlockPos pos) {
        site.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.level.getBlockEntity(pos);
    }

    private static void heat(TestSite site, BasicMachineBlockEntity oven, long amount, int ticks) {
        for (int i = 0; i < ticks; i++) {
            receiver(site, Direction.DOWN).insert(EnergyType.HEAT, 1, amount, false);
            site.tick(1, oven);
        }
    }

    private static EnergyReceiver receiver(TestSite site, Direction side) {
        return site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), side);
    }

    private static ItemStack output(BasicMachineBlockEntity oven) {
        return oven.inventory().getStackInSlot(OUTPUT);
    }

    private static ItemStack copper(String form, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material("Copper"), count);
    }
}
