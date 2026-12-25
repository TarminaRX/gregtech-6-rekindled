package gregtech.worldgen.dungeon;

/** Puts an ore into the bedrock below a room, with what leads to it, like the original's {@code WorldgenOresBedrock.generateVein}. */
public interface BedrockVein {
    /** @return false if there is no bedrock */
    boolean generate(DungeonRoom room, String material);

    /**
     * Draws the numbers that the original draws, in a world whose bottom was y 0 and whose water was at 62, and builds nothing. For
     * comparing rooms with the original's own.
     */
    BedrockVein ORIGINAL_NUMBERS = (room, material) -> {
        java.util.Random random = room.random;
        if (!room.canvas.isUnbreakable(room.x + 8, room.canvas.bottom(), room.z + 8)) return false;
        for (int i = 0; i < 36; i++) random.nextInt(6);
        random.nextInt(4);
        random.nextInt(4);
        int[] from = {5, 4, 2, 1, 0, 2, 5}, to = {11, 12, 14, 15, 16, 14, 11};
        for (int y = 1; y < from.length; y++) for (int x = from[y]; x < to[y]; x++) for (int z = from[y]; z < to[y]; z++) random.nextInt(6);
        for (int trails = 5 + random.nextInt(3); trails-- > 0; ) {
            int x = 5 + random.nextInt(6), z = 5 + random.nextInt(6);
            for (int y = from.length; y < 62; y++) {
                switch (random.nextInt(7)) {
                    case 0 -> x++;
                    case 1 -> x--;
                    case 2 -> z++;
                    case 3 -> z--;
                    default -> {}
                }
                if (x <= 0 || x >= 15 || z <= 0 || z >= 15) break;
                random.nextInt(3);
            }
        }
        return true;
    };
}
