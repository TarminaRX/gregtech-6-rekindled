package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** A room with nothing in it, and the walls, floor and doorways of every other room. */
class EmptyRoom extends Pillar {
    @Override
    public boolean generate(DungeonRoom room) {
        super.generate(room); // The Pillar is not important enough to fail the entire Room.
        
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y <= 7; y++) {
            if (x == 0 || x == 15 || z == 0 || z == 15 || y == 0 || y == 7) {
                if ((x == 3 || x == 6 || x == 9 || x == 12) && (z == 3 || z == 6 || z == 9 || z == 12)) {
                    if (y == 0) {
                        room.chiseled(x, y, z);
                    } else if (y == 7) {
                        room.lamp(x, y, z, +1);
                    } else {
                        room.bricks(x, y, z);
                    }
                } else {
                    if (y == 0) {
                        room.tiles(x, y, z);
                    } else if (y == 7) {
                        room.smalltiles(x, y, z);
                        room.tiles(x, y+1, z);
                    } else {
                        room.bricks(x, y, z);
                    }
                }
            } else {
                room.air(x, y, z);
            }
        }
        
        if (room.isLiquid(8, 9, 8) || room.canSeeSky(8, 9, 8)) {
            for (int x = 5; x <= 10; x++) for (int z = 5; z <= 10; z++) {
                if ((x == 5 || x == 10) && (z == 5 || z == 10)) {
                    room.chiseled (x, 7, z);
                    room.chiseled (x, 8, z);
                } else {
                    room.glassglow(x, 7, z);
                    room.glassglow(x, 8, z);
                }
            }
        }
        
        if (room.cell(1, 0) != 0) {
            room.chiseled(15, 0,  5);
            room.smooth  (15, 0,  6);
            room.smooth  (15, 0,  7);
            room.smooth  (15, 0,  8);
            room.smooth  (15, 0,  9);
            room.chiseled(15, 0, 10);
            room.smooth  (15, 1,  5);
            room.air     (15, 1,  6);
            room.air     (15, 1,  7);
            room.air     (15, 1,  8);
            room.air     (15, 1,  9);
            room.smooth  (15, 1, 10);
            room.smooth  (15, 2,  5);
            room.air     (15, 2,  6);
            room.air     (15, 2,  7);
            room.air     (15, 2,  8);
            room.air     (15, 2,  9);
            room.smooth  (15, 2, 10);
            room.smooth  (15, 3,  5);
            room.air     (15, 3,  6);
            room.air     (15, 3,  7);
            room.air     (15, 3,  8);
            room.air     (15, 3,  9);
            room.smooth  (15, 3, 10);
            room.chiseled(15, 4,  5);
            room.smooth  (15, 4,  6);
            room.smooth  (15, 4,  7);
            room.smooth  (15, 4,  8);
            room.smooth  (15, 4,  9);
            room.chiseled(15, 4, 10);
        }
        if (room.cell(-1, 0) != 0) {
            room.chiseled( 0, 0,  5);
            room.smooth  ( 0, 0,  6);
            room.smooth  ( 0, 0,  7);
            room.smooth  ( 0, 0,  8);
            room.smooth  ( 0, 0,  9);
            room.chiseled( 0, 0, 10);
            room.smooth  ( 0, 1,  5);
            room.air     ( 0, 1,  6);
            room.air     ( 0, 1,  7);
            room.air     ( 0, 1,  8);
            room.air     ( 0, 1,  9);
            room.smooth  ( 0, 1, 10);
            room.smooth  ( 0, 2,  5);
            room.air     ( 0, 2,  6);
            room.air     ( 0, 2,  7);
            room.air     ( 0, 2,  8);
            room.air     ( 0, 2,  9);
            room.smooth  ( 0, 2, 10);
            room.smooth  ( 0, 3,  5);
            room.air     ( 0, 3,  6);
            room.air     ( 0, 3,  7);
            room.air     ( 0, 3,  8);
            room.air     ( 0, 3,  9);
            room.smooth  ( 0, 3, 10);
            room.chiseled( 0, 4,  5);
            room.smooth  ( 0, 4,  6);
            room.smooth  ( 0, 4,  7);
            room.smooth  ( 0, 4,  8);
            room.smooth  ( 0, 4,  9);
            room.chiseled( 0, 4, 10);
        }
        if (room.cell(0, 1) != 0) {
            room.chiseled( 5, 0, 15);
            room.smooth  ( 6, 0, 15);
            room.smooth  ( 7, 0, 15);
            room.smooth  ( 8, 0, 15);
            room.smooth  ( 9, 0, 15);
            room.chiseled(10, 0, 15);
            room.smooth  ( 5, 1, 15);
            room.air     ( 6, 1, 15);
            room.air     ( 7, 1, 15);
            room.air     ( 8, 1, 15);
            room.air     ( 9, 1, 15);
            room.smooth  (10, 1, 15);
            room.smooth  ( 5, 2, 15);
            room.air     ( 6, 2, 15);
            room.air     ( 7, 2, 15);
            room.air     ( 8, 2, 15);
            room.air     ( 9, 2, 15);
            room.smooth  (10, 2, 15);
            room.smooth  ( 5, 3, 15);
            room.air     ( 6, 3, 15);
            room.air     ( 7, 3, 15);
            room.air     ( 8, 3, 15);
            room.air     ( 9, 3, 15);
            room.smooth  (10, 3, 15);
            room.chiseled( 5, 4, 15);
            room.smooth  ( 6, 4, 15);
            room.smooth  ( 7, 4, 15);
            room.smooth  ( 8, 4, 15);
            room.smooth  ( 9, 4, 15);
            room.chiseled(10, 4, 15);
        }
        if (room.cell(0, -1) != 0) {
            room.chiseled( 5, 0,  0);
            room.smooth  ( 6, 0,  0);
            room.smooth  ( 7, 0,  0);
            room.smooth  ( 8, 0,  0);
            room.smooth  ( 9, 0,  0);
            room.chiseled(10, 0,  0);
            room.smooth  ( 5, 1,  0);
            room.air     ( 6, 1,  0);
            room.air     ( 7, 1,  0);
            room.air     ( 8, 1,  0);
            room.air     ( 9, 1,  0);
            room.smooth  (10, 1,  0);
            room.smooth  ( 5, 2,  0);
            room.air     ( 6, 2,  0);
            room.air     ( 7, 2,  0);
            room.air     ( 8, 2,  0);
            room.air     ( 9, 2,  0);
            room.smooth  (10, 2,  0);
            room.smooth  ( 5, 3,  0);
            room.air     ( 6, 3,  0);
            room.air     ( 7, 3,  0);
            room.air     ( 8, 3,  0);
            room.air     ( 9, 3,  0);
            room.smooth  (10, 3,  0);
            room.chiseled( 5, 4,  0);
            room.smooth  ( 6, 4,  0);
            room.smooth  ( 7, 4,  0);
            room.smooth  ( 8, 4,  0);
            room.smooth  ( 9, 4,  0);
            room.chiseled(10, 4,  0);
        }
        return true;
    }
}
