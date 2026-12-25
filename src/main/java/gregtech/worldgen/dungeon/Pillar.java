package gregtech.worldgen.dungeon;

import java.util.Random;

/**
 * Holds up the middle of a chunk where there is no ground below it, down to the first solid block, and stands on a broader
 * foot there. Rooms give it numbers of its own, see {@link DungeonRoom#pillarRandom}.
 */
class Pillar implements DungeonChunk {
    @Override
    public boolean generate(DungeonRoom room) {
        DungeonCanvas canvas = room.canvas;
        Random random = room.pillarRandom;
        boolean isOpen = true;
        for (int x = 6; x <= 9 && isOpen; x++) for (int z = 6; z <= 9 && isOpen; z++) {
            if (canvas.isOpaque(room.x + x, room.y - 1, room.z + z)) isOpen = false;
        }

        if (isOpen) for (int x = 5; x <= 10; x++) for (int z = 5; z <= 10; z++) {
            room.smooth(x, -1, z);
            bricks(room, random, x, -2, z);
        }

        for (int y = -3; room.y + y >= canvas.bottom() + 2 && isOpen; y--) {
            isOpen = false;
            for (int x = 6; x <= 9 && !isOpen; x++) for (int z = 6; z <= 9 && !isOpen; z++) {
                if (canvas.isWeak(room.x + x, room.y + y, room.z + z)) isOpen = true;
            }
            if (isOpen) {
                for (int x = 6; x <= 9; x++) for (int z = 6; z <= 9; z++) bricks(room, random, x, y, z);
            } else {
                for (int x = 5; x <= 10; x++) for (int z = 5; z <= 10; z++) {
                    room.smooth(x, y + 1, z);
                    bricks(room, random, x, y, z);
                    bricks(room, random, x, y - 1, z);
                    // The original compares the height above the floor with 2 here, where it means the height of the world.
                    if (y > 2 || !canvas.isUnbreakable(room.x + x, canvas.bottom(), room.z + z)) room.smooth(x, y - 2, z);
                }
            }
        }
        return true;
    }

    private static void bricks(DungeonRoom room, Random random, int x, int y, int z) {
        room.stone(x, y, z, DungeonRoom.BRICKS + random.nextInt(3));
    }
}
