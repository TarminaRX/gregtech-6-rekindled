package gregtech.machine.storage;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.registry.GTStorage;
import gregtech.registry.GTStorageBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class UnboxedLootTest {
    private static final int TICKS = 60;

    @Test
    void anUnboxinatorOpensOneCrateAtATime(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            // It would throw everything out otherwise.
            site.site().level.setBlockAndUpdate(pos.north(), Blocks.STONE.defaultBlockState());
            site.site().level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getOptional(GregTech.id("unboxinator/lv")).orElseThrow()
                    .defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
            BasicMachineBlockEntity machine = (BasicMachineBlockEntity) site.site().level.getBlockEntity(pos);
            var slots = machine.inventory();
            slots.setStackInSlot(0, GTStorage.LOOT_CRATE.toStack(20));
            Set<Item> found = new HashSet<>();
            for (int crate = 19; crate > 0; crate--) {
                for (int i = 0; i < TICKS; i++) {
                    site.receiver(pos, Direction.DOWN).insert(EnergyType.ELECTRICITY, 32, 1, false);
                    site.tick(machine);
                }
                assertEquals(crate, slots.getStackInSlot(0).getCount(), "Full slots stop it");
                ItemStack loot = slots.getStackInSlot(slots.outputSlot(0));
                assertFalse(loot.isEmpty());
                assertFalse(loot.is(GTStorage.LOOT_CRATE.asItem()));
                assertTrue(slots.getStackInSlot(slots.outputSlot(1)).is(GTStorageBlocks.EMPTY_CRATE.asItem()));
                assertEquals(1, slots.getStackInSlot(slots.outputSlot(1)).getCount());
                found.add(loot.getItem());
                for (int output = 0; output < slots.outputSlots(); output++) slots.setStackInSlot(slots.outputSlot(output), ItemStack.EMPTY);
            }
            assertTrue(found.size() > 3, found.toString());
        });
    }
}
