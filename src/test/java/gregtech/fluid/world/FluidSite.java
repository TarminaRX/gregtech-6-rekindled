package gregtech.fluid.world;

import gregtech.TestLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.function.Predicate;

/** A basin of stone with an inside of 11 by 11 blocks, in which fluids can flow. */
final class FluidSite implements AutoCloseable {
    static final BlockPos CENTER = new BlockPos(4008, 100, 8);
    static final int RADIUS = 5;
    private static final int HEIGHT = 12;
    private static final int LOADED_CHUNKS = 3;

    final ServerLevel level;
    private long time;

    FluidSite(MinecraftServer server) {
        level = TestLevels.overworld(server);
        ChunkPos middle = new ChunkPos(CENTER);
        for (int x = -LOADED_CHUNKS; x <= LOADED_CHUNKS; x++) {
            for (int z = -LOADED_CHUNKS; z <= LOADED_CHUNKS; z++) level.setChunkForced(middle.x + x, middle.z + z, true);
        }
        TestLevels.loadEntities(level, CENTER);
        time = level.getGameTime();
        clear(Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-RADIUS, 0, -RADIUS), CENTER.offset(RADIUS, HEIGHT, RADIUS))) {
            quietly(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private void clear(Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-RADIUS - 3, -4, -RADIUS - 3), CENTER.offset(RADIUS + 3, HEIGHT, RADIUS + 3))) {
            quietly(pos, block.defaultBlockState());
        }
        level.getBlockTicks().clearArea(BoundingBox.fromCorners(CENTER.offset(-20, -20, -20), CENTER.offset(20, 30, 20)));
    }

    private void quietly(BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Puts a block somewhere, relative to the middle of the floor. */
    void set(int x, int y, int z, BlockState state) {
        level.setBlockAndUpdate(at(x, y, z), state);
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    static BlockPos at(int x, int y, int z) {
        return CENTER.offset(x, y, z);
    }

    BlockState get(int x, int y, int z) {
        return level.getBlockState(at(x, y, z));
    }

    /** Lets so many rounds of planned ticks happen. */
    void flow(int rounds) {
        for (int i = 0; i < rounds; i++) {
            time += 1000;
            level.getBlockTicks().tick(time, Integer.MAX_VALUE, (pos, block) -> {
                BlockState state = level.getBlockState(pos);
                if (state.is(block)) state.tick(level, pos, level.random);
            });
        }
    }

    int count(Predicate<BlockState> predicate) {
        int count = 0;
        for (BlockPos pos : inside()) if (predicate.test(level.getBlockState(pos))) count++;
        return count;
    }

    /** How many eighths of a finite fluid there are. */
    int eighths(WorldFluidKind kind) {
        int eighths = 0;
        for (BlockPos pos : inside()) {
            BlockState state = level.getBlockState(pos);
            if (state.is(kind.block())) eighths += FiniteFluidBlock.eighthsIn(state);
        }
        return eighths;
    }

    private static Iterable<BlockPos> inside() {
        return BlockPos.betweenClosed(CENTER.offset(-RADIUS, 0, -RADIUS), CENTER.offset(RADIUS, HEIGHT, RADIUS));
    }

    static BlockState of(WorldFluidKind kind, int eighths) {
        return ((WorldFluidBlock) kind.block()).withAmount(eighths);
    }

    @Override
    public void close() {
        clear(Blocks.AIR);
    }
}
