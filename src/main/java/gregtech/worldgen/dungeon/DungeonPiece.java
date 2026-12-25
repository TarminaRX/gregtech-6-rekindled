package gregtech.worldgen.dungeon;

import gregtech.registry.GTDungeons;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One chunk of a dungeon, mob farms with the chunks around them. It only keeps where its dungeon starts and which of its pieces
 * it is: the plan is worked out again from the seed, see {@link DungeonPlans}.
 */
public final class DungeonPiece extends StructurePiece {
    private final long worldSeed;
    private final int startX, startZ, index;

    DungeonPiece(long worldSeed, int startX, int startZ, int index, DungeonBuilder.Plan plan, int bottom, int top) {
        super(GTDungeons.PIECE.get(), 0, box(plan, index, bottom, top));
        this.worldSeed = worldSeed;
        this.startX = startX;
        this.startZ = startZ;
        this.index = index;
    }

    public DungeonPiece(CompoundTag tag) {
        super(GTDungeons.PIECE.get(), tag);
        worldSeed = tag.getLong("world_seed");
        startX = tag.getInt("start_x");
        startZ = tag.getInt("start_z");
        index = tag.getInt("index");
    }

    private static BoundingBox box(DungeonBuilder.Plan plan, int index, int bottom, int top) {
        DungeonBuilder.Piece piece = plan.pieces().get(index);
        Dungeon dungeon = plan.dungeon();
        int reach = piece.reachesNeighbours() ? 16 : 0;
        int x = dungeon.originX() + piece.roomX() * 16, z = dungeon.originZ() + piece.roomZ() * 16;
        return new BoundingBox(x - reach, bottom, z - reach, x + 15 + reach, top - 1, z + 15 + reach);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("world_seed", worldSeed);
        tag.putInt("start_x", startX);
        tag.putInt("start_z", startZ);
        tag.putInt("index", index);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk,
                            ChunkPos chunkPos, BlockPos pivot) {
        DungeonBuilder.Plan plan = DungeonPlans.get(worldSeed, startX, startZ);
        LevelCanvas canvas = new LevelCanvas(level, chunk, plan.dungeon());
        DungeonBuilder.place(plan.dungeon(), plan.pieces().get(index), canvas, DungeonPlans.OPTIONS);
        canvas.finish();
    }
}
