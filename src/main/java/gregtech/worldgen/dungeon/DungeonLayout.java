package gregtech.worldgen.dungeon;

import java.util.Random;

/**
 * Where the original's large dungeons may be, and how their chunks are laid out: the plan of {@code WorldgenDungeonGT} without
 * anything of Minecraft. The numbers are its defaults from {@code Loader_Worldgen}.
 *
 * <p>The cells of a layout are 0 for solid rock, 1 for a room, -1 for the barracks, -2 for the entrance and -128 for a corridor.
 */
public final class DungeonLayout {
    public static final int PROBABILITY = 100, MIN_SIZE = 3, MAX_SIZE = 7, MIN_Y = 20, MAX_Y = 20, ROOM_CHANCE = 6;
    /** Dungeons lie on a grid of this many chunks. */
    public static final int GRID = MAX_SIZE + 4;
    public static final byte ROCK = 0, ROOM = 1, BARRACKS = -1, ENTRANCE = -2, CORRIDOR = -128;
    private static final int IMPORTANT_ROOMS = 2, ROOM_KINDS = 1, MOST_TRIES = 10000;
    private static final int[][] SIDES = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    private DungeonLayout() {}

    /**
     * Whether a dungeon may start in this chunk: on the grid, and not too close to the origin. The original counts with the
     * absolute value, so the grid is mirrored at 0.
     */
    public static boolean isCandidate(int chunkX, int chunkZ) {
        int minX = chunkX << 4, minZ = chunkZ << 4;
        if (Math.abs(minZ) < 256 + MAX_SIZE * 16 && Math.abs(minX) < 256 + MAX_SIZE * 16) return false;
        return Math.abs(minX / 16) % GRID == GRID / 2 && Math.abs(minZ / 16) % GRID == GRID / 2;
    }

    /** The chunk of the grid in the cell of {@link #GRID} chunks that this one lies in. */
    public static int gridChunk(int chunkX) {
        int cell = Math.floorDiv(chunkX, GRID);
        return cell * GRID + (cell < 0 ? GRID - 1 - GRID / 2 : GRID / 2);
    }

    /**
     * Plans the dungeon of a chunk with the original's random numbers.
     *
     * @param random after the original has decided that there is a dungeon here. It is then ready for the rooms
     * @param chance stands in for the original's generator without a seed
     */
    public static Dungeon plan(int chunkX, int chunkZ, Random random, Random chance, long seed) {
        int y = MIN_Y + random.nextInt(Math.max(1, MAX_Y - MIN_Y));
        int color = random.nextInt(16);
        String primary = Originals.STONES.get(random.nextInt(Originals.STONES.size()));
        String secondary = Originals.STONES.get(random.nextInt(Originals.STONES.size()));
        int width = 2 + MIN_SIZE + random.nextInt(1 + MAX_SIZE - MIN_SIZE);
        int depth = 2 + MIN_SIZE + random.nextInt(1 + MAX_SIZE - MIN_SIZE);
        byte[][] layout = new byte[width][depth];

        // The original numbers keys after the clock. Here they come from the seed, but use up the same number.
        chance.nextInt(1000000);
        long[] keyNumbers = new long[5];
        keyNumbers[0] = 1 + ((seed * 0x9E3779B97F4A7C15L ^ seed >>> 31) >>> 3 | 1L << 40);
        for (int i = 1; i < keyNumbers.length; i++) keyNumbers[i] = keyNumbers[i - 1] - 1;
        OldStack[] keyItems = new OldStack[keyNumbers.length];
        for (int i = 0; i < keyNumbers.length; i++) {
            String[] item = Originals.KEYS.get(random.nextInt(Originals.KEYS.size())).split("/");
            keyItems[i] = OldStack.of(item[0], Integer.parseInt(item[1]), 1).asKey(i);
        }

        int originX = (chunkX << 4) - width / 2 * 16, originZ = (chunkZ << 4) - depth / 2 * 16;

        for (int k = -1, tries = 0; k >= -IMPORTANT_ROOMS && tries < MOST_TRIES; tries++) {
            int i = 1 + random.nextInt(width - 2);
            int j = 1 + random.nextInt(depth - 2);
            if (layout[i][j] == ROCK) layout[i][j] = (byte) k--;
        }
        int rooms = 0;
        while (rooms < 2) for (int i = 1; i < width - 1; i++) for (int j = 1; j < depth - 1; j++) {
            if (layout[i][j] == ROCK && random.nextInt(ROOM_CHANCE) == 0) {
                layout[i][j] = (byte) (1 + random.nextInt(ROOM_KINDS));
                rooms++;
            }
        }
        connectToMiddle(layout);
        String coin = new String[] {"Copper", "Copper", "Copper", "Silver", "Silver", "Gold", "Gold", "Platinum"}[chance.nextInt(8)];
        removeNeedlessCorridors(layout, false);
        removeNeedlessCorridors(layout, true);
        return new Dungeon(seed, layout, originX, y, originZ, color, primary, secondary, keyNumbers, keyItems, coin);
    }

    /** From every room straight along x to the middle, then along z. */
    private static void connectToMiddle(byte[][] layout) {
        for (int i = 1; i < layout.length - 1; i++) for (int j = 1; j < layout[i].length - 1; j++) if (layout[i][j] != ROCK) {
            int a = i, b = j;
            while (a != layout.length / 2) {
                a += a > layout.length / 2 ? -1 : 1;
                if (layout[a][b] == ROCK) layout[a][b] = CORRIDOR; else break;
            }
            while (b != layout[a].length / 2) {
                b += b > layout[a].length / 2 ? -1 : 1;
                if (layout[a][b] == ROCK) layout[a][b] = CORRIDOR; else break;
            }
        }
    }

    /** Corridors that lead nowhere or only cut a corner go away, again and again until none is left. */
    private static void removeNeedlessCorridors(byte[][] layout, boolean alsoCrowded) {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = 1; i < layout.length - 1; i++) for (int j = 1; j < layout[i].length - 1; j++) if (layout[i][j] == CORRIDOR) {
                if (open(layout, i + 1, j) && open(layout, i - 1, j) && !open(layout, i, j - 1) && !open(layout, i, j + 1)) continue;
                if (!open(layout, i + 1, j) && !open(layout, i - 1, j) && open(layout, i, j - 1) && open(layout, i, j + 1)) continue;

                int connections = 0;
                for (int[] side : SIDES) if (open(layout, i + side[0], j + side[1])) connections++;
                if (connections <= 1) {layout[i][j] = ROCK; changed = true; continue;}

                if (alsoCrowded) {
                    if (open(layout, i + 1, j + 1)) connections++;
                    if (open(layout, i + 1, j - 1)) connections++;
                    if (open(layout, i - 1, j + 1)) connections++;
                    if (open(layout, i - 1, j - 1)) connections++;
                    if (connections >= 7) {layout[i][j] = ROCK; changed = true; continue;}
                    if (connections == 5) {
                        if (!open(layout, i + 1, j - 1) && !open(layout, i + 1, j) && !open(layout, i + 1, j + 1)
                                || !open(layout, i - 1, j - 1) && !open(layout, i - 1, j) && !open(layout, i - 1, j + 1)
                                || !open(layout, i - 1, j + 1) && !open(layout, i, j + 1) && !open(layout, i + 1, j + 1)
                                || !open(layout, i - 1, j - 1) && !open(layout, i, j - 1) && !open(layout, i + 1, j - 1)) {
                            layout[i][j] = ROCK;
                            changed = true;
                            continue;
                        }
                    }
                }

                if (open(layout, i + 1, j) && open(layout, i + 1, j + 1) && open(layout, i, j + 1) && !open(layout, i - 1, j) && !open(layout, i, j - 1)
                        || open(layout, i + 1, j) && open(layout, i + 1, j - 1) && open(layout, i, j - 1) && !open(layout, i - 1, j) && !open(layout, i, j + 1)
                        || open(layout, i - 1, j) && open(layout, i - 1, j + 1) && open(layout, i, j + 1) && !open(layout, i + 1, j) && !open(layout, i, j - 1)
                        || open(layout, i - 1, j) && open(layout, i - 1, j - 1) && open(layout, i, j - 1) && !open(layout, i + 1, j) && !open(layout, i, j + 1)) {
                    layout[i][j] = ROCK;
                    changed = true;
                }
            }
        }
    }

    private static boolean open(byte[][] layout, int i, int j) {
        return layout[i][j] != ROCK;
    }

    /** How many of the four neighbours lead somewhere. */
    static int connections(byte[][] layout, int i, int j) {
        int connections = 0;
        for (int[] side : SIDES) if (open(layout, i + side[0], j + side[1])) connections++;
        return connections;
    }
}
