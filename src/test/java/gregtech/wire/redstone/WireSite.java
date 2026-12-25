package gregtech.wire.redstone;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.cover.CoverTicker;
import gregtech.machine.TestSite;
import gregtech.pipe.ConnectorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/** Builds wires for redstone on a {@link TestSite} and ticks them together with their covers. */
public record WireSite(TestSite site) {
    public static void on(MinecraftServer server, Consumer<WireSite> test) {
        TestSite.on(server, site -> test.accept(new WireSite(site)));
    }

    public BlockPos center() {
        return site.center();
    }

    public static Block block(String wire) {
        return BuiltInRegistries.BLOCK.getOptional(GregTech.id("redstone_wire/" + wire)).orElseThrow();
    }

    public RedstoneWireBlockEntity place(BlockPos pos, String wire, Direction... connections) {
        BlockState state = block(wire).defaultBlockState();
        for (Direction side : connections) state = ConnectorBlock.withConnection(state, side, true);
        site.level.setBlockAndUpdate(pos, state);
        return wire(pos);
    }

    /** A row to the east that is open at both ends and begins at the western edge of the site. */
    public RedstoneWireBlockEntity[] row(int length, String wire) {
        RedstoneWireBlockEntity[] row = new RedstoneWireBlockEntity[length];
        for (int i = 0; i < length; i++) row[i] = place(center().offset(i - 4, 0, 0), wire, Direction.EAST, Direction.WEST);
        return row;
    }

    public RedstoneWireBlockEntity wire(BlockPos pos) {
        return (RedstoneWireBlockEntity) site.level.getBlockEntity(pos);
    }

    public void set(BlockPos pos, Block block) {
        site.level.setBlockAndUpdate(pos, block.defaultBlockState());
    }

    public void tick(long time, int times, RedstoneWireBlockEntity... wires) {
        for (int i = 0; i < times; i++) {
            CoverTicker.tick(site.level, time + i);
            site.tick(1, wires);
            CoverTicker.tickAfterBlocks(site.level, time + i);
        }
    }

    public InteractionResult click(BlockPos pos, Direction face, ItemStack held) {
        ServerPlayer player = TestPlayers.holding(site.level, held);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
        return player.gameMode.useItemOn(player, site.level, held, InteractionHand.MAIN_HAND, hit);
    }
}
