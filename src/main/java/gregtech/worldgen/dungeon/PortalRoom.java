package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** A vault for a portal, with a raised floor and a path to it. */
class PortalRoom extends Vault {
    @Override
    public boolean generate(DungeonRoom room) {
        if (!super.generate(room)) return false;
        
        if (room.cell(1, 0) != 0) {
            for (int i = 0; i < 6; i++) for (int j = 0; j < 6; j++) if (i == 0 || j == 0 || i == 5 || j == 5) {
                if ((i == 0 || i == 5) && (j == 0 || j == 5)) {
                    room.lamp( 1+i, 1,  5+j, -1);
                } else {
                    room.colored( 1+i, 1,  5+j);
                }
            } else {
                room.smalltiles( 1+i, 1,  5+j);
            }
            
            room.tilesSlab( 1, 1,  4, 0);
            room.tilesSlab( 2, 1,  4, 0);
            room.tilesSlab( 3, 1,  4, 0);
            room.tilesSlab( 4, 1,  4, 0);
            room.tilesSlab( 5, 1,  4, 0);
            room.tilesSlab( 6, 1,  4, 0);
            room.tilesSlab( 7, 1,  4, 0);
            room.tilesSlab( 7, 1,  5, 0);
            room.tilesSlab( 7, 1,  6, 0);
            room.tilesSlab( 7, 1,  7, 0);
            room.tilesSlab( 7, 1,  8, 0);
            room.tilesSlab( 7, 1,  9, 0);
            room.tilesSlab( 7, 1, 10, 0);
            room.tilesSlab( 7, 1, 11, 0);
            room.tilesSlab( 6, 1, 11, 0);
            room.tilesSlab( 5, 1, 11, 0);
            room.tilesSlab( 4, 1, 11, 0);
            room.tilesSlab( 3, 1, 11, 0);
            room.tilesSlab( 2, 1, 11, 0);
            room.tilesSlab( 1, 1, 11, 0);
        }
        if (room.cell(-1, 0) != 0) {
            for (int i = 0; i < 6; i++) for (int j = 0; j < 6; j++) if (i == 0 || j == 0 || i == 5 || j == 5) {
                if ((i == 0 || i == 5) && (j == 0 || j == 5)) {
                    room.lamp( 9+i, 1,  5+j, -1);
                } else {
                    room.colored( 9+i, 1,  5+j);
                }
            } else {
                room.smalltiles( 9+i, 1,  5+j);
            }
            
            room.tilesSlab(14, 1,  4, 0);
            room.tilesSlab(13, 1,  4, 0);
            room.tilesSlab(12, 1,  4, 0);
            room.tilesSlab(11, 1,  4, 0);
            room.tilesSlab(10, 1,  4, 0);
            room.tilesSlab( 9, 1,  4, 0);
            room.tilesSlab( 8, 1,  4, 0);
            room.tilesSlab( 8, 1,  5, 0);
            room.tilesSlab( 8, 1,  6, 0);
            room.tilesSlab( 8, 1,  7, 0);
            room.tilesSlab( 8, 1,  8, 0);
            room.tilesSlab( 8, 1,  9, 0);
            room.tilesSlab( 8, 1, 10, 0);
            room.tilesSlab( 8, 1, 11, 0);
            room.tilesSlab( 9, 1, 11, 0);
            room.tilesSlab(10, 1, 11, 0);
            room.tilesSlab(11, 1, 11, 0);
            room.tilesSlab(12, 1, 11, 0);
            room.tilesSlab(13, 1, 11, 0);
            room.tilesSlab(14, 1, 11, 0);
        }
        if (room.cell(0, 1) != 0) {
            for (int i = 0; i < 6; i++) for (int j = 0; j < 6; j++) if (i == 0 || j == 0 || i == 5 || j == 5) {
                if ((i == 0 || i == 5) && (j == 0 || j == 5)) {
                    room.lamp( 5+i, 1,  1+j, -1);
                } else {
                    room.colored( 5+i, 1,  1+j);
                }
            } else {
                room.smalltiles( 5+i, 1,  1+j);
            }
            
            room.tilesSlab( 4, 1,  1, 0);
            room.tilesSlab( 4, 1,  2, 0);
            room.tilesSlab( 4, 1,  3, 0);
            room.tilesSlab( 4, 1,  4, 0);
            room.tilesSlab( 4, 1,  5, 0);
            room.tilesSlab( 4, 1,  6, 0);
            room.tilesSlab( 4, 1,  7, 0);
            room.tilesSlab( 5, 1,  7, 0);
            room.tilesSlab( 6, 1,  7, 0);
            room.tilesSlab( 7, 1,  7, 0);
            room.tilesSlab( 8, 1,  7, 0);
            room.tilesSlab( 9, 1,  7, 0);
            room.tilesSlab(10, 1,  7, 0);
            room.tilesSlab(11, 1,  7, 0);
            room.tilesSlab(11, 1,  6, 0);
            room.tilesSlab(11, 1,  5, 0);
            room.tilesSlab(11, 1,  4, 0);
            room.tilesSlab(11, 1,  3, 0);
            room.tilesSlab(11, 1,  2, 0);
            room.tilesSlab(11, 1,  1, 0);
        }
        if (room.cell(0, -1) != 0) {
            for (int i = 0; i < 6; i++) for (int j = 0; j < 6; j++) if (i == 0 || j == 0 || i == 5 || j == 5) {
                if ((i == 0 || i == 5) && (j == 0 || j == 5)) {
                    room.lamp( 5+i, 1,  9+j, -1);
                } else {
                    room.colored( 5+i, 1,  9+j);
                }
            } else {
                room.smalltiles( 5+i, 1,  9+j);
            }
            
            room.tilesSlab( 4, 1, 14, 0);
            room.tilesSlab( 4, 1, 13, 0);
            room.tilesSlab( 4, 1, 12, 0);
            room.tilesSlab( 4, 1, 11, 0);
            room.tilesSlab( 4, 1, 10, 0);
            room.tilesSlab( 4, 1,  9, 0);
            room.tilesSlab( 4, 1,  8, 0);
            room.tilesSlab( 5, 1,  8, 0);
            room.tilesSlab( 6, 1,  8, 0);
            room.tilesSlab( 7, 1,  8, 0);
            room.tilesSlab( 8, 1,  8, 0);
            room.tilesSlab( 9, 1,  8, 0);
            room.tilesSlab(10, 1,  8, 0);
            room.tilesSlab(11, 1,  8, 0);
            room.tilesSlab(11, 1,  9, 0);
            room.tilesSlab(11, 1, 10, 0);
            room.tilesSlab(11, 1, 11, 0);
            room.tilesSlab(11, 1, 12, 0);
            room.tilesSlab(11, 1, 13, 0);
            room.tilesSlab(11, 1, 14, 0);
        }
        return true;
    }
}
