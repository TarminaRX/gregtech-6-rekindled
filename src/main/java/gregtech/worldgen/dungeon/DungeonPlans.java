package gregtech.worldgen.dungeon;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The plans of the dungeons that are being generated. A plan is worked out again from the seed whenever it is needed, so chunks
 * that are saved need nothing but where their dungeon starts. A few are kept, because neighbouring chunks are generated together.
 */
public final class DungeonPlans {
    /** Chunks are built from these: pillars and ores in bedrock have numbers of their own, and newer blocks stand in for mods. */
    public static final DungeonBuilder.Options OPTIONS = new DungeonBuilder.Options(true, true, PortBedrockVein.INSTANCE);
    private static final int KEPT = 32;
    private static final Map<Long, DungeonBuilder.Plan> RECENT = new LinkedHashMap<>(KEPT, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, DungeonBuilder.Plan> eldest) {
            return size() > KEPT;
        }
    };

    private DungeonPlans() {}

    /** The seed of the dungeon that starts in this chunk, made from the world's. */
    public static long seedOf(long worldSeed, int chunkX, int chunkZ) {
        long seed = worldSeed ^ 0x67745F64756E67L;
        seed += chunkX * 0x9E3779B97F4A7C15L;
        seed = (seed ^ seed >>> 30) * 0xBF58476D1CE4E5B9L;
        seed += chunkZ * 0xC2B2AE3D27D4EB4FL;
        seed = (seed ^ seed >>> 27) * 0x94D049BB133111EBL;
        return seed ^ seed >>> 31;
    }

    public static DungeonBuilder.Plan get(long worldSeed, int chunkX, int chunkZ) {
        long seed = seedOf(worldSeed, chunkX, chunkZ);
        synchronized (RECENT) {
            DungeonBuilder.Plan plan = RECENT.get(seed);
            if (plan != null && plan.dungeon().chunkX(plan.dungeon().width() / 2) == chunkX) return plan;
        }
        DungeonBuilder.Plan plan = DungeonBuilder.plan(seed, chunkX, chunkZ, OPTIONS);
        synchronized (RECENT) {
            RECENT.put(seed, plan);
        }
        return plan;
    }
}
