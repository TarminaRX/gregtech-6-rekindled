package gregtech.worldgen.dungeon;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.registry.GTDungeons;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.Optional;

/**
 * The original's grid: one place in every {@link DungeonLayout#GRID} chunks along both axes, mirrored at 0. Which of those have
 * a dungeon, {@link DungeonStructure} decides. It is a kind of random spread so that {@code /locate} searches it.
 */
public final class DungeonPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<DungeonPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> placementCodec(instance).apply(instance, DungeonPlacement::new));

    private DungeonPlacement(Vec3i locateOffset, FrequencyReductionMethod method, float frequency, int salt, Optional<ExclusionZone> exclusionZone) {
        super(locateOffset, method, frequency, salt, exclusionZone, DungeonLayout.GRID, 0, RandomSpreadType.LINEAR);
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int regionX, int regionZ) {
        return new ChunkPos(DungeonLayout.gridChunk(regionX), DungeonLayout.gridChunk(regionZ));
    }

    @Override
    public StructurePlacementType<?> type() {
        return GTDungeons.GRID.get();
    }
}
