package gregtech.tool;

import gregtech.TestPlayers;
import gregtech.cover.Adjustable;
import gregtech.energy.EnergyType;
import gregtech.machine.TestSite;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.machine.steam.SteamBoilerBlock;
import gregtech.machine.crucible.BasinBlock;
import gregtech.machine.crucible.MoldBlock;
import gregtech.machine.rotation.SteamTurbineBlock;
import gregtech.machine.rotation.SteamTurbineBlockEntity;
import gregtech.machine.multiblock.power.LargeBoilerBlockEntity;
import gregtech.machine.tank.MeasuringPotBlock;
import gregtech.machine.tank.MeasuringPotBlockEntity;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.registry.LargePowerMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Blocks that a plunger empties in a way of their own, and what else covers and wires need from other blocks. */
@ExtendWith(EphemeralTestServerProvider.class)
class PlungerOnMachinesTest {
    private static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : "Steel", "Steel"));
    }

    private static boolean use(TestSite site, ItemStack stack) {
        ServerPlayer player = TestPlayers.holding(site.level, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false);
        return player.gameMode.useItemOn(player, site.level, stack, InteractionHand.MAIN_HAND, hit) == InteractionResult.SUCCESS;
    }

    private static <T extends BlockEntity> T placeFirst(TestSite site, Class<? extends Block> kind, Class<T> type) {
        Block block = BuiltInRegistries.BLOCK.stream().filter(kind::isInstance).findFirst().orElseThrow();
        site.level.setBlockAndUpdate(site.center(), block.defaultBlockState());
        return type.cast(site.level.getBlockEntity(site.center()));
    }

    private static FluidStack water(int amount) {
        return new FluidStack(GTFluids.get("water"), amount);
    }

    @Test
    void aBoilerLosesItsWaterAndThenItsSteam(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamBoilerBlockEntity boiler = placeFirst(site, SteamBoilerBlock.class, SteamBoilerBlockEntity.class);
            boiler.fluidAccess(Direction.NORTH).fill(water(1000), FluidAction.EXECUTE);
            boiler.insert(EnergyType.HEAT, boiler.process().capacity() / 2, 1, false);
            site.tick(3, boiler);
            long heat = boiler.process().heat();
            assertTrue(boiler.process().steam() > 0 && !boiler.water().isEmpty());
            assertTrue(use(site, tool(GTTools.PLUNGER.get())));
            assertTrue(boiler.water().isEmpty() && boiler.process().steam() > 0);
            assertTrue(use(site, tool(GTTools.PLUNGER.get())));
            assertEquals(0, boiler.process().steam());
            assertEquals(heat, boiler.process().heat());
            assertFalse(use(site, tool(GTTools.PLUNGER.get())));
        });
    }

    @Test
    void largeBoilersAndTurbinesAsWell(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), LargePowerMachines.boilers().getFirst().get().defaultBlockState());
            LargeBoilerBlockEntity boiler = (LargeBoilerBlockEntity) site.level.getBlockEntity(site.center());
            CompoundTag full = boiler.saveWithoutMetadata(server.registryAccess());
            assertFalse(full.isEmpty());
            assertFalse(use(site, tool(GTTools.PLUNGER.get())));

            SteamTurbineBlockEntity turbine = placeFirst(site, SteamTurbineBlock.class, SteamTurbineBlockEntity.class);
            Direction behind = Direction.stream().filter(side -> turbine.fluidAccess(side) != null
                    && turbine.fluidAccess(side).fill(new FluidStack(GTFluids.get("steam"), 5), FluidAction.SIMULATE) > 0).findFirst().orElseThrow();
            turbine.fluidAccess(behind).fill(new FluidStack(GTFluids.get("steam"), 5), FluidAction.EXECUTE);
            assertTrue(use(site, tool(GTTools.PLUNGER.get())));
            assertEquals(0, turbine.process().steam());
        });
    }

    /** Fermenting begins anew. */
    @Test
    void goesThroughTheSealOfADrum(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.place(site.center(), "drum/bronze", BlockEntity.class);
            IFluidHandler tank = site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.UP);
            tank.fill(water(1500), FluidAction.EXECUTE);
            use(site, tool(GTTools.SOFT_HAMMER.get()));
            assertTrue(use(site, tool(GTTools.PLUNGER.get())));
            assertEquals(500, tank.getFluidInTank(0).getAmount());
        });
    }

    @Test
    void emptiesAMeasuringPot(MinecraftServer server) {
        TestSite.on(server, site -> {
            MeasuringPotBlockEntity pot = placeFirst(site, MeasuringPotBlock.class, MeasuringPotBlockEntity.class);
            CompoundTag tag = pot.saveWithoutMetadata(server.registryAccess());
            String key = tag.getAllKeys().stream().filter(name -> name.contains("fluid")).findFirst().orElseThrow();
            tag.put(key, water(300).save(server.registryAccess()));
            pot.loadWithComponents(tag, server.registryAccess());
            assertEquals(300, pot.fluid().getAmount());
            assertTrue(use(site, tool(GTTools.PLUNGER.get())));
            assertTrue(pot.fluid().isEmpty());
        });
    }

    @Test
    void pincersTakeHotThingsOutOfMoldsAndBasins(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (Class<? extends Block> kind : List.of(MoldBlock.class, BasinBlock.class)) {
                for (boolean hasPincers : new boolean[] {true, false}) {
                    BlockEntity casting = placeFirst(site, kind, BlockEntity.class);
                    ItemStackHandler slot = new ItemStackHandler(1);
                    slot.setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
                    CompoundTag tag = casting.saveWithoutMetadata(server.registryAccess());
                    tag.putLong("temperature", 900);
                    tag.put("inventory", slot.serializeNBT(server.registryAccess()));
                    casting.loadWithComponents(tag, server.registryAccess());
                    ItemStack held = hasPincers ? tool(GTTools.PINCERS.get()) : ItemStack.EMPTY;
                    ServerPlayer player = TestPlayers.holding(site.level, held);
                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false);
                    player.gameMode.useItemOn(player, site.level, held, InteractionHand.MAIN_HAND, hit);
                    assertEquals(1, player.getInventory().countItem(Items.IRON_INGOT), kind + " " + hasPincers);
                    if (hasPincers) assertEquals(kind == MoldBlock.class ? 10 : 20, ToolWear.current(held));
                }
            }
        });
    }

    @Test
    void aBatteryBoxTellsItsSetting(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), GTElectric.batteryBoxes().findFirst().orElseThrow().get().defaultBlockState());
            Adjustable box = (Adjustable) site.level.getBlockEntity(site.center());
            box.adjust(3);
            assertEquals(3, box.setting());
        });
    }

    /** A cover on a pipe can give a signal, so wires connect to pipes. Pipes do not connect back. */
    @Test
    void wiresReachForPipes(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos east = site.center().east();
            site.place(site.center(), "redstone_wire/red_alloy", BlockEntity.class);
            site.place(east, "fluid_pipe/medium/bronze", BlockEntity.class);
            ConnectorBlock wire = (ConnectorBlock) site.level.getBlockState(site.center()).getBlock();
            assertTrue(wire.connect(site.level, site.center(), Direction.EAST));
            assertTrue(ConnectorBlock.isConnected(site.level.getBlockState(site.center()), Direction.EAST));
            assertFalse(ConnectorBlock.isConnected(site.level.getBlockState(east), Direction.WEST));
            assertFalse(((ConnectorBlock) site.level.getBlockState(east).getBlock()).connect(site.level, east, Direction.WEST));
        });
    }
}
