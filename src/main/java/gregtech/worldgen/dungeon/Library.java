package gregtech.worldgen.dungeon;

import java.util.List;

import static gregtech.worldgen.dungeon.DungeonRoom.*;
import static gregtech.worldgen.dungeon.OldFluids.*;

/** Shelves of books around the walls, a gallery of planks, and an enchanting table among other furniture. */
class Library extends EmptyRoom {
    @Override
    public boolean generate(DungeonRoom room) {
        if (!super.generate(room)) return false;
        room.tags.add(DungeonBuilder.LIBRARY);
        
        int plank = room.next(6), slab = plank + 8, shelf = 7000 + plank;
        
        String[] loots = Loot.ANY;
        
        for (int x = 2; x <= 13; x++) for (int z = 2; z <= 13; z++) {
            room.set(x, 1, z, "minecraft:carpet", room.dungeon.inverseColor());
        }
        
        for (int x = 1; x <= 14; x++) for (int z = 1; z <= 14; z++) {
            room.set(x, 7, z, "minecraft:planks", plank);
            room.set(x, 8, z, "minecraft:wooden_slab", plank);
            if (x == 1 || x == 14 || z == 1 || z == 14) {
                room.set(x, 6, z, "minecraft:planks", plank);
                room.set(x, 5, z, "minecraft:wooden_slab", slab);
            } else if ((x == 3 || x == 6 || x == 9 || x == 12) && (z == 3 || z == 6 || z == 9 || z == 12)) {
                room.lamp(x, 6, z, +1);
            } else {
                room.set(x, 6, z, "minecraft:wooden_slab", slab);
            }
        }
        
        room.set( 2, 3,  4, "minecraft:wooden_slab", slab);
        room.set( 2, 3,  3, "minecraft:wooden_slab", slab);
        room.set( 2, 3,  2, "minecraft:planks", plank);
        room.set( 3, 3,  2, "minecraft:wooden_slab", slab);
        room.set( 4, 3,  2, "minecraft:wooden_slab", slab);
        
        room.set(13, 3,  4, "minecraft:wooden_slab", slab);
        room.set(13, 3,  3, "minecraft:wooden_slab", slab);
        room.set(13, 3,  2, "minecraft:planks", plank);
        room.set(12, 3,  2, "minecraft:wooden_slab", slab);
        room.set(11, 3,  2, "minecraft:wooden_slab", slab);
        
        room.set( 2, 3, 11, "minecraft:wooden_slab", slab);
        room.set( 2, 3, 12, "minecraft:wooden_slab", slab);
        room.set( 2, 3, 13, "minecraft:planks", plank);
        room.set( 3, 3, 13, "minecraft:wooden_slab", slab);
        room.set( 4, 3, 13, "minecraft:wooden_slab", slab);
        
        room.set(13, 3, 11, "minecraft:wooden_slab", slab);
        room.set(13, 3, 12, "minecraft:wooden_slab", slab);
        room.set(13, 3, 13, "minecraft:planks", plank);
        room.set(12, 3, 13, "minecraft:wooden_slab", slab);
        room.set(11, 3, 13, "minecraft:wooden_slab", slab);
        
        for (int y = 1; y <= 5; y++) {
            room.set( 1, y,  1, "minecraft:planks", plank);
            room.set(14, y,  1, "minecraft:planks", plank);
            room.set( 1, y, 14, "minecraft:planks", plank);
            room.set(14, y, 14, "minecraft:planks", plank);
            
            if (y == 3) {
                room.set( 2, y,  1, "minecraft:planks", plank);
                room.set( 3, y,  1, "minecraft:planks", plank);
                room.set( 4, y,  1, "minecraft:planks", plank);
                room.set(11, y,  1, "minecraft:planks", plank);
                room.set(12, y,  1, "minecraft:planks", plank);
                room.set(13, y,  1, "minecraft:planks", plank);
                
                room.set(14, y,  2, "minecraft:planks", plank);
                room.set(14, y,  3, "minecraft:planks", plank);
                room.set(14, y,  4, "minecraft:planks", plank);
                room.set(14, y, 11, "minecraft:planks", plank);
                room.set(14, y, 12, "minecraft:planks", plank);
                room.set(14, y, 13, "minecraft:planks", plank);
                
                room.set( 2, y, 14, "minecraft:planks", plank);
                room.set( 3, y, 14, "minecraft:planks", plank);
                room.set( 4, y, 14, "minecraft:planks", plank);
                room.set(11, y, 14, "minecraft:planks", plank);
                room.set(12, y, 14, "minecraft:planks", plank);
                room.set(13, y, 14, "minecraft:planks", plank);
                
                room.set( 1, y,  2, "minecraft:planks", plank);
                room.set( 1, y,  3, "minecraft:planks", plank);
                room.set( 1, y,  4, "minecraft:planks", plank);
                room.set( 1, y, 11, "minecraft:planks", plank);
                room.set( 1, y, 12, "minecraft:planks", plank);
                room.set( 1, y, 13, "minecraft:planks", plank);
            } else {
                int shelvesBeforeKey = room.next(24), keyIndex = room.next(3)+room.next(3);
                List<Object> withKey = null;
                if (keyIndex < room.keys.length) {
                    room.keys[keyIndex] = true;
                    withKey = List.of(room.key(keyIndex).inSlot((short)room.next(14)));
                }
                
                room.shelf( 2, y,  1, shelf, SIDE_Z_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 3, y,  1, shelf, SIDE_Z_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 4, y,  1, shelf, SIDE_Z_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(11, y,  1, shelf, SIDE_Z_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(12, y,  1, shelf, SIDE_Z_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(13, y,  1, shelf, SIDE_Z_POS, loots, shelvesBeforeKey--==0?withKey:null);
                
                room.shelf(14, y,  2, shelf, SIDE_X_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(14, y,  3, shelf, SIDE_X_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(14, y,  4, shelf, SIDE_X_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(14, y, 11, shelf, SIDE_X_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(14, y, 12, shelf, SIDE_X_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(14, y, 13, shelf, SIDE_X_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                
                room.shelf( 2, y, 14, shelf, SIDE_Z_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 3, y, 14, shelf, SIDE_Z_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 4, y, 14, shelf, SIDE_Z_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(11, y, 14, shelf, SIDE_Z_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(12, y, 14, shelf, SIDE_Z_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf(13, y, 14, shelf, SIDE_Z_NEG, loots, shelvesBeforeKey--==0?withKey:null);
                
                room.shelf( 1, y,  2, shelf, SIDE_X_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 1, y,  3, shelf, SIDE_X_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 1, y,  4, shelf, SIDE_X_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 1, y, 11, shelf, SIDE_X_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 1, y, 12, shelf, SIDE_X_POS, loots, shelvesBeforeKey--==0?withKey:null);
                room.shelf( 1, y, 13, shelf, SIDE_X_POS, loots, shelvesBeforeKey--==0?withKey:null);
            }
        }
        
        // A monolith of Hexorium from another mod would stand here now and then. The original still picks one.
        room.selectHexorium();
        
        switch(room.next(4)) {
        case 0:
            room.set( 3, 1,  3, "minecraft:enchanting_table", 0);
            room.set( 3, 1, 12, "minecraft:crafting_table", 0);
            room.set(12, 1,  3, "minecraft:jukebox", 0);
            room.set(12, 1, 12, "minecraft:ender_chest", 0);
            room.next1in2();
            room.cupOrMonolith( 3, 2, 12, NIGHT_VISION);
            break;
        case 1:
            room.set( 3, 1,  3, "minecraft:ender_chest", 0);
            room.set( 3, 1, 12, "minecraft:enchanting_table", 0);
            room.set(12, 1,  3, "minecraft:crafting_table", 0);
            room.set(12, 1, 12, "minecraft:jukebox", 0);
            room.next1in2();
            room.cupOrMonolith(12, 2,  3, NIGHT_VISION);
            break;
        case 2:
            room.set( 3, 1,  3, "minecraft:jukebox", 0);
            room.set( 3, 1, 12, "minecraft:ender_chest", 0);
            room.set(12, 1,  3, "minecraft:enchanting_table", 0);
            room.set(12, 1, 12, "minecraft:crafting_table", 0);
            room.next1in2();
            room.cupOrMonolith(12, 2, 12, NIGHT_VISION);
            break;
        case 3:
            room.set( 3, 1,  3, "minecraft:crafting_table", 0);
            room.set( 3, 1, 12, "minecraft:jukebox", 0);
            room.set(12, 1,  3, "minecraft:ender_chest", 0);
            room.set(12, 1, 12, "minecraft:enchanting_table", 0);
            room.next1in2();
            room.cupOrMonolith( 3, 2,  3, NIGHT_VISION);
            break;
        }
        
        return true;
    }
}
