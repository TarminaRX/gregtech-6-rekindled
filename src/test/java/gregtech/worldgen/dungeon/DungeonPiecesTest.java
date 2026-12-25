package gregtech.worldgen.dungeon;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Chunks of a dungeon built one by one, as the game generates them, in any order, give the same dungeon as the original builds
 * at once.
 */
class DungeonPiecesTest {
    private static final DungeonBuilder.Options SEPARATE_PILLARS = new DungeonBuilder.Options(true, false, BedrockVein.ORIGINAL_NUMBERS);

    @Test
    void chunksInAnyOrderMakeTheOriginalsDungeon() throws IOException {
        for (DungeonSamplesTest.Sample sample : DungeonSamplesTest.read().dungeons()) {
            // Without caves no pillar is needed below a room, so numbers of their own change nothing.
            SampleGround whole = new SampleGround(false);
            DungeonBuilder.buildAll(sample.seed(), sample.chunkX(), sample.chunkZ(), whole, DungeonBuilder.Options.ORIGINAL);
            DungeonBuilder.Plan plan = DungeonBuilder.plan(sample.seed(), sample.chunkX(), sample.chunkZ(), SEPARATE_PILLARS);

            List<int[]> chunks = new ArrayList<>();
            Dungeon dungeon = plan.dungeon();
            for (int i = 0; i < dungeon.width(); i++) for (int j = 0; j < dungeon.depth(); j++) chunks.add(new int[] {i, j});
            Random random = new Random(sample.seed());
            for (int order = 0; order < 3; order++) {
                Collections.shuffle(chunks, random);
                SampleGround pieces = new SampleGround(false);
                for (int[] chunk : chunks) {
                    Clipped clipped = new Clipped(pieces, dungeon.originX() + chunk[0] * 16, dungeon.originZ() + chunk[1] * 16);
                    for (DungeonBuilder.Piece piece : plan.pieces()) {
                        int reach = piece.reachesNeighbours() ? 1 : 0;
                        if (Math.abs(piece.roomX() - chunk[0]) <= reach && Math.abs(piece.roomZ() - chunk[1]) <= reach) {
                            DungeonBuilder.place(dungeon, piece, clipped, SEPARATE_PILLARS);
                        }
                    }
                }
                assertEquals(whole.placed(), pieces.placed(), "seed " + sample.seed() + ", order " + order);
            }
        }
    }

    @Test
    void everyCellOfTheGridHasOnePlaceForADungeon() {
        for (int chunk = -200; chunk <= 200; chunk++) {
            int place = DungeonLayout.gridChunk(chunk);
            assertEquals(Math.floorDiv(chunk, DungeonLayout.GRID), Math.floorDiv(place, DungeonLayout.GRID), "chunk " + chunk);
            assertEquals(place, DungeonLayout.gridChunk(place));
            assertEquals(Math.abs(place) % DungeonLayout.GRID, DungeonLayout.GRID / 2, "chunk " + chunk);
            // Far from the origin, every place on the grid is one where the original accepts a dungeon.
            assertTrue(DungeonLayout.isCandidate(place, 1000 * DungeonLayout.GRID + DungeonLayout.GRID / 2));
        }
    }

    @Test
    void onlyMobFarmsBuildOutsideTheirChunk() throws IOException {
        for (DungeonSamplesTest.Sample sample : DungeonSamplesTest.read().dungeons()) {
            DungeonBuilder.Plan plan = DungeonBuilder.plan(sample.seed(), sample.chunkX(), sample.chunkZ(), SEPARATE_PILLARS);
            Dungeon dungeon = plan.dungeon();
            for (DungeonBuilder.Piece piece : plan.pieces()) {
                SampleGround ground = new SampleGround(true);
                DungeonBuilder.place(dungeon, piece, ground, SEPARATE_PILLARS);
                int reach = piece.reachesNeighbours() ? 16 : 0;
                int minX = dungeon.originX() + piece.roomX() * 16 - reach, minZ = dungeon.originZ() + piece.roomZ() * 16 - reach;
                for (long key : ground.placed().keySet()) {
                    int x = (int) (key >>> 36) - (1 << 20), z = (int) ((key >>> 12) & 0xFFFFFF) - (1 << 20);
                    assertTrue(x >= minX && x < minX + 16 + 2 * reach && z >= minZ && z < minZ + 16 + 2 * reach, piece.kindName() + " at " + x + " " + z);
                }
            }
        }
    }

    /** Lets through only what goes into one chunk, as a structure piece only builds in the chunk that is generated. */
    private record Clipped(SampleGround ground, int minX, int minZ) implements DungeonCanvas {
        @Override
        public void set(int x, int y, int z, OldPlacement placement) {
            if (x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16) ground.set(x, y, z, placement);
        }

        @Override public boolean isOpaque(int x, int y, int z) {return ground.isOpaque(x, y, z);}
        @Override public boolean isWeak(int x, int y, int z) {return ground.isWeak(x, y, z);}
        @Override public boolean isUnbreakable(int x, int y, int z) {return ground.isUnbreakable(x, y, z);}
        @Override public boolean isLiquid(int x, int y, int z) {return ground.isLiquid(x, y, z);}
        @Override public boolean canSeeSky(int x, int y, int z) {return ground.canSeeSky(x, y, z);}
        @Override public boolean isOpenOrWood(int x, int y, int z) {return ground.isOpenOrWood(x, y, z);}
        @Override public int bottom() {return ground.bottom();}
        @Override public int top() {return ground.top();}
    }
}
