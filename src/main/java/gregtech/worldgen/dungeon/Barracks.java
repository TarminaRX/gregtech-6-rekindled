package gregtech.worldgen.dungeon;

import java.util.ArrayList;
import java.util.List;

import static gregtech.worldgen.dungeon.DungeonRoom.*;
import static gregtech.worldgen.dungeon.OldFluids.*;

/** Beds for the guards, with the safes and shelves that hold the keys to the dungeon's other safes. */
class Barracks extends EmptyRoom {
    @Override
    public boolean generate(DungeonRoom room) {
        if (!super.generate(room)) return false;
        
        for (int x = 1; x <= 14; x++) for (int z = 1; z <= 14; z++) if ((x <= 4 || x >= 11) && (z <= 4 || z >= 11)) {
            room.set(x, 1, z, "minecraft:carpet", room.dungeon.inverseColor());
        }
        for (int y = 1; y <=  6; y++) {
            for (int coord = 1; coord <= 14; coord++) if (coord <= 3 || coord >= 12) {
                room.bricksSlab(coord, y,  5, SIDE_Z_NEG);
                room.bricksSlab(coord, y, 10, SIDE_Z_POS);
                room.bricksSlab( 5, y, coord, SIDE_X_NEG);
                room.bricksSlab(10, y, coord, SIDE_X_POS);
            }
            
            room.smooth( 4, y,  5);
            room.smooth( 5, y,  4);
            room.smooth( 5, y,  5);
            room.smooth( 4, y, 10);
            room.smooth( 5, y, 10);
            room.smooth( 5, y, 11);
            room.smooth(10, y,  4);
            room.smooth(10, y,  5);
            room.smooth(11, y,  5);
            room.smooth(10, y, 10);
            room.smooth(10, y, 11);
            room.smooth(11, y, 10);
        }
        
        room.set( 3, 1,  5, "minecraft:iron_door", 1);
        room.set( 3, 2,  5, "minecraft:iron_door", 8);
        room.set(12, 1,  5, "minecraft:iron_door", 1);
        room.set(12, 2,  5, "minecraft:iron_door", 9);
        room.set( 3, 1, 10, "minecraft:iron_door", 3);
        room.set( 3, 2, 10, "minecraft:iron_door", 9);
        room.set(12, 1, 10, "minecraft:iron_door", 3);
        room.set(12, 2, 10, "minecraft:iron_door", 8);
        room.set( 4, 2,  6, "minecraft:stone_button", 3);
        room.set(11, 2,  6, "minecraft:stone_button", 3);
        room.set( 4, 2,  9, "minecraft:stone_button", 4);
        room.set(11, 2,  9, "minecraft:stone_button", 4);
        room.set( 3, 1,  4, "minecraft:stone_pressure_plate", 0);
        room.set(12, 1,  4, "minecraft:stone_pressure_plate", 0);
        room.set( 3, 1, 11, "minecraft:stone_pressure_plate", 0);
        room.set(12, 1, 11, "minecraft:stone_pressure_plate", 0);
        room.set( 1, 1,  1, "minecraft:bed",10);
        room.set( 1, 1,  2, "minecraft:bed", 2);
        room.set( 1, 1, 13, "minecraft:bed", 0);
        room.set( 1, 1, 14, "minecraft:bed", 8);
        room.set(14, 1,  1, "minecraft:bed",10);
        room.set(14, 1,  2, "minecraft:bed", 2);
        room.set(14, 1, 13, "minecraft:bed", 0);
        room.set(14, 1, 14, "minecraft:bed", 8);
        room.set( 1, 1,  4, "minecraft:crafting_table", 0);
        room.set( 1, 1, 11, "minecraft:crafting_table", 0);
        room.set(14, 1,  4, "minecraft:crafting_table", 0);
        room.set(14, 1, 11, "minecraft:crafting_table", 0);
        
        String[] drinks = {null, null, null, null, null, PURPLE_DRINK, GRENADE_JUICE, VODKA, LENINADE, MEAD, BAWLS, WHISKEY, WINE};

        // A monolith of Hexorium from another mod would stand here now and then. The original still picks one.
        room.selectHexorium();

        room.cupOrMonolith( 1, 2,  4, room.select(drinks));
        room.cupOrMonolith( 1, 2, 11, room.select(drinks));
        room.cupOrMonolith(14, 2,  4, room.select(drinks));
        // Enough rocks of sky stone for four blocks, which another mod's machines need to start.
        room.set(14, 2, 11, SIDE_UNKNOWN, 32074, OldTag.make(NBT_VALUE, OldStack.material("rockGt", "SkyStone", 16 + room.next(49))));

        keyShelf(room, 0, 4, 1, 3, 1, SIDE_Z_POS, 0);
        keyShelf(room, 1, 4, 14, 3, 14, SIDE_Z_NEG, 15);
        keyShelf(room, 3, 11, 1, 12, 1, SIDE_Z_POS, 0);
        keyShelf(room, 4, 11, 14, 12, 14, SIDE_Z_NEG, 15);

        if (room.next1in2()) room.coins( 4, 2,  1);
        if (room.next1in2()) room.coins( 4, 2, 14);
        if (room.next1in2()) room.coins(11, 2,  1);
        if (room.next1in2()) room.coins(11, 2, 14);
        return true;
    }

    /**
     * A safe with the key, and a shelf beside it that holds the key unless another room has it already. If the key lies on the
     * back of the shelf, cobblestone in the wall behind gives a hint.
     */
    private static void keyShelf(DungeonRoom room, int key, int safeX, int safeZ, int shelfX, int shelfZ, byte facing, int wallZ) {
        List<Object> inventory = new ArrayList<>();
        if (!room.keys[key]) {
            room.keys[key] = true;
            short slot = (short) room.next(28);
            inventory.add(room.key(key).inSlot(slot));
            if (slot >= 14) {
                room.cobble(shelfX, 1, wallZ);
                room.cobble(shelfX, 2, wallZ);
                room.cobble(shelfX, 3, wallZ);
            }
        }
        room.set(safeX, 1, safeZ, SIDE_UNKNOWN, 3010, OldTag.make(LOOT, room.select(Loot.ANY), NBT_FACING, facing, NBT_KEY, room.keyNumber(key)));
        room.set(shelfX, 1, shelfZ, SIDE_UNKNOWN, 7110, OldTag.make(LOOT_FRONT, room.select(Loot.ANY), NBT_FACING, facing, NBT_INV_LIST, inventory));
    }
}
