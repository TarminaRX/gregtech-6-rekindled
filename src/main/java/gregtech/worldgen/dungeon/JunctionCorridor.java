package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** A hall where four corridors meet. */
class JunctionCorridor extends Pillar {
    @Override
    public boolean generate(DungeonRoom room) {
        if ((room.cell(1, 0) != 0 || room.cell(-1, 0) != 0) && (room.cell(0, 1) != 0 || room.cell(0, -1) != 0)) {
            super.generate(room); // The Pillar is not important enough to fail the entire Corridor.
        }
        
        for (int x =  2; x <= 13; x++) for (int z =  2; z <= 13; z++) for (int y = 0; y <= 6; y++) {
            if (x == 2 || x == 13 || z == 2 || z == 13 || y == 0 || y == 6) {
                if ((x == 4 || x == 7 || x == 8 || x == 11) && (z == 4 || z == 7 || z == 8 || z == 11)) {
                    if (y == 0) {
                        room.chiseled(x, y, z);
                    } else if (y == 6) {
                        room.lamp(x, y, z, +1);
                    } else {
                        room.bricks(x, y, z);
                    }
                } else {
                    if (y == 0) {
                        room.tiles(x, y, z);
                    } else if (y == 6) {
                        room.smalltiles(x, y, z);
                    } else {
                        room.bricks(x, y, z);
                    }
                }
            } else {
                room.air(x, y, z);
            }
        }
        
        for (int x = 13; x <= 15; x++) for (int z =  5; z <= 10; z++) for (int y = 0; y <= 4; y++) {
            if (y == 0) {
                room.tiles(x, y, z);
            } else if (y == 4) {
                room.smalltiles(x, y, z);
            } else if (z == 5 || z == 10) {
                room.bricks(x, y, z);
            } else {
                room.air(x, y, z);
            }
        }
        for (int x =  0; x <=  2; x++) for (int z =  5; z <= 10; z++) for (int y = 0; y <= 4; y++) {
            if (y == 0) {
                room.tiles(x, y, z);
            } else if (y == 4) {
                room.smalltiles(x, y, z);
            } else if (z == 5 || z == 10) {
                room.bricks(x, y, z);
            } else {
                room.air(x, y, z);
            }
        }
        for (int x =  5; x <= 10; x++) for (int z = 13; z <= 15; z++) for (int y = 0; y <= 4; y++) {
            if (y == 0) {
                room.tiles(x, y, z);
            } else if (y == 4) {
                room.smalltiles(x, y, z);
            } else if (x == 5 || x == 10) {
                room.bricks(x, y, z);
            } else {
                room.air(x, y, z);
            }
        }
        for (int x =  5; x <= 10; x++) for (int z =  0; z <=  2; z++) for (int y = 0; y <= 4; y++) {
            if (y == 0) {
                room.tiles(x, y, z);
            } else if (y == 4) {
                room.smalltiles(x, y, z);
            } else if (x == 5 || x == 10) {
                room.bricks(x, y, z);
            } else {
                room.air(x, y, z);
            }
        }
        return true;
    }
}
