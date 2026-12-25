package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTElectric;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs machines that make graphene and matter in the world, tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class FabricatorMachinesTest {
    /** One that looks to the east, so that its energy comes from the west. */
    private static BasicMachineBlockEntity place(ElectricSite site, BlockPos pos, String id) {
        Block block = BuiltInRegistries.BLOCK.getOptional(GregTech.id(id)).orElseThrow();
        site.site().level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        return (BasicMachineBlockEntity) site.site().level.getBlockEntity(pos);
    }

    /** They push what they have made out to their right, which is north here. */
    private static ChestBlockEntity chestFor(ElectricSite site, BasicMachineBlockEntity machine) {
        BlockPos pos = machine.getBlockPos().north();
        site.site().level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.site().level.getBlockEntity(pos);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    @Test
    void theirBackTakesEnergy(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            for (String id : List.of("nanoscale_fabricator")) {
                String first = GTMachines.basicMachines(id).getFirst().getId().getPath();
                place(site, site.center(), first);
                for (Direction side : Direction.values()) {
                    if (side == Direction.WEST) assertNotNull(site.receiver(site.center(), side), first);
                    else assertNull(site.receiver(site.center(), side), first + " " + side);
                }
            }
        });
    }

    @Test
    void aBatteryBoxMakesGraphene(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BatteryBoxBlockEntity box = site.machine(site.center(), "battery_box/lv", Direction.EAST, BatteryBoxBlockEntity.class);
            BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/lv")).findFirst().orElseThrow().get();
            box.inventory().setStackInSlot(0, battery.withEnergy(battery.capacity()));
            BasicMachineBlockEntity fabricator = place(site, site.center().east(), "nanoscale_fabricator/lv");
            fabricator.inventory().setStackInSlot(0, GTSelectorTags.all().get(1).toStack());
            fabricator.inventory().setStackInSlot(1, stack("dust", "Carbon", 2));
            ChestBlockEntity chest = chestFor(site, fabricator);
            Item plate = stack("plate", "Graphene", 1).getItem();
            int firstDone = 0;
            int ticks = 0;
            while (chest.countItem(plate) < 2) {
                assertTrue(ticks++ < 1_000, "Nothing is made: " + fabricator.process().state());
                site.tick(box, fabricator);
                if (firstDone == 0 && chest.countItem(plate) == 1) firstDone = ticks;
            }
            // 256 ticks at 16 EU, from a single battery that gives 32 EU.
            assertEquals(128, ticks - firstDone, 1);
            // Once per second, the box takes energy out of its batteries.
            assertTrue(firstDone >= 128 && firstDone <= 128 + 20 + 1, "The first took " + firstDone);
            assertTrue(fabricator.inventory().getStackInSlot(1).isEmpty());
            assertEquals(1, fabricator.inventory().getStackInSlot(0).getCount(), "The tag stays");
        });
    }
}
