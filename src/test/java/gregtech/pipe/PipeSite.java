package gregtech.pipe;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.function.Consumer;

/** Builds fluid pipes on a {@link TestSite} and ticks them. */
record PipeSite(TestSite site) {
    static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    static void on(MinecraftServer server, Consumer<PipeSite> test) {
        TestSite.on(server, site -> test.accept(new PipeSite(site)));
    }

    BlockPos center() {
        return site.center();
    }

    /** Puts a pipe there without connecting it to anything. */
    FluidPipeBlockEntity place(BlockPos pos, String pipe, Direction... connections) {
        BlockState state = BuiltInRegistries.BLOCK.get(GregTech.id("fluid_pipe/" + pipe)).defaultBlockState();
        for (Direction side : connections) state = ConnectorBlock.withConnection(state, side, true);
        site.level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        FluidPipeBlockEntity placed = pipe(pos);
        // The game does this at the start of its next tick, which the test server does not have.
        placed.onLoad();
        return placed;
    }

    /** A straight row to the east whose ends are closed. */
    FluidPipeBlockEntity[] row(int length, String pipe) {
        FluidPipeBlockEntity[] row = new FluidPipeBlockEntity[length];
        for (int i = 0; i < length; i++) {
            BlockPos pos = center().east(i - length / 2);
            if (length == 1) row[i] = place(pos, pipe);
            else if (i == 0) row[i] = place(pos, pipe, Direction.EAST);
            else if (i == length - 1) row[i] = place(pos, pipe, Direction.WEST);
            else row[i] = place(pos, pipe, Direction.EAST, Direction.WEST);
        }
        return row;
    }

    FluidPipeBlockEntity pipe(BlockPos pos) {
        return (FluidPipeBlockEntity) site.level.getBlockEntity(pos);
    }

    BlockState state(BlockPos pos) {
        return site.level.getBlockState(pos);
    }

    boolean isConnected(BlockPos pos, Direction side) {
        return ConnectorBlock.isConnected(state(pos), side);
    }

    void tick(int times) {
        for (int i = 0; i < times; i++) FluidPipeTicker.tick(site.level);
    }

    /** Fills in something from nowhere, and returns how much fitted. */
    static int fill(FluidPipeBlockEntity pipe, String fluid, int amount) {
        return pipe.access(null).fill(new FluidStack(GTFluids.get(fluid), amount), FluidAction.EXECUTE);
    }

    /** Uses an item of a survival player on a block. */
    InteractionResult use(ItemStack stack, BlockPos pos, Direction face, Vec3 where) {
        ServerPlayer player = TestPlayers.holding(site.level, stack);
        UseOnContext click = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(pos).add(where), face, pos, false));
        InteractionResult first = player.getMainHandItem().onItemUseFirst(click);
        return first == InteractionResult.PASS ? player.getMainHandItem().useOn(click) : first;
    }

    InteractionResult wrench(BlockPos pos, Direction face, Vec3 where) {
        return use(GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel")), pos, face, where);
    }

    static ItemStack item(String pipe) {
        return new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id("fluid_pipe/" + pipe)));
    }
}
