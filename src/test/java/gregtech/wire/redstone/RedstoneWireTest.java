package gregtech.wire.redstone;

import gregtech.cover.Covers;
import gregtech.registry.GTRedstoneWires;
import gregtech.tool.ToolMaterials;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Signals in wires for redstone, tick by tick, and what others see of them. */
@ExtendWith(EphemeralTestServerProvider.class)
class RedstoneWireTest {
    private static int power(RedstoneWireBlockEntity wire) {
        return wire.getBlockState().getValue(BareRedstoneWireBlock.POWER);
    }

    private static int signal(WireSite site, BlockPos wire, Direction side) {
        return site.site().level.getSignal(wire, side.getOpposite());
    }

    /** A lever is the only thing that gives exactly 15 to one side. */
    @Test
    void aSignalReachesTheOtherEndInTheSameTick(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity[] row = site.row(8, "red_alloy");
            BlockPos lamp = row[7].getBlockPos().east();
            site.set(lamp, Blocks.REDSTONE_LAMP);
            site.set(row[0].getBlockPos().west(), Blocks.REDSTONE_BLOCK);
            site.tick(0, 1, row);
            for (int i = 0; i < row.length; i++) {
                assertEquals(15 * RedstoneWireBlockEntity.FULL_STEP - (i + 1) * (RedstoneWireBlockEntity.FULL_STEP / 16), row[i].redstone());
                assertEquals(15, power(row[i]));
            }
            assertTrue(site.site().level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT));

            // And it is gone as fast, although every wire still sees one that has a signal.
            site.set(row[0].getBlockPos().west(), Blocks.AIR);
            site.tick(1, 1, row);
            for (RedstoneWireBlockEntity wire : row) assertEquals(0, power(wire));
            assertTrue(row[7].redstone() <= 0);
            assertEquals(0, signal(site, row[7].getBlockPos(), Direction.EAST));
        });
    }

    /** One level is lost in 16 blocks of red alloy and lumium, and in 64 of signalum. */
    @Test
    void losesALevelNowAndThen(MinecraftServer server) {
        for (String material : List.of("red_alloy", "signalum", "lumium")) {
            long range = GTRedstoneWires.wires().filter(wire -> wire.getId().getPath().endsWith("/" + material)).findFirst().orElseThrow().get().type().range();
            assertEquals(material.equals("signalum") ? 64 : 16, range);
        }
        WireSite.on(server, site -> {
            // Up and down in a snake of 18 blocks.
            BlockPos start = site.center().offset(-4, 0, -4);
            RedstoneWireBlockEntity[] snake = new RedstoneWireBlockEntity[18];
            for (int i = 0; i < 9; i++) snake[i] = site.place(start.offset(i, 0, 0), "red_alloy", i == 0 ? new Direction[] {Direction.EAST, Direction.WEST}
                    : i == 8 ? new Direction[] {Direction.WEST, Direction.SOUTH} : new Direction[] {Direction.EAST, Direction.WEST});
            for (int i = 0; i < 9; i++) snake[17 - i] = site.place(start.offset(i, 0, 1), "red_alloy", i == 0 ? new Direction[] {Direction.EAST, Direction.WEST}
                    : i == 8 ? new Direction[] {Direction.WEST, Direction.NORTH} : new Direction[] {Direction.EAST, Direction.WEST});
            site.set(start.west(), Blocks.REDSTONE_BLOCK);
            site.tick(0, 1, snake);
            assertEquals(15, power(snake[15]));
            // The division leaves a tiny rest, as in the original.
            assertEquals(15, power(snake[16 - 1]));
            assertEquals(14, power(snake[17]));
        });
    }

    @Test
    void onlyOpenEndsGiveASignalAndNeverBack(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity wire = site.place(site.center(), "red_alloy/insulated", Direction.EAST, Direction.WEST);
            site.set(site.center().west(), Blocks.REDSTONE_BLOCK);
            site.tick(0, 1, wire);
            assertEquals(15, signal(site, site.center(), Direction.EAST));
            assertEquals(0, signal(site, site.center(), Direction.WEST));
            assertEquals(0, signal(site, site.center(), Direction.UP));

            // Solid blocks and dust pass on one less.
            site.set(site.center().east(), Blocks.STONE);
            assertEquals(14, signal(site, site.center(), Direction.EAST));
            assertEquals(14, site.site().level.getDirectSignal(site.center(), Direction.WEST));
            site.set(site.center().east().below(), Blocks.STONE);
            site.set(site.center().east(), Blocks.REDSTONE_WIRE);
            assertEquals(14, site.site().level.getBlockState(site.center().east()).getValue(RedStoneWireBlock.POWER));
        });
    }

    @Test
    void takesWhatDustAndLeversGive(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity wire = site.place(site.center(), "red_alloy", Direction.EAST);
            BlockPos east = site.center().east();
            site.set(east.below(), Blocks.STONE);
            site.set(east.east().below(), Blocks.STONE);
            site.set(east, Blocks.REDSTONE_WIRE);
            site.set(east.east(), Blocks.REDSTONE_WIRE);
            site.set(east.east().east(), Blocks.REDSTONE_BLOCK);
            site.tick(0, 1, wire);
            assertEquals(14, power(wire));
            assertEquals(13, site.site().level.getBlockState(site.center()).getAnalogOutputSignal(site.site().level, site.center()), "Rounded down");
            site.set(east.east().east(), Blocks.AIR);
            site.tick(1, 1, wire);
            assertEquals(0, power(wire));

            BlockState lever = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, true);
            site.site().level.setBlockAndUpdate(east, lever);
            site.tick(2, 1, wire);
            assertEquals(15, power(wire));
        });
    }

    /** What a dispenser passes on would keep a wire alive for ever. */
    @Test
    void takesNothingFromBlocksThatOnlyUseIt(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity wire = site.place(site.center(), "red_alloy", Direction.EAST);
            site.set(site.center().east(), Blocks.DISPENSER);
            site.set(site.center().east().east(), Blocks.REDSTONE_BLOCK);
            site.set(site.center().east().above(), Blocks.LEVER);
            site.tick(0, 2, wire);
            assertEquals(0, power(wire));
        });
    }

    @Test
    void onlyLumiumGivesLight(MinecraftServer server) {
        BlockState lumium = WireSite.block("lumium").defaultBlockState();
        for (int power = 0; power <= 15; power++) assertEquals(power, lumium.setValue(BareRedstoneWireBlock.POWER, power).getLightEmission());
        assertEquals(0, WireSite.block("red_alloy").defaultBlockState().setValue(BareRedstoneWireBlock.POWER, 15).getLightEmission());
        assertFalse(WireSite.block("lumium/insulated").defaultBlockState().hasProperty(BareRedstoneWireBlock.POWER));
        assertEquals(0, WireSite.block("lumium/insulated").defaultBlockState().getLightEmission());
    }

    @Test
    void wiresConnectToEachOtherAndToAnything(MinecraftServer server) {
        WireSite.on(server, site -> {
            site.set(site.center().below(), Blocks.STONE);
            site.click(site.center().below(), Direction.UP, new ItemStack(WireSite.block("red_alloy")));
            RedstoneWireBlockEntity first = site.wire(site.center());
            assertTrue(RedstoneWireBlock.isConnected(first.getBlockState(), Direction.DOWN), "To what it was placed against");
            site.click(site.center(), Direction.EAST, new ItemStack(WireSite.block("signalum/insulated")));
            assertTrue(RedstoneWireBlock.isConnected(first.getBlockState(), Direction.EAST));
            ItemStack cutter = GTTools.WIRE_CUTTER.get().create(ToolMaterials.of("Steel", "Steel"));
            site.click(site.center(), Direction.UP, cutter);
            assertTrue(RedstoneWireBlock.isConnected(first.getBlockState(), Direction.UP));
            site.click(site.center(), Direction.UP, cutter);
            assertFalse(RedstoneWireBlock.isConnected(first.getBlockState(), Direction.UP));
        });
    }

    /** Closing a wire cuts everything behind it off at once. */
    @Test
    void aClosedConnectionStopsTheSignal(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity[] row = site.row(3, "lumium");
            site.set(row[0].getBlockPos().west(), Blocks.REDSTONE_BLOCK);
            site.tick(0, 1, row);
            assertEquals(15, power(row[2]));
            ((RedstoneWireBlock) row[0].getBlockState().getBlock()).disconnect(site.site().level, row[0].getBlockPos(), Direction.EAST);
            site.tick(1, 1, row);
            assertEquals(15, power(row[0]));
            assertEquals(0, power(row[2]));
            ((RedstoneWireBlock) row[0].getBlockState().getBlock()).connect(site.site().level, row[0].getBlockPos(), Direction.EAST);
            site.tick(2, 1, row);
            assertEquals(15, power(row[2]));
        });
    }

    @Test
    void aSelectorGivesAWireASignalOfItsOwn(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity[] row = site.row(2, "red_alloy");
            assertTrue(Covers.install(row[0], Direction.UP, new ItemStack(OldItems.find("gregapi:gt.integrated_circuit", 5).iterator().next())));
            site.tick(0, 2, row);
            assertEquals(5, power(row[1]));
            Covers.of(row[0]).remove(Direction.UP);
            site.tick(2, 1, row);
            assertEquals(0, power(row[1]));
        });
    }

    @Test
    void savesItsSignal(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity wire = site.place(site.center(), "red_alloy", Direction.WEST);
            site.set(site.center().west(), Blocks.REDSTONE_BLOCK);
            site.tick(0, 1, wire);
            CompoundTag saved = wire.saveWithFullMetadata(server.registryAccess());
            RedstoneWireBlockEntity loaded = (RedstoneWireBlockEntity) BlockEntity.loadStatic(site.center(), wire.getBlockState(), saved, server.registryAccess());
            assertEquals(wire.redstone(), loaded.redstone());
        });
    }

    @Test
    void aTorchTurnsTheSignalAround(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity[] row = site.row(2, "red_alloy");
            BlockPos end = row[1].getBlockPos();
            site.click(end, Direction.EAST, new ItemStack(Items.REDSTONE_TORCH));
            assertFalse(RedstoneWireBlock.isConnected(row[1].getBlockState(), Direction.EAST));
            assertFalse(((RedstoneWireBlock) row[1].getBlockState().getBlock()).connect(site.site().level, end, Direction.EAST));
            site.tick(0, 1, row);
            assertEquals(15, signal(site, end, Direction.EAST));
            assertEquals(15, site.site().level.getDirectSignal(end, Direction.WEST));
            site.set(row[0].getBlockPos().west(), Blocks.REDSTONE_BLOCK);
            assertEquals(15, signal(site, end, Direction.EAST));
            site.tick(1, 1, row);
            assertEquals(0, signal(site, end, Direction.EAST), "In the same tick as the wire");
        });
    }

    @Test
    void aRepeaterMakesAWeakSignalFull(MinecraftServer server) {
        WireSite.on(server, site -> {
            RedstoneWireBlockEntity wire = site.place(site.center(), "red_alloy");
            assertTrue(Covers.install(wire, Direction.EAST, new ItemStack(Items.REPEATER)));
            site.tick(0, 1, wire);
            assertEquals(0, signal(site, site.center(), Direction.EAST));
            wire.adjust(1);
            site.tick(1, 1, wire);
            assertEquals(1, power(wire));
            assertEquals(15, signal(site, site.center(), Direction.EAST));
            // They are for wires only.
            assertFalse(Covers.canInstall(site.site().place(site.center().above(), "drum/bronze", BlockEntity.class), Direction.UP, new ItemStack(Items.REPEATER)));
        });
    }
}
