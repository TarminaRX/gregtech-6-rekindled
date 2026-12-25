package gregtech.wire.laser;

import com.google.gson.JsonObject;
import gregtech.cover.Covers;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.ElectricConverterBlock;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.extender.ExtenderBlockEntity;
import gregtech.pipe.ConnectorBlock;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTLaserWire;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.material.MaterialCatalog;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class LaserWireTest {
    private static LaserWireBlockEntity wire(TestSite site, BlockPos pos, Direction... sides) {
        BlockState state = GTLaserWire.WIRE.get().defaultBlockState();
        for (Direction side : sides) state = ConnectorBlock.withConnection(state, side, true);
        site.level.setBlockAndUpdate(pos, state);
        LaserWireBlockEntity wire = (LaserWireBlockEntity) site.level.getBlockEntity(pos);
        // The game does this at the start of the next tick.
        wire.onLoad();
        return wire;
    }

    /** It takes light from above. */
    private static BasicMachineBlockEntity engraver(TestSite site, BlockPos pos) {
        return site.place(pos, GTMachines.basicMachines("laser_engraver").getFirst().getId().getPath(), BasicMachineBlockEntity.class);
    }

    private static long stored(BasicMachineBlockEntity machine) {
        return machine.process().state().storedEnergy();
    }

    private static EnergyReceiver receiver(TestSite site, BlockPos pos, Direction side) {
        return site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, pos, side);
    }

    private static boolean connects(TestSite site, BlockPos pos, Direction side) {
        return GTLaserWire.WIRE.get().connect(site.level, pos, side);
    }

    @Test
    void connectsToWhatGivesOrTakesLight(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            wire(site, pos);
            BlockState laser = site.place(pos.west(), "laser/electric/lv", ElectricConverterBlockEntity.class).getBlockState();
            site.level.setBlockAndUpdate(pos.west(), laser.setValue(ElectricConverterBlock.FACING, Direction.UP));
            assertFalse(connects(site, pos, Direction.WEST), "It shines upwards");
            site.level.setBlockAndUpdate(pos.west(), laser.setValue(ElectricConverterBlock.FACING, Direction.EAST));
            assertTrue(connects(site, pos, Direction.WEST));
            engraver(site, pos.below());
            assertTrue(connects(site, pos, Direction.DOWN));
            engraver(site, pos.north());
            assertFalse(connects(site, pos, Direction.NORTH), "Only from above");
            site.place(pos.south(), "wire_gt01/tin", BlockEntity.class);
            assertFalse(connects(site, pos, Direction.SOUTH));
            site.place(pos.east(), "bridge/universal", BlockEntity.class);
            wire(site, pos.east(2));
            assertTrue(connects(site, pos, Direction.EAST));
            assertTrue(ConnectorBlock.isConnected(site.level.getBlockState(pos.east(2)), Direction.WEST));
        });
    }

    @Test
    void aLaserShinesAroundCornersWithoutLoss(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            ((ServerLevelData) site.level.getLevelData()).setGameTime(100);
            var laser = site.place(pos.west(), "laser/electric/lv", ElectricConverterBlockEntity.class);
            site.level.setBlockAndUpdate(pos.west(), laser.getBlockState().setValue(ElectricConverterBlock.FACING, Direction.EAST));
            var first = wire(site, pos, Direction.WEST, Direction.EAST);
            for (int i = 1; i <= 3; i++) wire(site, pos.east(i), Direction.WEST, Direction.EAST);
            wire(site, pos.east(4), Direction.WEST, Direction.DOWN);
            var engraver = engraver(site, pos.east(4).below());
            engraver.inventory().setStackInSlot(0, MaterialItemLookup.stack("foil", MaterialCatalog.get().material("Copper"), 8));
            engraver.inventory().setStackInSlot(1, MaterialItemLookup.stack("lens", MaterialCatalog.get().material("Ruby"), 1));
            int ticks = 0;
            while (engraver.process().state().progress() == 0) {
                assertTrue(ticks++ < 50, "No light arrives: " + engraver.process().state());
                receiver(site, pos.west(), Direction.UP).insert(EnergyType.ELECTRICITY, 32, 1, false);
                site.tick(1, laser, engraver);
            }
            ((ServerLevelData) site.level.getLevelData()).setGameTime(101);
            assertTrue(first.powerLastTick() > 0 && first.powerLastTick() % 16 == 0, "Whole packets of 16 LU, not " + first.powerLastTick());
        });
    }

    /** Along the first side of each wire, down before up and north before south, as {@code transferLaser} does. */
    @Test
    void theFirstMachineOnTheWayGetsItFirst(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            wire(site, pos, Direction.WEST, Direction.EAST);
            wire(site, pos.east(), Direction.WEST, Direction.DOWN, Direction.EAST);
            wire(site, pos.east(2), Direction.WEST, Direction.DOWN);
            var near = engraver(site, pos.east().below());
            var far = engraver(site, pos.east(2).below());
            for (var machine : List.of(near, far)) {
                machine.inventory().setStackInSlot(0, MaterialItemLookup.stack("foil", MaterialCatalog.get().material("Copper"), 8));
                machine.inventory().setStackInSlot(1, MaterialItemLookup.stack("lens", MaterialCatalog.get().material("Ruby"), 1));
            }
            site.tick(2, near, far);
            EnergyReceiver light = receiver(site, pos, Direction.WEST);
            assertEquals(0, light.insert(EnergyType.ELECTRICITY, 16, 1, false));
            assertEquals(0, light.insert(EnergyType.LIGHT, 0, 1, false));
            assertEquals(0, receiver(site, pos, Direction.UP).insert(EnergyType.LIGHT, 16, 1, false), "That side is closed");
            assertEquals(1, light.insert(EnergyType.LIGHT, 16, 1, false));
            assertEquals(16, stored(near));
            assertEquals(0, stored(far));
            // The route is found anew when the wire changes.
            GTLaserWire.WIRE.get().disconnect(site.level, pos.east(), Direction.DOWN);
            assertEquals(1, light.insert(EnergyType.LIGHT, 16, 1, false));
            assertEquals(16, stored(near));
            assertEquals(16, stored(far));
            site.level.removeBlock(pos.east(2), false);
            assertEquals(0, light.insert(EnergyType.LIGHT, 16, 1, false));
        });
    }

    @Test
    void loopsThroughExtendersEnd(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            // A square of wires, with a bridge in one of its sides.
            wire(site, pos, Direction.WEST, Direction.EAST, Direction.SOUTH);
            site.place(pos.east(), "bridge/universal", ExtenderBlockEntity.class);
            wire(site, pos.east(2), Direction.WEST, Direction.SOUTH);
            wire(site, pos.east(2).south(), Direction.NORTH, Direction.WEST);
            wire(site, pos.east().south(), Direction.EAST, Direction.WEST);
            wire(site, pos.south(), Direction.EAST, Direction.NORTH);
            assertEquals(0, receiver(site, pos, Direction.WEST).insert(EnergyType.LIGHT, 32, 4, false));
        });
    }

    @Test
    void coversDropsAndToolsWork(MinecraftServer server) {
        TestSite.on(server, site -> {
            var wire = wire(site, site.center());
            assertTrue(Covers.install(wire, Direction.UP, MaterialItemLookup.stack("plate", MaterialCatalog.get().material("Bronze"), 1)));
            assertNotNull(Covers.at(wire, Direction.UP));
            BlockState state = wire.getBlockState();
            assertTrue(GTTools.WIRE_CUTTER.get().create(ToolMaterials.of("Titanium", "Steel")).isCorrectToolForDrops(state));
            assertFalse(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(state));
            assertEquals(1, Block.getDrops(state, site.level, site.center(), wire).size());
            assertEquals(64, GTLaserWire.WIRE.toStack().getMaxStackSize());
            assertNotNull(getClass().getResource("/assets/gregtech/textures/block/machine/laser_fiber_wire.png"));
        });
    }

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        var recipes = ReferenceRecipes.readMatching("crafting.json.gz", recipe -> isWire(recipe.getAsJsonObject("output")));
        assertEquals(1, recipes.size());
        assertEquals("[\"plateSilver\",\"blockGlassColorless\",\"itemRedstone\",\"gemAnyDiamond\",\"craftingToolWireCutter\",\"gemAnyDiamond\",\"itemRedstone\",\"blockGlassColorless\",\"plateSilver\"]",
                ReferenceRecipes.stream(recipes.getFirst().getAsJsonArray("inputs")).map(input -> "\"" + input.getAsJsonObject().get("ore").getAsString() + "\"").toList().toString().replace(" ", ""));
        ItemStack silver = MaterialItemLookup.stack("plate", MaterialCatalog.get().material("Silver"), 1);
        ItemStack glass = new ItemStack(Blocks.GLASS);
        ItemStack cutter = GTTools.WIRE_CUTTER.get().create(ToolMaterials.of("Steel", "Steel"));
        for (ItemStack redstone : List.of(new ItemStack(Items.REDSTONE), MaterialItemLookup.stack("gem", MaterialCatalog.get().material("Redstone"), 1))) {
            ItemStack diamond = new ItemStack(Items.DIAMOND);
            assertTrue(Crafting.craft(server, 3, 3, silver, glass, redstone, diamond, cutter, diamond, redstone, glass, silver).is(GTLaserWire.WIRE.asItem()));
            assertFalse(Crafting.craft(server, 3, 3, redstone, glass, silver, diamond, cutter, diamond, silver, glass, redstone).is(GTLaserWire.WIRE.asItem()), "Not mirrored");
        }
    }

    private static boolean isWire(JsonObject output) {
        return output != null && output.get("item").getAsString().equals("gregtech:gt.multitileentity") && output.get("meta").getAsInt() == 24900;
    }
}
