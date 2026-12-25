package gregtech.worldgen.dungeon;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Builds the chunks of a dungeon in the original's order, and remembers for each what it needs to be built again by itself.
 *
 * <p>The original builds all chunks of a dungeon at once. Some depend on others: which kind of room comes up, which keys exist
 * and where they lie. Here that is worked out once without building anything, and every chunk keeps what was true when it came.
 * Then any chunk can be built at any time, in any order, and the dungeon is the same.
 */
public final class DungeonBuilder {
    static final String WORKSHOP = "gt.dungeon.workshop", MINING_BEDROCK = "gt.dungeon.mining.bedrock", LIBRARY = "gt.dungeon.library",
            LIBRARY_NORMAL = "gt.dungeon.library.normal", FARM_MOBS = "gt.dungeon.farm.mobs", FARM_CROP = "gt.dungeon.farm.crop",
            FARM_FISH = "gt.dungeon.farm.fish", NETHER_PORTAL = "gt.dungeon.portal.nether", END_PORTAL = "gt.dungeon.portal.end";
    /** Portals to the dimensions of mods that are not there. */
    private static final Set<String> MISSING_PORTALS = Set.of("gt.dungeon.portal.twilight", "gt.dungeon.portal.aether", "gt.dungeon.portal.myst");
    static final int[] HORIZONTAL_SIDES = {2, 3, 4, 5};
    private static final int KEYS = 5;

    static final DungeonChunk PISTON_DOOR = new PistonDoor(), EMPTY = new EmptyRoom(), CORRIDOR = new Corridor(), CROSSING = new CrossingCorridor(),
            JUNCTION = new JunctionCorridor(), ENTRANCE = new Entrance(), BARRACKS = new Barracks();
    /** Rooms that need another mod. They never come up, but they keep their place in the lists that the original picks from. */
    private static final DungeonChunk OF_ANOTHER_MOD = room -> false;
    static final List<DungeonChunk> ROOMS = List.of(new Workshop(), new BedrockMiningRoom(), new NormalLibrary(), OF_ANOTHER_MOD, OF_ANOTHER_MOD,
            new MobFarm(), new CropFarm(), new FishFarm());
    static final List<DungeonChunk> DEAD_ENDS = List.of(new StorageRoom(), new NetherPortalRoom(), new EndPortalRoom(), OF_ANOTHER_MOD,
            OF_ANOTHER_MOD, OF_ANOTHER_MOD);

    private DungeonBuilder() {}

    /**
     * @param separatePillars whether pillars below rooms draw numbers of their own, see {@link DungeonRoom#pillarRandom}
     * @param newerBlocks     whether to use blocks that only mods brought to 1.7.10
     */
    public record Options(boolean separatePillars, boolean newerBlocks, BedrockVein vein) {
        /** Exactly what the original does without other mods. */
        public static final Options ORIGINAL = new Options(false, false, BedrockVein.ORIGINAL_NUMBERS);
    }

    /**
     * One chunk of a dungeon, with what it needs to be built by itself.
     *
     * @param keysBefore which keys other chunks had put somewhere when this one came
     * @param tagsBefore which rooms there were already when this one came
     * @param isRoom     whether it is one of the rooms, not a corridor, the entrance or the barracks
     */
    public record Piece(int roomX, int roomZ, DungeonChunk kind, long seed, boolean[] keysBefore, Set<String> tagsBefore, boolean isRoom) {
        public String kindName() {
            return kind.getClass().getSimpleName();
        }

        /** Mob farms reach into the chunks around them. */
        public boolean reachesNeighbours() {
            return kind instanceof MobFarm;
        }
    }

    /** All that is decided about a dungeon, and its chunks in the order in which the original builds them. */
    public record Plan(Dungeon dungeon, List<Piece> pieces) {}

    /**
     * Plans the dungeon that starts in this chunk, without building anything.
     *
     * @param seed of all its random numbers. The export of the original's dungeons used the same, so a sample's seed gives the
     *             sample
     */
    public static Plan plan(long seed, int chunkX, int chunkZ, Options options) {
        Random random = new Random(seed);
        // The original has decided here whether there is a dungeon at all.
        random.nextInt(DungeonLayout.PROBABILITY);
        Dungeon dungeon = DungeonLayout.plan(chunkX, chunkZ, random, new Random(seed), seed);
        return new Plan(dungeon, build(dungeon, random, new PlanningCanvas(), options));
    }

    /** Builds a whole dungeon at once, the way the original does, and says how. */
    public static List<Piece> buildAll(long seed, int chunkX, int chunkZ, DungeonCanvas canvas, Options options) {
        Random random = new Random(seed);
        random.nextInt(DungeonLayout.PROBABILITY);
        Dungeon dungeon = DungeonLayout.plan(chunkX, chunkZ, random, new Random(seed), seed);
        return build(dungeon, random, canvas, options);
    }

    private static List<Piece> build(Dungeon dungeon, Random random, DungeonCanvas canvas, Options options) {
        boolean[] keys = new boolean[KEYS];
        Set<String> tags = new HashSet<>(MISSING_PORTALS);
        List<Piece> pieces = new ArrayList<>();
        byte[][] layout = dungeon.layout();

        for (int i = 1; i < layout.length - 1; i++) for (int j = 1; j < layout[i].length - 1; j++) if (layout[i][j] > 0) {
            long seed = random.nextLong();
            boolean[] keysBefore = keys.clone();
            Set<String> tagsBefore = Set.copyOf(tags);
            DungeonRoom room = new DungeonRoom(dungeon, i, j, seed, dungeon.chanceSeed(i, j), keys, tags, canvas, options, options.separatePillars());
            List<DungeonChunk> candidates = new ArrayList<>(room.connectionCount == 1 ? DEAD_ENDS : ROOMS);
            DungeonChunk chosen = null;
            while (chosen == null) {
                DungeonChunk candidate = candidates.remove(random.nextInt(candidates.size()));
                if (attempt(candidate, room)) chosen = candidate;
                else if (candidates.isEmpty() && attempt(EMPTY, room)) chosen = EMPTY;
            }
            pieces.add(new Piece(i, j, chosen, seed, keysBefore, tagsBefore, true));
        }

        for (int i = 1; i < layout.length - 1; i++) for (int j = 1; j < layout[i].length - 1; j++) if (layout[i][j] < 0) {
            long seed = random.nextLong();
            boolean[] keysBefore = keys.clone();
            Set<String> tagsBefore = Set.copyOf(tags);
            DungeonRoom room = new DungeonRoom(dungeon, i, j, seed, dungeon.chanceSeed(i, j), keys, tags, canvas, options, false);
            DungeonChunk kind = switch (layout[i][j]) {
                case DungeonLayout.ENTRANCE -> ENTRANCE;
                case DungeonLayout.BARRACKS -> BARRACKS;
                default -> room.connectionCount == 4 ? JUNCTION : room.connectionCount == 3 ? CROSSING : CORRIDOR;
            };
            attempt(kind, room);
            pieces.add(new Piece(i, j, kind, seed, keysBefore, tagsBefore, false));
        }
        return pieces;
    }

    /** The original's generator without a seed gets a new seed before every try, from the dungeon and the place. */
    private static boolean attempt(DungeonChunk kind, DungeonRoom room) {
        room.chance.setSeed(room.dungeon.chanceSeed(room.roomX, room.roomZ));
        return kind.generate(room);
    }

    /** Builds one chunk by itself, as it came when the whole dungeon was planned. */
    public static void place(Dungeon dungeon, Piece piece, DungeonCanvas canvas, Options options) {
        DungeonRoom room = new DungeonRoom(dungeon, piece.roomX(), piece.roomZ(), piece.seed(), dungeon.chanceSeed(piece.roomX(), piece.roomZ()),
                piece.keysBefore().clone(), new HashSet<>(piece.tagsBefore()), canvas, options, piece.isRoom() && options.separatePillars());
        piece.kind().generate(room);
    }

    /**
     * Stands in for the world while a dungeon is planned. It answers as if everything were solid rock, which only changes what is
     * built below and above, never what is decided.
     */
    private static final class PlanningCanvas implements DungeonCanvas {
        @Override public void set(int x, int y, int z, OldPlacement placement) {}
        @Override public boolean isOpaque(int x, int y, int z) {return true;}
        @Override public boolean isWeak(int x, int y, int z) {return false;}
        @Override public boolean isUnbreakable(int x, int y, int z) {return true;}
        @Override public boolean isLiquid(int x, int y, int z) {return false;}
        @Override public boolean canSeeSky(int x, int y, int z) {return false;}
        @Override public boolean isOpenOrWood(int x, int y, int z) {return true;}
        @Override public int bottom() {return 0;}
        @Override public int top() {return 256;}
    }
}
