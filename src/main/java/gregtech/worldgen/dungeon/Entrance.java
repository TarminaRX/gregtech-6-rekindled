package gregtech.worldgen.dungeon;

/** The way in: a hall with a staircase up to the surface. */
class Entrance extends Pillar {
    @Override
    public boolean generate(DungeonRoom room) {
        super.generate(room); // The Pillar is not important enough to fail the entire Entrance.
        
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y <= 7; y++) {
            if (x == 0 || x == 15 || z == 0 || z == 15 || y == 0 || y == 7) {
                if ((x == 2 || x == 6 || x == 9 || x == 13) && (z == 2 || z == 6 || z == 9 || z == 13)) {
                    if (y == 0) {
                        room.chiseled(x, y, z);
                    } else if (y == 7) {
                        if (!((x == 6 || x == 9) && (z == 6 || z == 9))) {
                            room.lamp(x, y, z, +1);
                        } else {
                            room.bricks(x, y, z);
                            room.bricks(x, y+1, z);
                        }
                    } else {
                        room.bricks(x, y, z);
                    }
                } else {
                    if (y == 0) {
                        room.tiles(x, y, z);
                    } else if (y == 7) {
                        room.smalltiles(x, y, z);
                    } else {
                        room.bricks(x, y, z);
                    }
                }
            } else {
                room.air(x, y, z);
            }
        }
        
        // Up to where a whole 10 by 10 square is open, which is the surface.
        int height = 10+room.y;
        for (int endY = room.canvas.top()-32, open = 0; height < endY && open < 100; height++) {
            open = 0;
            for (int x = 3+room.x, endX = x + 10; x < endX; x++) for (int z = 3+room.z, endZ = z + 10; z < endZ; z++) {
                if (room.canvas.isOpenOrWood(x, height, z)) open++;
            }
        }
        height -= room.y;
        
        if ((height - 1) % 5 != 0) height += 5 - ((height - 1) % 5);
        
        for (int y = 7; y <= height; y++) for (int x = 3; x <= 12; x++) for (int z = 3; z <= 12; z++) {
            if (x >= 6 && x <= 9 && z >= 6 && z <= 9 && (x == 6 || z == 6 || x == 9 || z == 9)) {
                if (y % 4 == 0) {
                    room.colored(x, y, z);
                } else {
                    room.smooth(x, y, z);
                }
            } else if (x == 3 || z == 3 || x == 12 || z == 12) {
                if (y == height-1) {
                    room.tiles(x, y, z);
                } else {
                    room.bricks(x, y, z);
                }
            } else {
                room.air(x, y, z);
            }
        }
        
        for (int y = 1; y <= 6; y++) for (int x = 6; x <= 9; x++) for (int z = 6; z <= 9; z++) {
            if (x == 6 || z == 6 || x == 9 || z == 9) {
                if (y % 4 == 0) {
                    room.colored(x, y, z);
                } else {
                    room.smooth(x, y, z);
                }
            }
        }
        
        room.air(7, 1, 6);
        room.air(7, 1, 9);
        room.air(7, 2, 6);
        room.air(7, 2, 9);
        room.air(8, 1, 6);
        room.air(8, 1, 9);
        room.air(8, 2, 6);
        room.air(8, 2, 9);
        
        int stairsY = -5;
        
        while (stairsY + 10 < height) {
            stairsY += 5;
            
            room.smoothSlab(10, stairsY+ 1,  6, 0);
            room.smoothSlab(11, stairsY+ 1,  6, 0);
            room.smoothSlab(10, stairsY+ 1,  7, 1);
            room.smoothSlab(11, stairsY+ 1,  7, 1);
            room.smoothSlab(10, stairsY+ 2,  8, 0);
            room.smoothSlab(11, stairsY+ 2,  8, 0);
            room.smoothSlab(10, stairsY+ 2,  9, 1);
            room.smoothSlab(11, stairsY+ 2,  9, 1);
            
            room.smoothSlab(10, stairsY+ 3, 10, 0);
            room.smoothSlab(11, stairsY+ 3, 10, 0);
            room.smoothSlab(10, stairsY+ 3, 11, 0);
            room.smoothSlab(11, stairsY+ 3, 11, 0);
            
            room.smoothSlab( 9, stairsY+ 3, 10, 1);
            room.smoothSlab( 9, stairsY+ 3, 11, 1);
            room.smoothSlab( 8, stairsY+ 4, 10, 0);
            room.smoothSlab( 8, stairsY+ 4, 11, 0);
            room.smoothSlab( 7, stairsY+ 4, 10, 1);
            room.smoothSlab( 7, stairsY+ 4, 11, 1);
            room.smoothSlab( 6, stairsY+ 5, 10, 0);
            room.smoothSlab( 6, stairsY+ 5, 11, 0);
            
            room.smoothSlab( 5, stairsY+ 5, 10, 1);
            room.smoothSlab( 5, stairsY+ 5, 11, 1);
            room.smoothSlab( 4, stairsY+ 5, 10, 1);
            room.smoothSlab( 4, stairsY+ 5, 11, 1);
            
            
            
            room.smoothSlab( 4, stairsY+ 1,  9, 0);
            room.smoothSlab( 5, stairsY+ 1,  9, 0);
            room.smoothSlab( 4, stairsY+ 1,  8, 1);
            room.smoothSlab( 5, stairsY+ 1,  8, 1);
            room.smoothSlab( 4, stairsY+ 2,  7, 0);
            room.smoothSlab( 5, stairsY+ 2,  7, 0);
            room.smoothSlab( 4, stairsY+ 2,  6, 1);
            room.smoothSlab( 5, stairsY+ 2,  6, 1);
            
            room.smoothSlab( 4, stairsY+ 3,  5, 0);
            room.smoothSlab( 5, stairsY+ 3,  5, 0);
            room.smoothSlab( 4, stairsY+ 3,  4, 0);
            room.smoothSlab( 5, stairsY+ 3,  4, 0);
            
            room.smoothSlab( 6, stairsY+ 3,  4, 1);
            room.smoothSlab( 6, stairsY+ 3,  5, 1);
            room.smoothSlab( 7, stairsY+ 4,  4, 0);
            room.smoothSlab( 7, stairsY+ 4,  5, 0);
            room.smoothSlab( 8, stairsY+ 4,  4, 1);
            room.smoothSlab( 8, stairsY+ 4,  5, 1);
            room.smoothSlab( 9, stairsY+ 5,  4, 0);
            room.smoothSlab( 9, stairsY+ 5,  5, 0);
            
            room.smoothSlab(10, stairsY+ 5,  4, 1);
            room.smoothSlab(10, stairsY+ 5,  5, 1);
            room.smoothSlab(11, stairsY+ 5,  4, 1);
            room.smoothSlab(11, stairsY+ 5,  5, 1);
        }
        
        room.tilesSlab( 4, stairsY+ 5,  9, 1);
        room.tilesSlab( 5, stairsY+ 5,  9, 1);
        room.tilesSlab( 4, stairsY+ 5,  8, 1);
        room.tilesSlab( 5, stairsY+ 5,  8, 1);
        room.tilesSlab( 4, stairsY+ 5,  7, 1);
        room.tilesSlab( 5, stairsY+ 5,  7, 1);
        room.tilesSlab( 4, stairsY+ 5,  6, 1);
        room.tilesSlab( 5, stairsY+ 5,  6, 1);
        
        room.tilesSlab(10, stairsY+ 5,  9, 1);
        room.tilesSlab(11, stairsY+ 5,  9, 1);
        room.tilesSlab(10, stairsY+ 5,  8, 1);
        room.tilesSlab(11, stairsY+ 5,  8, 1);
        room.tilesSlab(10, stairsY+ 5,  7, 1);
        room.tilesSlab(11, stairsY+ 5,  7, 1);
        room.tilesSlab(10, stairsY+ 5,  6, 1);
        room.tilesSlab(11, stairsY+ 5,  6, 1);
        
        for (int y = Math.max(8, height-2); y <= height+2; y++) for (int x = 2; x <= 13; x++) for (int z = 2; z <= 13; z++) {
            if (x == 2 || z == 2 || x == 13 || z == 13) {
                if (y == height+1) {
                    room.colored(x, y, z);
                } else {
                    room.bricks(x, y, z);
                }
            } else {
                if (y >= height) room.air(x, y, z);
            }
        }
        
        if (room.cell(1, 0) != 0) {
            room.colored (15, 0,  5);
            room.colored (15, 0,  6);
            room.colored (15, 0,  7);
            room.colored (15, 0,  8);
            room.colored (15, 0,  9);
            room.colored (15, 0, 10);
            room.colored (15, 1,  5);
            room.air     (15, 1,  6);
            room.air     (15, 1,  7);
            room.air     (15, 1,  8);
            room.air     (15, 1,  9);
            room.colored (15, 1, 10);
            room.colored (15, 2,  5);
            room.air     (15, 2,  6);
            room.air     (15, 2,  7);
            room.air     (15, 2,  8);
            room.air     (15, 2,  9);
            room.colored (15, 2, 10);
            room.colored (15, 3,  5);
            room.air     (15, 3,  6);
            room.air     (15, 3,  7);
            room.air     (15, 3,  8);
            room.air     (15, 3,  9);
            room.colored (15, 3, 10);
            room.colored (15, 4,  5);
            room.colored (15, 4,  6);
            room.colored (15, 4,  7);
            room.colored (15, 4,  8);
            room.colored (15, 4,  9);
            room.colored (15, 4, 10);
        }
        if (room.cell(-1, 0) != 0) {
            room.colored ( 0, 0,  5);
            room.colored ( 0, 0,  6);
            room.colored ( 0, 0,  7);
            room.colored ( 0, 0,  8);
            room.colored ( 0, 0,  9);
            room.colored ( 0, 0, 10);
            room.colored ( 0, 1,  5);
            room.air     ( 0, 1,  6);
            room.air     ( 0, 1,  7);
            room.air     ( 0, 1,  8);
            room.air     ( 0, 1,  9);
            room.colored ( 0, 1, 10);
            room.colored ( 0, 2,  5);
            room.air     ( 0, 2,  6);
            room.air     ( 0, 2,  7);
            room.air     ( 0, 2,  8);
            room.air     ( 0, 2,  9);
            room.colored ( 0, 2, 10);
            room.colored ( 0, 3,  5);
            room.air     ( 0, 3,  6);
            room.air     ( 0, 3,  7);
            room.air     ( 0, 3,  8);
            room.air     ( 0, 3,  9);
            room.colored ( 0, 3, 10);
            room.colored ( 0, 4,  5);
            room.colored ( 0, 4,  6);
            room.colored ( 0, 4,  7);
            room.colored ( 0, 4,  8);
            room.colored ( 0, 4,  9);
            room.colored ( 0, 4, 10);
        }
        if (room.cell(0, 1) != 0) {
            room.colored ( 5, 0, 15);
            room.colored ( 6, 0, 15);
            room.colored ( 7, 0, 15);
            room.colored ( 8, 0, 15);
            room.colored ( 9, 0, 15);
            room.colored (10, 0, 15);
            room.colored ( 5, 1, 15);
            room.air     ( 6, 1, 15);
            room.air     ( 7, 1, 15);
            room.air     ( 8, 1, 15);
            room.air     ( 9, 1, 15);
            room.colored (10, 1, 15);
            room.colored ( 5, 2, 15);
            room.air     ( 6, 2, 15);
            room.air     ( 7, 2, 15);
            room.air     ( 8, 2, 15);
            room.air     ( 9, 2, 15);
            room.colored (10, 2, 15);
            room.colored ( 5, 3, 15);
            room.air     ( 6, 3, 15);
            room.air     ( 7, 3, 15);
            room.air     ( 8, 3, 15);
            room.air     ( 9, 3, 15);
            room.colored (10, 3, 15);
            room.colored ( 5, 4, 15);
            room.colored ( 6, 4, 15);
            room.colored ( 7, 4, 15);
            room.colored ( 8, 4, 15);
            room.colored ( 9, 4, 15);
            room.colored (10, 4, 15);
        }
        if (room.cell(0, -1) != 0) {
            room.colored ( 5, 0,  0);
            room.colored ( 6, 0,  0);
            room.colored ( 7, 0,  0);
            room.colored ( 8, 0,  0);
            room.colored ( 9, 0,  0);
            room.colored (10, 0,  0);
            room.colored ( 5, 1,  0);
            room.air     ( 6, 1,  0);
            room.air     ( 7, 1,  0);
            room.air     ( 8, 1,  0);
            room.air     ( 9, 1,  0);
            room.colored (10, 1,  0);
            room.colored ( 5, 2,  0);
            room.air     ( 6, 2,  0);
            room.air     ( 7, 2,  0);
            room.air     ( 8, 2,  0);
            room.air     ( 9, 2,  0);
            room.colored (10, 2,  0);
            room.colored ( 5, 3,  0);
            room.air     ( 6, 3,  0);
            room.air     ( 7, 3,  0);
            room.air     ( 8, 3,  0);
            room.air     ( 9, 3,  0);
            room.colored (10, 3,  0);
            room.colored ( 5, 4,  0);
            room.colored ( 6, 4,  0);
            room.colored ( 7, 4,  0);
            room.colored ( 8, 4,  0);
            room.colored ( 9, 4,  0);
            room.colored (10, 4,  0);
        }
        
        return true;
    }
}
