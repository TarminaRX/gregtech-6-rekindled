package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;
import static gregtech.worldgen.dungeon.OldFluids.*;

/** The library without other mods, with a ZPM on display now and then. One per dungeon. */
class NormalLibrary extends Library {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.tags.contains(DungeonBuilder.LIBRARY_NORMAL) || !super.generate(room)) return false;
        room.tags.add(DungeonBuilder.LIBRARY_NORMAL);
        
        // A monolith of Hexorium from another mod would stand here now and then. The original still picks one.
        room.selectHexorium();
        
        boolean tDidntGenerateZPM = true;
        
        if (room.cell(1, 0) == 0) {
            room.set  (14, 1,  5, Originals.PLANKS2_SLAB, 0);
            room.shelf(14, 1,  6,  7839, SIDE_X_NEG, Loot.STRONGHOLD_LIBRARY);
            room.set  (14, 1,  7, Originals.PLANKS2_SLAB, 0);
            room.set  (14, 1,  8, Originals.PLANKS2_SLAB, 0);
            room.shelf(14, 1,  9,  7839, SIDE_X_NEG, Loot.STRONGHOLD_LIBRARY);
            room.set  (14, 1, 10, Originals.PLANKS2_SLAB, 0);
            
            if (room.next1in4()) room.coins(14, 2,  5);
            if (tDidntGenerateZPM && room.next(16)==0 && room.zpm(14, 2,  6)) tDidntGenerateZPM = false; else potOrMonolith(room, 14, 2,  6);
            room.cup(14, 2,  7+room.next(2), NIGHT_VISION);
            if (tDidntGenerateZPM && room.next(16)==0 && room.zpm(14, 2,  9)) tDidntGenerateZPM = false; else potOrMonolith(room, 14, 2,  9);
            if (room.next1in4()) room.coins(14, 2, 10);
        }
        if (room.cell(-1, 0) == 0) {
            room.set  ( 1, 1,  5, Originals.PLANKS2_SLAB, 0);
            room.shelf( 1, 1,  6,  7839, SIDE_X_POS, Loot.STRONGHOLD_LIBRARY);
            room.set  ( 1, 1,  7, Originals.PLANKS2_SLAB, 0);
            room.set  ( 1, 1,  8, Originals.PLANKS2_SLAB, 0);
            room.shelf( 1, 1,  9,  7839, SIDE_X_POS, Loot.STRONGHOLD_LIBRARY);
            room.set  ( 1, 1, 10, Originals.PLANKS2_SLAB, 0);
            
            if (room.next1in4()) room.coins( 1, 2,  5);
            if (tDidntGenerateZPM && room.next(16)==0 && room.zpm( 1, 2,  6)) tDidntGenerateZPM = false; else potOrMonolith(room,  1, 2,  6);
            room.cup( 1, 2,  7+room.next(2), NIGHT_VISION);
            if (tDidntGenerateZPM && room.next(16)==0 && room.zpm( 1, 2,  9)) tDidntGenerateZPM = false; else potOrMonolith(room,  1, 2,  9);
            if (room.next1in4()) room.coins( 1, 2, 10);
        }
        if (room.cell(0, 1) == 0) {
            room.set  ( 5, 1, 14, Originals.PLANKS2_SLAB, 0);
            room.shelf( 6, 1, 14,  7839, SIDE_Z_NEG, Loot.STRONGHOLD_LIBRARY);
            room.set  ( 7, 1, 14, Originals.PLANKS2_SLAB, 0);
            room.set  ( 8, 1, 14, Originals.PLANKS2_SLAB, 0);
            room.shelf( 9, 1, 14,  7839, SIDE_Z_NEG, Loot.STRONGHOLD_LIBRARY);
            room.set  (10, 1, 14, Originals.PLANKS2_SLAB, 0);
            
            if (room.next1in4()) room.coins( 5, 2, 14);
            if (tDidntGenerateZPM && room.next(16)==0 && room.zpm( 6, 2, 14)) tDidntGenerateZPM = false; else potOrMonolith(room,  6, 2, 14);
            room.cup( 7+room.next(2), 2, 14, NIGHT_VISION);
            if (tDidntGenerateZPM && room.next(16)==0 && room.zpm( 9, 2, 14)) tDidntGenerateZPM = false; else potOrMonolith(room,  9, 2, 14);
            if (room.next1in4()) room.coins(10, 2, 14);
        }
        if (room.cell(0, -1) == 0) {
            room.set  ( 5, 1,  1, Originals.PLANKS2_SLAB, 0);
            room.shelf( 6, 1,  1,  7839, SIDE_Z_POS, Loot.STRONGHOLD_LIBRARY);
            room.set  ( 7, 1,  1, Originals.PLANKS2_SLAB, 0);
            room.set  ( 8, 1,  1, Originals.PLANKS2_SLAB, 0);
            room.shelf( 9, 1,  1,  7839, SIDE_Z_POS, Loot.STRONGHOLD_LIBRARY);
            room.set  (10, 1,  1, Originals.PLANKS2_SLAB, 0);
            
            if (room.next1in4()) room.coins( 5, 2,  1);
            if (tDidntGenerateZPM && room.next(16)==0 && room.zpm( 6, 2,  1)) tDidntGenerateZPM = false; else potOrMonolith(room,  6, 2,  1);
            room.cup( 7+room.next(2), 2,  1, NIGHT_VISION);
            if (tDidntGenerateZPM && room.next(16)==0 && room.zpm( 9, 2,  1)) tDidntGenerateZPM = false; else potOrMonolith(room,  9, 2,  1);
            if (room.next1in4()) room.coins(10, 2,  1);
        }
        return true;
    }

    /** Where the original would put a monolith of Hexorium from another mod half of the time. It picks which one either way. */
    private static void potOrMonolith(DungeonRoom room, int x, int y, int z) {
        room.next1in2();
        room.next1in2();
        room.pot(x, y, z);
    }
}
