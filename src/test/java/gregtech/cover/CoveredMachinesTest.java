package gregtech.cover;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.BatteryBoxBlockEntity;
import gregtech.machine.multiblock.LargeMachineBlockEntity;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Switches and selector tags on real machines, and the way of air into a cryo distillation tower. */
@ExtendWith(EphemeralTestServerProvider.class)
class CoveredMachinesTest {
    private static final int CRYO_DISTILLATION_TOWER = 17111;
    private static final int DISTILLATION_TOWER_PART = 18102;

    private static void run(CoverSite site, BasicMachineBlockEntity oven, int ticks) {
        for (int time = 0; time < ticks; time++) {
            site.tick(time, 1);
            oven.energyReceiver(Direction.DOWN).insert(EnergyType.HEAT, 32, 1, false);
            site.site().tick(1, oven);
        }
    }

    /** One that keeps what it makes, because there is no way out on the side where it would drop it. */
    private static BasicMachineBlockEntity oven(CoverSite site) {
        site.site().level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
        return (BasicMachineBlockEntity) site.place(site.center(), "oven/steel");
    }

    private static int cooked(BasicMachineBlockEntity oven) {
        return oven.inventory().getStackInSlot(1).getCount();
    }

    @Test
    void redstoneStopsAnOven(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BasicMachineBlockEntity oven = oven(site);
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 8));
            assertTrue(Covers.install(oven, Direction.UP, CoverSite.item("cover/redstone_switch")));
            run(site, oven, 600);
            assertEquals(0, cooked(oven));
            assertEquals(0, oven.energyReceiver(Direction.DOWN).insert(EnergyType.HEAT, 32, 1, true));
            CompoundTag saved = oven.saveWithFullMetadata(server.registryAccess());
            assertFalse(((BasicMachineBlockEntity) BlockEntity.loadStatic(site.center(), oven.getBlockState(), saved, server.registryAccess())).isSwitchedOn());

            site.site().level.setBlockAndUpdate(site.center().above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            run(site, oven, 600);
            assertTrue(cooked(oven) > 0);
        });
    }

    @Test
    void anAutomaticSwitchWaitsForWork(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BasicMachineBlockEntity oven = oven(site);
            Covers.install(oven, Direction.UP, CoverSite.item("cover/auto_switch"));
            run(site, oven, 100);
            assertFalse(oven.isSwitchedOn());
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 2));
            run(site, oven, 3);
            assertTrue(oven.isSwitchedOn());
            run(site, oven, 1200);
            assertEquals(2, cooked(oven));
            assertFalse(oven.isSwitchedOn());
        });
    }

    @Test
    void aTagLimitsABatteryBox(MinecraftServer server) {
        CoverSite.on(server, site -> {
            site.site().level.setBlockAndUpdate(site.center(), GTElectric.batteryBoxes().findFirst().orElseThrow().get().defaultBlockState());
            BatteryBoxBlockEntity box = (BatteryBoxBlockEntity) site.site().level.getBlockEntity(site.center());
            assertTrue(Covers.install(box, Direction.UP, CoverSite.item("selector_tag/3")));
            assertEquals(3, box.saveWithoutMetadata(server.registryAccess()).getInt("setting"));
            Covers.of(box).remove(Direction.UP);
            assertEquals(0, box.saveWithoutMetadata(server.registryAccess()).getInt("setting"));
        });
    }

    /** The easiest way: a vent right on the main block. A pipe to the lowest layer of the tower works as well. */
    @Test
    void aCryoDistillationTowerBreathesByItself(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockPos pos = site.center();
            site.site().level.setBlockAndUpdate(pos, GTMultiblocks.mains().get(CRYO_DISTILLATION_TOWER).get().defaultBlockState());
            LargeMachineBlockEntity tower = (LargeMachineBlockEntity) site.site().level.getBlockEntity(pos);
            assertTrue(site.click(pos, Direction.NORTH, CoverSite.item("cover/vent")).isEmpty());
            site.tick(0, 360);
            assertTrue(site.content(pos).is(GTFluids.get("air")));
            assertTrue(site.content(pos).getAmount() >= 200, "Enough for a recipe");
            assertFalse(tower.isRemoved());

            BlockPos part = pos.above(2);
            site.site().level.setBlockAndUpdate(part, GTMultiblocks.part(DISTILLATION_TOWER_PART).defaultBlockState());
            BlockEntity entity = site.site().level.getBlockEntity(part);
            assertFalse(Covers.canInstall(entity, Direction.UP, CoverSite.item("cover/vent")));
            assertTrue(Covers.canInstall(entity, Direction.UP, CoverSite.item("plate/bronze")));
        });
    }
}
