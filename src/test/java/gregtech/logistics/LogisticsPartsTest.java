package gregtech.logistics;

import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTLogistics;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static gregtech.logistics.LogisticsSite.fluid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wire, covers and drum by themselves. */
@ExtendWith(EphemeralTestServerProvider.class)
class LogisticsPartsTest {
    private static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : "Steel", "Steel"));
    }

    private static List<String> tell(LogisticsSite site, BlockPos pos, Direction side, MaterialToolItem tool) {
        site.site.messages().clear();
        site.click(pos, side, tool(tool));
        return List.copyOf(site.site.messages());
    }

    @Test
    void wiresConnectToWhatBelongsToTheNetwork(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            LogisticsWireBlock wire = GTLogistics.WIRE.get();
            BlockPos pos = site.east(1);
            site.wire(pos);
            assertTrue(wire.connect(site.site.level(), pos, Direction.WEST), "The core");
            site.place(pos.above(), "logistics_tank");
            assertTrue(wire.connect(site.site.level(), pos, Direction.UP));
            site.chest(pos.below());
            assertFalse(wire.connect(site.site.level(), pos, Direction.DOWN), "A chest needs a cover");
            site.place(pos.north(), "wire_gt01/tin");
            assertFalse(wire.connect(site.site.level(), pos, Direction.NORTH));

            site.place(pos.east(), "bridge/universal");
            site.wire(pos.east(2));
            assertTrue(wire.connect(site.site.level(), pos, Direction.EAST));
            assertTrue(ConnectorBlock.isConnected(site.site.state(pos.east(2)), Direction.WEST), "It connects back");
            assertFalse(ConnectorBlock.isConnected(site.site.state(pos.east(2)), Direction.EAST));
        });
    }

    @Test
    void coversOnlyFitIntoANetworkAndCloseTheWire(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            BlockPos pos = site.east(1);
            site.wire(pos, Direction.WEST, Direction.EAST);
            site.wire(pos.east(), Direction.WEST);
            site.hang(pos, Direction.EAST, 1096);
            assertFalse(ConnectorBlock.isConnected(site.site.state(pos), Direction.EAST));
            assertFalse(ConnectorBlock.isConnected(site.site.state(pos.east()), Direction.WEST));
            assertFalse(GTLogistics.WIRE.get().connect(site.site.level(), pos, Direction.EAST));

            ItemStack cover = new ItemStack(LogisticsSite.cover(1096));
            assertFalse(Covers.canInstall(site.place(pos.above(), "drum/bronze"), Direction.UP, cover));
            assertTrue(Covers.canInstall(site.place(pos.above(), "logistics_tank"), Direction.UP, cover));
            assertTrue(Covers.canInstall(site.core, Direction.NORTH, cover));
            assertTrue(Covers.canInstall(site.site.part(site.site.center().east(2)), Direction.EAST, cover));
            assertFalse(Covers.canInstall(site.site.part(site.site.center()), Direction.EAST, cover), "Nothing passes through processors");
        });
    }

    @Test
    void toolsSetCovers(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            BlockPos pos = site.east(1);
            BlockEntity wire = site.wire(pos, Direction.WEST);
            CoverSide side = site.hang(pos, Direction.UP, 1093);
            assertEquals(List.of("No Filter Set! (Priority: 0)", "Variable Target Stacksize"), tell(site, pos, Direction.UP, GTTools.MAGNIFYING_GLASS.get()));
            assertTrue(site.click(pos, Direction.UP, new ItemStack(Items.DIRT)).consumesAction());
            assertEquals("Exports: minecraft:dirt", site.site.messages().getLast());
            site.click(pos, Direction.UP, new ItemStack(Items.STICK));
            assertEquals(Items.DIRT, LogisticsBusCover.itemFilter(side), "It is set already");
            assertEquals(List.of("Priority: Generic"), tell(site, pos, Direction.UP, GTTools.SCREWDRIVER.get()));
            assertEquals(List.of("Priority: Semi-Filtered"), tell(site, pos, Direction.UP, GTTools.SCREWDRIVER.get()));
            assertEquals(List.of("Target Stacksize: 1"), tell(site, pos, Direction.UP, GTTools.WIRE_CUTTER.get()));
            assertEquals(List.of("Exports: minecraft:dirt (Priority: 2)", "Target Stacksize: 1"), tell(site, pos, Direction.UP, GTTools.MAGNIFYING_GLASS.get()));
            for (int i = 2; i <= 64; i++) tell(site, pos, Direction.UP, GTTools.WIRE_CUTTER.get());
            assertEquals(64, LogisticsBusCover.stackSize(side));
            assertEquals(List.of("Variable Target Stacksize"), tell(site, pos, Direction.UP, GTTools.WIRE_CUTTER.get()));
            assertEquals(2, LogisticsBusCover.chosenPriority(side));

            BlockEntity loaded = BlockEntity.loadStatic(pos, wire.getBlockState(), wire.saveWithFullMetadata(server.registryAccess()), server.registryAccess());
            assertEquals(Items.DIRT, LogisticsBusCover.itemFilter(Covers.at(loaded, Direction.UP)));
            assertEquals(2, Covers.at(loaded, Direction.UP).value());
            tell(site, pos, Direction.UP, GTTools.SOFT_HAMMER.get());
            assertNull(LogisticsBusCover.itemFilter(side));

            CoverSide water = site.hang(pos, Direction.NORTH, 1092);
            site.click(pos, Direction.NORTH, new ItemStack(Items.WATER_BUCKET));
            assertEquals("Stores: minecraft:water", site.site.messages().getLast());
            assertNotNull(LogisticsBusCover.fluidFilter(water));
        });
    }

    @Test
    void theDrumKeepsWhatItIsFor(MinecraftServer server) {
        LogisticsSite.on(server, site -> {
            BlockPos pos = site.east(3);
            var drum = (LogisticsDrumBlockEntity) site.place(pos, "logistics_tank");
            assertEquals(1_000_000, drum.tank().fill(fluid("water", 2_000_000), FluidAction.EXECUTE));
            assertEquals(0, drum.tank().fill(fluid("lava", 1), FluidAction.EXECUTE));
            assertEquals(1_000_000, drum.tank().drain(2_000_000, FluidAction.EXECUTE).getAmount());
            assertTrue(drum.tank().getFluidInTank(0).isEmpty());
            assertEquals(0, drum.tank().fill(fluid("lava", 1), FluidAction.EXECUTE));

            drum = (LogisticsDrumBlockEntity) site.site.reload(pos);
            BlockState state = drum.getBlockState();
            List<ItemStack> drops = Block.getDrops(state, site.site.level(), pos, drum);
            assertEquals(1, drops.size());
            assertEquals(drum.contents(), drops.getFirst().get(GTLogistics.DRUM_CONTENTS));
            ItemStack item = drops.getFirst();
            assertEquals(16, item.getMaxStackSize());
            var inHand = LogisticsDrumItem.fluidAccess(item);
            assertEquals(0, inHand.fill(fluid("lava", 5), FluidAction.EXECUTE));
            assertEquals(5, inHand.fill(fluid("water", 5), FluidAction.EXECUTE));
            assertEquals(1, item.getMaxStackSize());
            drum.applyComponentsFromItemStack(item);
            assertEquals(5, drum.contents().amount());
            drum.tank().drain(5, FluidAction.EXECUTE);
            site.click(pos, Direction.UP, tool(GTTools.SOFT_HAMMER.get()));
            assertEquals(DrumContents.EMPTY, drum.contents());

            assertEquals(List.of("Will fill vertically adjacent Tanks (depending on Gravity and State of Matter)"), tell(site, pos, Direction.UP, GTTools.MONKEY_WRENCH.get()));
            site.place(pos.below(), "drum/bronze");
            drum.tank().fill(new FluidStack(Fluids.WATER, 700), FluidAction.EXECUTE);
            site.site.site().tick(1, drum);
            assertEquals(700, site.site.fluids(pos.below(), Direction.UP).getFluidInTank(0).getAmount());
        });
    }
}
