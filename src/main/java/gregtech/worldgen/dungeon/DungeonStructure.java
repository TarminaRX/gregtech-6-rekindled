package gregtech.worldgen.dungeon;

import com.mojang.serialization.MapCodec;
import gregtech.registry.GTDungeons;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;
import java.util.Random;

/**
 * The original's large dungeons as a structure of the game, which {@code /locate} finds. Every chunk of a dungeon is a piece
 * of its own, see {@link DungeonPiece}.
 */
public final class DungeonStructure extends Structure {
    public static final MapCodec<DungeonStructure> CODEC = simpleCodec(DungeonStructure::new);

    public DungeonStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        if (!DungeonLayout.isCandidate(chunk.x, chunk.z)) return Optional.empty();
        // The original's chance, from numbers of this dungeon's own. Those of the placement repeat along rows of the grid.
        if (new Random(DungeonPlans.seedOf(context.seed(), chunk.x, chunk.z)).nextInt(DungeonLayout.PROBABILITY) != 0) return Optional.empty();
        DungeonBuilder.Plan plan = DungeonPlans.get(context.seed(), chunk.x, chunk.z);
        int bottom = context.heightAccessor().getMinBuildHeight(), top = context.heightAccessor().getMaxBuildHeight();
        BlockPos middle = new BlockPos(chunk.getMiddleBlockX(), plan.dungeon().y(), chunk.getMiddleBlockZ());
        return Optional.of(new GenerationStub(middle, pieces -> {
            for (int index = 0; index < plan.pieces().size(); index++) {
                pieces.addPiece(new DungeonPiece(context.seed(), chunk.x, chunk.z, index, plan, bottom, top));
            }
        }));
    }

    @Override
    public StructureType<?> type() {
        return GTDungeons.DUNGEON.get();
    }
}
