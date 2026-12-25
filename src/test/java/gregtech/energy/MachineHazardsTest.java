package gregtech.energy;

import gregtech.config.GTConfig.Server;
import gregtech.config.Setting;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What fire, water, rain, thunder and too much energy do to machines, with the original's defaults and with other values. */
@ExtendWith(EphemeralTestServerProvider.class)
class MachineHazardsTest {
    private static final String MIXER = "electric_mixer/lv";

    @Test
    void tooMuchEnergyOnlyMakesANoiseByDefault(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity mixer = site.place(site.center(), MIXER, BasicMachineBlockEntity.class);
            mixer.energyReceiver(Direction.DOWN).insert(EnergyType.ELECTRICITY, 128, 1, false);
            assertTrue(site.level.getBlockEntity(site.center()) instanceof BasicMachineBlockEntity);
        });
    }

    @Test
    void tooMuchEnergyBreaksAMachineAndItsContentsDrop(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity mixer = site.place(site.center(), MIXER, BasicMachineBlockEntity.class);
            mixer.inventory().setStackInSlot(0, stack("dust", "Copper", 5));
            site.level.setBlockAndUpdate(site.center().east(), Blocks.COBBLESTONE.defaultBlockState());
            List<ItemEntity> dropped;
            try (Setting.Restore breaks = Server.BREAK_BY_OVERLOAD.set(true)) {
                dropped = site.itemsDroppedBy(() -> mixer.energyReceiver(Direction.DOWN).insert(EnergyType.ELECTRICITY, 128, 1, false));
            }
            assertTrue(site.level.getBlockState(site.center()).isAir());
            assertTrue(site.level.getBlockState(site.center().east()).is(Blocks.COBBLESTONE));
            assertEquals(5, dropped.stream().filter(item -> ItemStack.isSameItem(item.getItem(), stack("dust", "Copper", 1)))
                    .mapToInt(item -> item.getItem().getCount()).sum());
        });
    }

    @Test
    void tooMuchEnergyCanBlowUpAMachine(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity mixer = site.place(site.center(), MIXER, BasicMachineBlockEntity.class);
            site.level.setBlockAndUpdate(site.center().east(), Blocks.COBBLESTONE.defaultBlockState());
            try (Setting.Restore explodes = Server.EXPLODE_BY_OVERLOAD.set(true)) {
                mixer.energyReceiver(Direction.DOWN).insert(EnergyType.ELECTRICITY, 2048, 1, false);
            }
            assertTrue(site.level.getBlockState(site.center()).isAir());
            assertTrue(site.level.getBlockState(site.center().east()).isAir());
        });
    }

    @Test
    void theForceGrowsWithTheVoltage(MinecraftServer server) {
        assertEquals(List.of(0, 1, 2, 2, 5), List.of(MachineHazards.tier(8), MachineHazards.tier(32), MachineHazards.tier(33),
                MachineHazards.tier(-128), MachineHazards.tier(8192)));
    }

    @Test
    void aRunningMachineNextToWaterExplodesByDefault(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity mixer = fill(site.place(site.center(), MIXER, BasicMachineBlockEntity.class));
            site.level.setBlockAndUpdate(site.center().north(), Blocks.WATER.defaultBlockState());
            for (int tick = 0; tick < 610 && site.level.getBlockEntity(site.center()) == mixer; tick++) {
                mixer.energyReceiver(Direction.DOWN).insert(EnergyType.ELECTRICITY, 32, 1, false);
                site.tick(1, mixer);
            }
            assertNull(site.level.getBlockEntity(site.center()));
        });
    }

    @Test
    void waterOnlyBreaksAMachineWithoutExplosions(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            BasicMachineBlockEntity mixer = site.place(pos, MIXER, BasicMachineBlockEntity.class);
            site.level.setBlockAndUpdate(pos.north(), Blocks.WATER.defaultBlockState());
            site.level.setBlockAndUpdate(pos.east(), Blocks.COBBLESTONE.defaultBlockState());
            try (Setting.Restore noExplosion = Server.EXPLODE_BY_WATER.set(false)) {
                assertFalse(new MachineHazards().checkNow(mixer, List.of(EnergyType.ELECTRICITY), MachineHazards.Proofing.NONE));
            }
            assertTrue(site.level.getBlockState(pos).isAir());
            assertTrue(site.level.getBlockState(pos.east()).is(Blocks.COBBLESTONE));
        });
    }

    @Test
    void withoutExplodingOrBreakingWaterDoesNothing(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            BasicMachineBlockEntity mixer = site.place(pos, MIXER, BasicMachineBlockEntity.class);
            site.level.setBlockAndUpdate(pos.north(), Blocks.WATER.defaultBlockState());
            try (Setting.Restore noExplosion = Server.EXPLODE_BY_WATER.set(false); Setting.Restore noBreaking = Server.BREAK_BY_WATER.set(false)) {
                new MachineHazards().checkNow(mixer, List.of(EnergyType.ELECTRICITY), MachineHazards.Proofing.NONE);
            }
            assertTrue(site.level.getBlockEntity(pos) instanceof BasicMachineBlockEntity);
        });
    }

    @Test
    void waterBelowAClosedSideOrForRotationDoesNothing(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            BasicMachineBlockEntity mixer = site.place(pos, MIXER, BasicMachineBlockEntity.class);
            site.level.setBlockAndUpdate(pos.below(), Blocks.WATER.defaultBlockState());
            assertTrue(new MachineHazards().checkNow(mixer, List.of(EnergyType.ELECTRICITY), MachineHazards.Proofing.NONE));
            site.level.setBlockAndUpdate(pos.north(), Blocks.WATER.defaultBlockState());
            assertTrue(new MachineHazards().checkNow(mixer, List.of(EnergyType.ROTATION), MachineHazards.Proofing.NONE));
            assertTrue(new MachineHazards().checkNow(mixer, List.of(EnergyType.ELECTRICITY),
                    (hazard, side) -> hazard == MachineHazards.Hazard.WATER && side == Direction.NORTH));
            assertTrue(site.level.getBlockEntity(pos) instanceof BasicMachineBlockEntity);
        });
    }

    @Test
    void fireBreaksElectricMachinesNowAndThen(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            BasicMachineBlockEntity mixer = site.place(pos, MIXER, BasicMachineBlockEntity.class);
            site.level.setBlockAndUpdate(pos.west().below(), Blocks.NETHERRACK.defaultBlockState());
            site.level.setBlockAndUpdate(pos.west(), Blocks.FIRE.defaultBlockState());
            assertTrue(site.level.getBlockState(pos.west()).is(Blocks.FIRE));
            MachineHazards hazards = new MachineHazards();
            try (Setting.Restore noExplosion = Server.EXPLODE_BY_FIRE.set(false)) {
                // One in ten checks.
                for (int i = 0; i < 200 && site.level.getBlockEntity(pos) == mixer; i++) hazards.checkNow(mixer, List.of(EnergyType.ELECTRICITY), MachineHazards.Proofing.NONE);
            }
            assertTrue(site.level.getBlockState(pos).isAir());
        });
    }

    @Test
    void rainAndThunderNeedTheOpenSky(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            BasicMachineBlockEntity mixer = site.place(pos, MIXER, BasicMachineBlockEntity.class);
            MachineHazards hazards = new MachineHazards();
            site.level.setWeatherParameters(0, 6000, true, true);
            try (Setting.Restore rain = Server.EXPLODE_BY_RAIN.set(false); Setting.Restore thunder = Server.EXPLODE_BY_THUNDER.set(false);
                 Setting.Restore noRainBreak = Server.BREAK_BY_RAIN.set(false)) {
                // Only thunder can do anything now, once in a thousand checks for each of five sides.
                for (int i = 0; i < 3000 && site.level.getBlockEntity(pos) == mixer; i++) hazards.checkNow(mixer, List.of(EnergyType.ELECTRICITY), MachineHazards.Proofing.NONE);
                assertTrue(site.level.getBlockState(pos).isAir() || !site.level.isRainingAt(pos.above()));
            } finally {
                site.level.setWeatherParameters(6000, 0, false, false);
            }
        });
    }

    private static BasicMachineBlockEntity fill(BasicMachineBlockEntity mixer) {
        mixer.fluidAccess(Direction.UP).fill(new FluidStack(GTFluids.get("water"), 1000), FluidAction.EXECUTE);
        mixer.inventory().setStackInSlot(0, stack("dust", "Concrete", 64));
        return mixer;
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
