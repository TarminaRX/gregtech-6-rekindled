package gregtech.worldgen.dungeon;

import java.util.List;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** Fields of crops under lamps, glowtus on water, melons and pumpkins, and plants in pots along the walls. One per dungeon. */
class CropFarm extends EmptyRoom {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.tags.contains(DungeonBuilder.FARM_CROP) || !super.generate(room)) return false;
        room.tags.add(DungeonBuilder.FARM_CROP);
        
        for (int coord = 1; coord <= 14; coord++) if (coord <= 4 || coord >= 11) {
            room.smoothSlab(coord,  1,      5, SIDE_Z_NEG);
            room.smoothSlab(coord,  1,     10, SIDE_Z_POS);
            room.smoothSlab(     5,  1, coord, SIDE_X_NEG);
            room.smoothSlab(    10,  1, coord, SIDE_X_POS);
            
            room.smoothSlab(coord,  5,      5, SIDE_Z_NEG);
            room.smoothSlab(coord,  5,     10, SIDE_Z_POS);
            room.smoothSlab(     5,  5, coord, SIDE_X_NEG);
            room.smoothSlab(    10,  5, coord, SIDE_X_POS);
            
            room.smoothSlab(coord,  6,      5, SIDE_Z_NEG);
            room.smoothSlab(coord,  6,     10, SIDE_Z_POS);
            room.smoothSlab(     5,  6, coord, SIDE_X_NEG);
            room.smoothSlab(    10,  6, coord, SIDE_X_POS);
        }
        
        // Crops of other mods would be here as well. Beetroots came from one, and are in the game today.
        List<String> tCrops = room.newerBlocks ? List.of("minecraft:carrots", "minecraft:potatoes", "minecraft:wheat", "minecraft:beetroots")
                : List.of("minecraft:carrots", "minecraft:potatoes", "minecraft:wheat");
        
        for (int x = 1; x <= 14; x++) for (int z = 1; z <= 14; z++) if ((x <= 4 || x >= 11) && (z <= 4 || z >= 11)) {
            room.lamp(x, 5, z, +1);
            
            if (x >= 4 && x <= 11 && z >= 4 && z <= 11) {
                room.set(x, 1, z, "minecraft:water", 0);
                room.set(x, 2, z, Originals.GLOWTUS, room.nextMetaA());
            } else {
                room.set(x, 1, z, "minecraft:farmland", 15);
                if (x >= 8 && z >= 8) {
                    if (isEven(x, 2, z)) {
                        room.set(x, 2, z, "minecraft:melon_stem", room.next(8), "minecraft:pumpkin_stem", room.next(8));
                    } else {
                        room.set(x, 2, z, "minecraft:melon_block", 0, "minecraft:pumpkin", 0);
                    }
                } else {
                    room.set(x, 2, z, tCrops.get(room.next(tCrops.size())), room.next(8));
                }
            }
        }
        
        room.set( 5,  1,  5, 32065); room.set( 5,  2,  5, "minecraft:reeds", 0); room.set( 5,  3,  5, "minecraft:reeds", 0); room.set( 5,  4,  5, "minecraft:reeds", 0);
        room.set( 5,  1, 10, 32065); room.set( 5,  2, 10, "minecraft:cactus", 0); room.set( 5,  3, 10, "minecraft:cactus", 0); room.set( 5,  4, 10, "minecraft:cactus", 0);
        room.set(10,  1,  5, 32065); room.set(10,  2,  5, "minecraft:cactus", 0); room.set(10,  3,  5, "minecraft:cactus", 0); room.set(10,  4,  5, "minecraft:cactus", 0);
        room.set(10,  1, 10, 32065); room.set(10,  2, 10, "minecraft:reeds", 0); room.set(10,  3, 10, "minecraft:reeds", 0); room.set(10,  4, 10, "minecraft:reeds", 0);
        
        
        if (room.cell(1, 0) == 0) {
            room.smoothSlab(14,  3,  5, SIDE_Z_POS);
            room.set   (14,  3,  6, "minecraft:log", 11); room.set(13,  3,  6, "minecraft:cocoa", 3+room.next(3)*4);
            room.set   (14,  3,  7, "minecraft:log", 11); room.set(13,  3,  7, "minecraft:cocoa", 3+room.next(3)*4);
            room.set   (14,  3,  8, "minecraft:log", 11); room.set(13,  3,  8, "minecraft:cocoa", 3+room.next(3)*4);
            room.set   (14,  3,  9, "minecraft:log", 11); room.set(13,  3,  9, "minecraft:cocoa", 3+room.next(3)*4);
            room.smoothSlab(14,  3, 10, SIDE_Z_NEG);
            
            room.set   (14,  1,  6, 32065); room.set(14,  2,  6, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   (14,  1,  7, 32065); room.set(14,  2,  7, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   (14,  1,  8, 32065); room.set(14,  2,  8, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   (14,  1,  9, 32065); room.set(14,  2,  9, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            
            room.set   (14,  4,  6, 32065); room.flower(14,  5,  6);
            room.set   (14,  4,  7, 32065); room.set   (14,  5,  7, "minecraft:double_plant", 1); room.set(14,  6,  7, "minecraft:double_plant", 9);
            room.set   (14,  4,  8, 32065); room.flower(14,  5,  8);
            room.set   (14,  4,  9, 32065); room.flower(14,  5,  9);
        }
        
        if (room.cell(-1, 0) == 0) {
            room.smoothSlab( 1,  3,  5, SIDE_Z_POS);
            room.set   ( 1,  3,  6, "minecraft:log", 11); room.set( 2,  3,  6, "minecraft:cocoa", 1+room.next(3)*4);
            room.set   ( 1,  3,  7, "minecraft:log", 11); room.set( 2,  3,  7, "minecraft:cocoa", 1+room.next(3)*4);
            room.set   ( 1,  3,  8, "minecraft:log", 11); room.set( 2,  3,  8, "minecraft:cocoa", 1+room.next(3)*4);
            room.set   ( 1,  3,  9, "minecraft:log", 11); room.set( 2,  3,  9, "minecraft:cocoa", 1+room.next(3)*4);
            room.smoothSlab( 1,  3, 10, SIDE_Z_NEG);
            
            room.set   ( 1,  1,  6, 32065); room.set( 1,  2,  6, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 1,  1,  7, 32065); room.set( 1,  2,  7, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 1,  1,  8, 32065); room.set( 1,  2,  8, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 1,  1,  9, 32065); room.set( 1,  2,  9, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            
            room.set   ( 1,  4,  6, 32065); room.flower( 1,  5,  6);
            room.set   ( 1,  4,  7, 32065); room.flower( 1,  5,  7);
            room.set   ( 1,  4,  8, 32065); room.set   ( 1,  5,  8, "minecraft:double_plant", 0); room.set( 1,  6,  8, "minecraft:double_plant", 9);
            room.set   ( 1,  4,  9, 32065); room.flower( 1,  5,  9);
        }
        
        if (room.cell(0, 1) == 0) {
            room.smoothSlab( 5,  3, 14, SIDE_X_POS);
            room.set   ( 6,  3, 14, "minecraft:log",  7); room.set( 6,  3, 13, "minecraft:cocoa", 0+room.next(3)*4);
            room.set   ( 7,  3, 14, "minecraft:log",  7); room.set( 7,  3, 13, "minecraft:cocoa", 0+room.next(3)*4);
            room.set   ( 8,  3, 14, "minecraft:log",  7); room.set( 8,  3, 13, "minecraft:cocoa", 0+room.next(3)*4);
            room.set   ( 9,  3, 14, "minecraft:log",  7); room.set( 9,  3, 13, "minecraft:cocoa", 0+room.next(3)*4);
            room.smoothSlab(10,  3, 14, SIDE_X_NEG);
            
            room.set   ( 6,  1, 14, 32065); room.set( 6,  2, 14, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 7,  1, 14, 32065); room.set( 7,  2, 14, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 8,  1, 14, 32065); room.set( 8,  2, 14, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 9,  1, 14, 32065); room.set( 9,  2, 14, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            
            room.set   ( 6,  4, 14, 32065); room.flower( 6,  5, 14);
            room.set   ( 7,  4, 14, 32065); room.set   ( 7,  5, 14, "minecraft:double_plant", 4); room.set( 7,  6, 14, "minecraft:double_plant", 9);
            room.set   ( 8,  4, 14, 32065); room.flower( 8,  5, 14);
            room.set   ( 9,  4, 14, 32065); room.flower( 9,  5, 14);
        }
        
        if (room.cell(0, -1) == 0) {
            room.smoothSlab( 5,  3,  1, SIDE_X_POS);
            room.set   ( 6,  3,  1, "minecraft:log",  7); room.set( 6,  3,  2, "minecraft:cocoa", 2+room.next(3)*4);
            room.set   ( 7,  3,  1, "minecraft:log",  7); room.set( 7,  3,  2, "minecraft:cocoa", 2+room.next(3)*4);
            room.set   ( 8,  3,  1, "minecraft:log",  7); room.set( 8,  3,  2, "minecraft:cocoa", 2+room.next(3)*4);
            room.set   ( 9,  3,  1, "minecraft:log",  7); room.set( 9,  3,  2, "minecraft:cocoa", 2+room.next(3)*4);
            room.smoothSlab(10,  3,  1, SIDE_X_NEG);
            
            room.set   ( 6,  1,  1, 32065); room.set( 6,  2,  1, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 7,  1,  1, 32065); room.set( 7,  2,  1, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 8,  1,  1, 32065); room.set( 8,  2,  1, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            room.set   ( 9,  1,  1, 32065); room.set( 9,  2,  1, Originals.SAPLINGS_AB, room.next(Originals.SAPLINGS_AB_KINDS), Originals.SAPLINGS_CD, room.next(Originals.SAPLINGS_CD_KINDS), "minecraft:sapling", room.next(6));
            
            room.set   ( 6,  4,  1, 32065); room.flower( 6,  5,  1);
            room.set   ( 7,  4,  1, 32065); room.flower( 7,  5,  1);
            room.set   ( 8,  4,  1, 32065); room.set   ( 8,  5,  1, "minecraft:double_plant", 5); room.set( 8,  6,  1, "minecraft:double_plant", 9);
            room.set   ( 9,  4,  1, 32065); room.flower( 9,  5,  1);
        }
        
        return true;
    }

    /** The original's {@code WD.even}: whether an even number of the coordinates are even. */
    private static boolean isEven(int... coordinates) {
        int even = 0;
        for (int coordinate : coordinates) if (coordinate % 2 == 0) even++;
        return even % 2 == 0;
    }
}
