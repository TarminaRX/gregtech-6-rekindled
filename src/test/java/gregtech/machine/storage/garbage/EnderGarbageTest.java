package gregtech.machine.storage.garbage;

import gregtech.machine.storage.ChestBlockEntity;
import gregtech.machine.storage.SlotsMenu;
import gregtech.machine.storage.StorageSite;
import gregtech.registry.GTFluids;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class EnderGarbageTest {
    @Test
    void binsEmptyThemselvesUnlessRedstoneStopsThem(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ServerLevel level = site.site().level;
            GarbageBinBlockEntity bin = site.place(site.center(), "ender_garbage_bin", GarbageBinBlockEntity.class);
            long before = EnderGarbageProbe.count(level, Items.ROTTEN_FLESH);
            site.items(site.center(), Direction.UP).insertItem(4, new ItemStack(Items.ROTTEN_FLESH, 20), false);
            assertTrue(site.items(site.center(), Direction.DOWN).extractItem(4, 1, true).isEmpty());
            site.site().tick(50, bin);
            assertEquals(20, bin.inventory().getStackInSlot(4).getCount());
            site.site().tick(1, bin);
            assertTrue(bin.inventory().getStackInSlot(4).isEmpty());
            assertEquals(before + 20, EnderGarbageProbe.count(level, Items.ROTTEN_FLESH));

            level.setBlockAndUpdate(site.center().east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            bin.inventory().setStackInSlot(0, new ItemStack(Items.ROTTEN_FLESH, 5));
            site.site().tick(200, bin);
            assertEquals(5, bin.inventory().getStackInSlot(0).getCount());
            assertEquals(0, bin.fluidAccess(Direction.UP).fill(new FluidStack(Fluids.LAVA, 10), FluidAction.EXECUTE));
            // Any change nearby makes it look at once.
            level.setBlockAndUpdate(site.center().east(), Blocks.AIR.defaultBlockState());
            site.site().tick(1, bin);
            assertEquals(before + 25, EnderGarbageProbe.count(level, Items.ROTTEN_FLESH));

            bin.inventory().setStackInSlot(0, new ItemStack(Items.ROTTEN_FLESH, 5));
            assertTrue(site.site().itemsDroppedBy(() -> level.removeBlock(site.center(), false)).isEmpty());
            assertEquals(before + 30, EnderGarbageProbe.count(level, Items.ROTTEN_FLESH));
        });
    }

    @Test
    void binsHaveAScreenAndTakeFluids(MinecraftServer server) {
        StorageSite.on(server, site -> {
            GarbageBinBlockEntity bin = site.place(site.center(), "ender_garbage_bin", GarbageBinBlockEntity.class);
            ServerPlayer player = site.player();
            site.click(player, Direction.NORTH);
            assertEquals(SlotsMenu.Layout.TRASH, assertInstanceOf(SlotsMenu.class, player.containerMenu).layout());
            FluidStack lava = new FluidStack(Fluids.LAVA, 5000);
            long before = EnderGarbageProbe.amount(site.site().level, lava);
            assertEquals(5000, bin.fluidAccess(Direction.EAST).fill(lava, FluidAction.SIMULATE));
            assertEquals(before, EnderGarbageProbe.amount(site.site().level, lava));
            assertEquals(5000, bin.fluidAccess(Direction.EAST).fill(lava, FluidAction.EXECUTE));
            assertEquals(before + 5000, EnderGarbageProbe.amount(site.site().level, lava));
            assertNull(bin.fittingFluids(Direction.EAST));
        });
    }

    @Test
    void aDumpGivesEverythingBack(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ServerLevel level = site.site().level;
            EnderGarbageProbe.clear(level);
            EnderGarbage garbage = EnderGarbage.of(level);
            garbage.add(new ItemStack(Items.STONE, 60));
            garbage.add(new ItemStack(Items.STONE, 60));
            garbage.add(new ItemStack(Items.IRON_SWORD));
            garbage.add(new FluidStack(Fluids.WATER, 3000));

            GarbageDumpBlockEntity dump = site.place(site.center(), "ender_garbage_dump", GarbageDumpBlockEntity.class);
            // Not into a bin, where it came from.
            site.place(site.center().below(), "ender_garbage_bin", GarbageBinBlockEntity.class);
            site.site().tick(5, dump);
            assertEquals(120, EnderGarbageProbe.count(level, Items.STONE));

            ChestBlockEntity chest = site.place(site.center().below(), "chest/bronze", ChestBlockEntity.class);
            site.site().tick(1, dump);
            assertEquals(56, EnderGarbageProbe.count(level, Items.STONE));
            site.site().tick(5, dump);
            assertEquals(0, EnderGarbageProbe.count(level, Items.STONE));
            assertEquals(64, chest.inventory().getStackInSlot(0).getCount());
            assertEquals(56, chest.inventory().getStackInSlot(1).getCount());
            assertTrue(chest.inventory().getStackInSlot(2).is(Items.IRON_SWORD));

            IFluidHandler tanks = level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.EAST);
            assertEquals(0, tanks.fill(new FluidStack(Fluids.WATER, 5), FluidAction.EXECUTE));
            assertEquals(1000, tanks.drain(1000, FluidAction.EXECUTE).getAmount());
            assertEquals(2000, EnderGarbageProbe.amount(level, new FluidStack(Fluids.WATER, 1)));
            assertTrue(site.site().itemsDroppedBy(() -> level.destroyBlock(site.center(), true)).isEmpty());
        });
    }

    @Test
    void tapsPreferLiquids(MinecraftServer server) {
        StorageSite.on(server, site -> {
            EnderGarbageProbe.clear(site.site().level);
            EnderGarbage garbage = EnderGarbage.of(site.site().level);
            garbage.add(new FluidStack(GTFluids.get("steam"), 500));
            garbage.add(new FluidStack(Fluids.WATER, 500));
            GarbageDumpBlockEntity dump = site.place(site.center(), "ender_garbage_dump", GarbageDumpBlockEntity.class);
            assertTrue(dump.fittingFluids(Direction.NORTH).drain(100, FluidAction.SIMULATE).is(Fluids.WATER));
        });
    }

    @Test
    void savesLargeAmounts(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ServerLevel level = site.site().level;
            EnderGarbageProbe.clear(level);
            EnderGarbage garbage = EnderGarbage.of(level);
            for (int i = 0; i < 100; i++) garbage.add(new ItemStack(Items.DIRT, 64));
            garbage.add(new FluidStack(Fluids.WATER, Integer.MAX_VALUE));
            garbage.add(new FluidStack(Fluids.WATER, Integer.MAX_VALUE));
            EnderGarbage loaded = EnderGarbage.load(garbage.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            assertEquals(1, loaded.items().size());
            assertEquals(6400, loaded.items().getFirst().count());
            loaded.take(loaded.fluids().getFirst(), Integer.MAX_VALUE);
            assertEquals(Integer.MAX_VALUE, loaded.fluids().getFirst().stack(Integer.MAX_VALUE).getAmount());
        });
    }
}
