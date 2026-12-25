package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** A straight piece of corridor, or a bend. Bends stand on a pillar. */
class Corridor extends Pillar {
    @Override
    public boolean generate(DungeonRoom room) {
        if ((room.cell(1, 0) != 0 || room.cell(-1, 0) != 0) && (room.cell(0, 1) != 0 || room.cell(0, -1) != 0)) {
            super.generate(room); // The Pillar is not important enough to fail the entire Corridor.
        }
        
        for (int x =  5; x <= 10; x++) for (int z =  5; z <= 10; z++) for (int y = 0; y <= 4; y++) {
            if (y == 0) {
                room.tiles(x, y, z);
            } else if (x == 5 || x == 10 || z == 5 || z == 10) {
                room.bricks(x, y, z);
            } else {
                if (y == 4) {
                    if (room.isLiquid(x, y+1, z) || room.canSeeSky(x, y+1, z)) {
                        room.glassglow(x, y, z);
                    } else {
                        room.bricks(x, y, z);
                    }
                } else {
                    room.air(x, y, z);
                }
            }
        }
        
        if (room.next1in3()) switch(room.next(4)) {
        case  0:
            if (room.next1in2()) {room.set( 6, 1,  9, SIDE_UNKNOWN, 32110, null);
            if (room.next2in3())  room.set( 6, 2,  9, SIDE_UNKNOWN, 32110, null);}
            if (room.next1in2())  room.set( 7, 1,  9, SIDE_UNKNOWN, 32110, null);
            if (room.next1in2())  room.set( 6, 1,  8, SIDE_UNKNOWN, 32110, null);
            break;
        case  1:
            if (room.next1in2()) {room.set( 9, 1,  9, SIDE_UNKNOWN, 32110, null);
            if (room.next2in3())  room.set( 9, 2,  9, SIDE_UNKNOWN, 32110, null);}
            if (room.next1in2())  room.set( 8, 1,  9, SIDE_UNKNOWN, 32110, null);
            if (room.next1in2())  room.set( 9, 1,  8, SIDE_UNKNOWN, 32110, null);
            break;
        case  2:
            if (room.next1in2()) {room.set( 6, 1,  6, SIDE_UNKNOWN, 32110, null);
            if (room.next2in3())  room.set( 6, 2,  6, SIDE_UNKNOWN, 32110, null);}
            if (room.next1in2())  room.set( 7, 1,  6, SIDE_UNKNOWN, 32110, null);
            if (room.next1in2())  room.set( 6, 1,  7, SIDE_UNKNOWN, 32110, null);
            break;
        default:
            if (room.next1in2()) {room.set( 9, 1,  6, SIDE_UNKNOWN, 32110, null);
            if (room.next2in3())  room.set( 9, 2,  6, SIDE_UNKNOWN, 32110, null);}
            if (room.next1in2())  room.set( 8, 1,  6, SIDE_UNKNOWN, 32110, null);
            if (room.next1in2())  room.set( 9, 1,  7, SIDE_UNKNOWN, 32110, null);
            break;
        }
        
        if (room.isLiquid(7, 4, 7) || room.isLiquid(7, 4, 8)
         || room.isLiquid(8, 4, 7) || room.isLiquid(8, 4, 8)
         || room.canSeeSky(7, 4, 7) || room.canSeeSky(7, 4, 8)
         || room.canSeeSky(8, 4, 7) || room.canSeeSky(8, 4, 8)) {
            room.glassglow(7, 4, 7);
            room.glassglow(7, 4, 8);
            room.glassglow(8, 4, 7);
            room.glassglow(8, 4, 8);
        } else {
            room.redstoned(7, 4, 7);
            room.lamp     (7, 4, 8, 0);
            room.lamp     (8, 4, 7, 0);
            room.redstoned(8, 4, 8);
        }
        
        if (room.cell(1, 0) != 0) {
            for (int x = 10; x <= 15; x++) for (int z =  5; z <= 10; z++) for (int y = 0; y <= 4; y++) {
                if (y == 0) {
                    room.tiles(x, y, z);
                } else if (z == 5 || z == 10) {
                    room.bricks(x, y, z);
                } else {
                    if (y == 4) {
                        if (room.isLiquid(x, y+1, z) || room.canSeeSky(x, y+1, z)) {
                            room.glassglow(x, y, z);
                        } else {
                            room.bricks(x, y, z);
                        }
                    } else {
                        room.air(x, y, z);
                    }
                }
            }
            room.redstoned(13, 4, 6);
            room.lamp     (13, 4, 7, 0);
            room.lamp     (13, 4, 8, 0);
            room.redstoned(13, 4, 9);
        }
        if (room.cell(-1, 0) != 0) {
            for (int x =  0; x <=  5; x++) for (int z =  5; z <= 10; z++) for (int y = 0; y <= 4; y++) {
                if (y == 0) {
                    room.tiles(x, y, z);
                } else if (z == 5 || z == 10) {
                    room.bricks(x, y, z);
                } else {
                    if (y == 4) {
                        if (room.isLiquid(x, y+1, z) || room.canSeeSky(x, y+1, z)) {
                            room.glassglow(x, y, z);
                        } else {
                            room.bricks(x, y, z);
                        }
                    } else {
                        room.air(x, y, z);
                    }
                }
            }
            room.redstoned(2, 4, 6);
            room.lamp     (2, 4, 7, 0);
            room.lamp     (2, 4, 8, 0);
            room.redstoned(2, 4, 9);
        }
        if (room.cell(0, 1) != 0) {
            for (int x =  5; x <= 10; x++) for (int z = 10; z <= 15; z++) for (int y = 0; y <= 4; y++) {
                if (y == 0) {
                    room.tiles(x, y, z);
                } else if (x == 5 || x == 10) {
                    room.bricks(x, y, z);
                } else {
                    if (y == 4) {
                        if (room.isLiquid(x, y+1, z) || room.canSeeSky(x, y+1, z)) {
                            room.glassglow(x, y, z);
                        } else {
                            room.bricks(x, y, z);
                        }
                    } else {
                        room.air(x, y, z);
                    }
                }
            }
            room.redstoned(6, 4, 13);
            room.lamp     (7, 4, 13, 0);
            room.lamp     (8, 4, 13, 0);
            room.redstoned(9, 4, 13);
        }
        if (room.cell(0, -1) != 0) {
            for (int x =  5; x <= 10; x++) for (int z =  0; z <=  5; z++) for (int y = 0; y <= 4; y++) {
                if (y == 0) {
                    room.tiles(x, y, z);
                } else if (x == 5 || x == 10) {
                    room.bricks(x, y, z);
                } else {
                    if (y == 4) {
                        if (room.isLiquid(x, y+1, z) || room.canSeeSky(x, y+1, z)) {
                            room.glassglow(x, y, z);
                        } else {
                            room.bricks(x, y, z);
                        }
                    } else {
                        room.air(x, y, z);
                    }
                }
            }
            room.redstoned(6, 4, 2);
            room.lamp     (7, 4, 2, 0);
            room.lamp     (8, 4, 2, 0);
            room.redstoned(9, 4, 2);
        }
        return true;
    }
}
