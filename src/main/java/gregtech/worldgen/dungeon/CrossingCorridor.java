package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;
import static gregtech.worldgen.dungeon.OldFluids.*;

/** Where three corridors meet. The fourth way may end in a chest with a crafting table, or behind a wall of cobblestone with a safe. */
@SuppressWarnings("fallthrough")
class CrossingCorridor extends Corridor {
    @Override
    public boolean generate(DungeonRoom room) {
        super.generate(room);
        
        String[] drinks = {null, null, null, null, null, PURPLE_DRINK, PURPLE_DRINK, PURPLE_DRINK, VODKA, MEAD, WHISKEY, WINE};
        
        if (room.cell(1, 0) == 0) {
            switch(room.next(4)) {
            case 0:
                // Loot Chest with Crafting Station at the unused end.
                for (int y =  0; y <= 4; y++) for (int z =  5; z <= 10; z++) room.smooth (11, y, z);
                for (int y =  1; y <= 3; y++) for (int z =  6; z <=  9; z++) room.air    (10, y, z);
                
                room.smooth   (10, 1,  6);
                room.set      (10, 1,  7, "minecraft:crafting_table", 0);
                room.set      (10, 1,  8, SIDE_UNKNOWN, (short)((room.next1in2()?508:8)+room.next(3)), OldTag.make(LOOT, Loot.STRONGHOLD_CORRIDOR, NBT_FACING, SIDE_X_NEG));
                room.smooth   (10, 1,  9);
                
                room.coins    (10, 2,  6);
                room.cup      (10, 2,  7, room.select(drinks));
                
                room.coins    (10, 2,  9);
                return true;
            case 1:
                // Breakable Wall more likely if Key #3 exists!
                if (!room.keys[2]) return true;
                // fall through
            case 2:
                // Breakable Wall with Safe #3 at the unused end.
                for (int y =  0; y <= 4; y++) for (int z =  5; z <= 10; z++) room.cobbles(13, y, z);
                for (int y =  0; y <= 4; y++) for (int z =  5; z <= 10; z++) room.cobbles(12, y, z);
                for (int y =  0; y <= 4; y++) for (int z =  5; z <= 10; z++) room.cobbles(11, y, z);
                for (int y =  1; y <= 3; y++) for (int z =  6; z <=  9; z++) room.cobbles(10, y, z);
                for (int y =  1; y <= 3; y++) for (int z =  6; z <=  9; z++) room.air    (11, y, z);
                for (int y =  1; y <= 2; y++) for (int z =  7; z <=  8; z++) room.air    (12, y, z);
                
                room.coins    (12, 1,  7);
                room.set      (12, 1,  8, SIDE_UNKNOWN,  3010, OldTag.make(LOOT, Loot.STRONGHOLD_CORRIDOR, NBT_FACING, SIDE_X_NEG, NBT_KEY, room.keys[2] ? room.keyNumber(2) : room.keyNumber(0)));
                
                room.coins    (12, 2,  8);
                
                return true;
            }
            // Default Corridor Crossing.
            return true;
        }
        
        
        if (room.cell(-1, 0) == 0) {
            switch(room.next(4)) {
            case 0:
                // Loot Chest with Crafting Station at the unused end.
                for (int y =  0; y <= 4; y++) for (int z =  5; z <= 10; z++) room.smooth ( 4, y, z);
                for (int y =  1; y <= 3; y++) for (int z =  6; z <=  9; z++) room.air    ( 5, y, z);
                
                room.smooth   ( 5, 1,  6);
                room.set      ( 5, 1,  7, SIDE_UNKNOWN, (short)((room.next1in2()?508:8)+room.next(3)), OldTag.make(LOOT, Loot.STRONGHOLD_CORRIDOR, NBT_FACING, SIDE_X_POS));
                room.set      ( 5, 1,  8, "minecraft:crafting_table", 0);
                room.smooth   ( 5, 1,  9);
                
                room.coins    ( 5, 2,  6);
                
                room.cup      ( 5, 2,  8, room.select(drinks));
                room.coins    ( 5, 2,  9);
                return true;
            case 1:
                // Breakable Wall more likely if Key #3 exists!
                if (!room.keys[2]) return true;
                // fall through
            case 2:
                // Breakable Wall with Safe #3 at the unused end.
                for (int y =  0; y <= 4; y++) for (int z =  5; z <= 10; z++) room.cobbles( 2, y, z);
                for (int y =  0; y <= 4; y++) for (int z =  5; z <= 10; z++) room.cobbles( 3, y, z);
                for (int y =  0; y <= 4; y++) for (int z =  5; z <= 10; z++) room.cobbles( 4, y, z);
                for (int y =  1; y <= 3; y++) for (int z =  6; z <=  9; z++) room.cobbles( 5, y, z);
                for (int y =  1; y <= 3; y++) for (int z =  6; z <=  9; z++) room.air    ( 4, y, z);
                for (int y =  1; y <= 2; y++) for (int z =  7; z <=  8; z++) room.air    ( 3, y, z);
                
                room.set      ( 3, 1,  7, SIDE_UNKNOWN,  3010, OldTag.make(LOOT, Loot.STRONGHOLD_CORRIDOR, NBT_FACING, SIDE_X_POS, NBT_KEY, room.keys[2] ? room.keyNumber(2) : room.keyNumber(1)));
                room.coins    ( 3, 1,  8);
                
                room.coins    ( 3, 2,  7);
                
                return true;
            }
            // Default Corridor Crossing.
            return true;
        }
        
        
        if (room.cell(0, 1) == 0) {
            switch(room.next(4)) {
            case 0:
                // Loot Chest with Crafting Station at the unused end.
                for (int y =  0; y <= 4; y++) for (int x =  5; x <= 10; x++) room.smooth (x, y, 11);
                for (int y =  1; y <= 3; y++) for (int x =  6; x <=  9; x++) room.air    (x, y, 10);
                
                room.smooth   ( 6, 1, 10);
                room.set      ( 7, 1, 10, "minecraft:crafting_table", 0);
                room.set      ( 8, 1, 10, SIDE_UNKNOWN, (short)((room.next1in2()?508:8)+room.next(3)), OldTag.make(LOOT, Loot.STRONGHOLD_CORRIDOR, NBT_FACING, SIDE_Z_NEG));
                room.smooth   ( 9, 1, 10);
                
                room.coins    ( 6, 2, 10);
                room.cup      ( 7, 2, 10, room.select(drinks));
                
                room.coins    ( 9, 2, 10);
                return true;
            case 1:
                // Breakable Wall more likely if Key #3 exists!
                if (!room.keys[2]) return true;
                // fall through
            case 2:
                // Breakable Wall with Safe #3 at the unused end.
                for (int y =  0; y <= 4; y++) for (int x =  5; x <= 10; x++) room.cobbles(x, y, 13);
                for (int y =  0; y <= 4; y++) for (int x =  5; x <= 10; x++) room.cobbles(x, y, 12);
                for (int y =  0; y <= 4; y++) for (int x =  5; x <= 10; x++) room.cobbles(x, y, 11);
                for (int y =  1; y <= 3; y++) for (int x =  6; x <=  9; x++) room.cobbles(x, y, 10);
                for (int y =  1; y <= 3; y++) for (int x =  6; x <=  9; x++) room.air    (x, y, 11);
                for (int y =  1; y <= 2; y++) for (int x =  7; x <=  8; x++) room.air    (x, y, 12);
                
                room.coins    ( 7, 1, 12);
                room.set      ( 8, 1, 12, SIDE_UNKNOWN,  3010, OldTag.make(LOOT, Loot.STRONGHOLD_CORRIDOR, NBT_FACING, SIDE_Z_NEG, NBT_KEY, room.keys[2] ? room.keyNumber(2) : room.keyNumber(3)));
                
                room.coins    ( 8, 2, 12);
                
                return true;
            }
            // Default Corridor Crossing.
            return true;
        }
        
        
        if (room.cell(0, -1) == 0) {
            switch(room.next(4)) {
            case 0:
                // Loot Chest with Crafting Station at the unused end.
                for (int y =  0; y <= 4; y++) for (int x =  5; x <= 10; x++) room.smooth (x, y,  4);
                for (int y =  1; y <= 3; y++) for (int x =  6; x <=  9; x++) room.air    (x, y,  5);
                
                room.smooth   ( 6, 1,  5);
                room.set      ( 7, 1,  5, SIDE_UNKNOWN, (short)((room.next1in2()?508:8)+room.next(3)), OldTag.make(LOOT, Loot.STRONGHOLD_CORRIDOR, NBT_FACING, SIDE_Z_POS));
                room.set      ( 8, 1,  5, "minecraft:crafting_table", 0);
                room.smooth   ( 9, 1,  5);
                
                room.coins    ( 6, 2,  5);
                
                room.cup      ( 8, 2,  5, room.select(drinks));
                room.coins    ( 9, 2,  5);
                return true;
            case 1:
                // Breakable Wall more likely if Key #3 exists!
                if (!room.keys[2]) return true;
                // fall through
            case 2:
                // Breakable Wall with Safe #3 at the unused end.
                for (int y =  0; y <= 4; y++) for (int x =  5; x <= 10; x++) room.cobbles(x, y,  2);
                for (int y =  0; y <= 4; y++) for (int x =  5; x <= 10; x++) room.cobbles(x, y,  3);
                for (int y =  0; y <= 4; y++) for (int x =  5; x <= 10; x++) room.cobbles(x, y,  4);
                for (int y =  1; y <= 3; y++) for (int x =  6; x <=  9; x++) room.cobbles(x, y,  5);
                for (int y =  1; y <= 3; y++) for (int x =  6; x <=  9; x++) room.air    (x, y,  4);
                for (int y =  1; y <= 2; y++) for (int x =  7; x <=  8; x++) room.air    (x, y,  3);
                
                room.set      ( 7, 1,  3, SIDE_UNKNOWN,  3010, OldTag.make(LOOT, Loot.STRONGHOLD_CORRIDOR, NBT_FACING, SIDE_Z_POS, NBT_KEY, room.keys[2] ? room.keyNumber(2) : room.keyNumber(4)));
                room.coins    ( 8, 1,  3);
                
                room.coins    ( 7, 2,  3);
                
                return true;
            }
            // Default Corridor Crossing.
            return true;
        }
        
        
        // Default Corridor Crossing.
        return true;
    }
}
