package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/**
 * A farm of monsters: a tall dark hall above the room where they spawn on platforms, are washed onto spikes and drop what they
 * have into hoppers and pipes that lead to mass storage below. Where the chunks around are free, it grows into them. One per
 * dungeon.
 */
class MobFarm extends EmptyRoom {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.tags.contains(DungeonBuilder.FARM_MOBS) || !super.generate(room)) return false;
        room.tags.add(DungeonBuilder.FARM_MOBS);
        
        // Check if we have space for a large Setup or not.
        boolean isFreeWestNorth = 
        (room.cell(-1, -1) == 0 || room.cell(-1, -1) == -128) &&
        (room.cell(-1, 0) == 0 || room.cell(-1, 0) == -128) &&
        (room.cell(0, -1) == 0 || room.cell(0, -1) == -128);
        boolean isFreeEastNorth = 
        (room.cell(1, -1) == 0 || room.cell(1, -1) == -128) &&
        (room.cell(1, 0) == 0 || room.cell(1, 0) == -128) &&
        (room.cell(0, -1) == 0 || room.cell(0, -1) == -128);
        boolean isFreeWestSouth = 
        (room.cell(-1, 1) == 0 || room.cell(-1, 1) == -128) &&
        (room.cell(-1, 0) == 0 || room.cell(-1, 0) == -128) &&
        (room.cell(0, 1) == 0 || room.cell(0, 1) == -128);
        boolean isFreeEastSouth = 
        (room.cell(1, 1) == 0 || room.cell(1, 1) == -128) &&
        (room.cell(1, 0) == 0 || room.cell(1, 0) == -128) &&
        (room.cell(0, 1) == 0 || room.cell(0, 1) == -128);
        
        // Make a solid Pillar, the rest will be carved away when needed.
        for (int y =  1; y <=  6; y++) for (int x =  6; x <=  9; x++) for (int z =  6; z <=  9; z++) room.bricks(x, y, z);
        for (int y =  7; y <=  8; y++) for (int x =  5; x <= 10; x++) for (int z =  5; z <= 10; z++) room.smalltiles(x, y, z);
        
        // Platforms for Mobs to spawn on.
        makePlatForms(room, 0, 0);
        if (isFreeWestNorth || isFreeWestSouth) makePlatForms(room,-16,  0);
        if (isFreeEastNorth || isFreeEastSouth) makePlatForms(room,+16,  0);
        if (isFreeWestNorth || isFreeEastNorth) makePlatForms(room,  0,-16);
        if (isFreeWestSouth || isFreeEastSouth) makePlatForms(room,  0,+16);
        if (isFreeWestNorth) makePlatForms(room,-16,-16);
        if (isFreeEastNorth) makePlatForms(room,+16,-16);
        if (isFreeWestSouth) makePlatForms(room,-16,+16);
        if (isFreeEastSouth) makePlatForms(room,+16,+16);
        
        // Lamps need to be replaced.
        room.lamp( 3, 6,  3, +1);
        room.lamp( 3, 6,  6, +1);
        room.lamp( 3, 6,  9, +1);
        room.lamp( 3, 6, 12, +1);
        room.lamp( 6, 6,  3, +1);
        room.lamp( 9, 6,  3, +1);
        room.lamp( 6, 6, 12, +1);
        room.lamp( 9, 6, 12, +1);
        room.lamp(12, 6,  3, +1);
        room.lamp(12, 6,  6, +1);
        room.lamp(12, 6,  9, +1);
        room.lamp(12, 6, 12, +1);
        
        // Item Pipes and Mass Storages.
        room.set     ( 8,  6,  8, SIDE_BOTTOM   , 25377, OldTag.make(NBT_CONNECTION    ,  3, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 8,  5,  8, SIDE_BOTTOM   , 25377, OldTag.make(NBT_CONNECTION    ,  3, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 8,  4,  8, SIDE_BOTTOM   , 25377, OldTag.make(NBT_CONNECTION    ,  3, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.chiseled( 6,  3,  6);
        room.set     ( 6,  3,  7, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_X_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:glass_bottle", 0, 1+room.next(8)))));
        room.set     ( 6,  3,  8, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_X_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:slime_ball", 0, 1+room.next(8)))));
        room.chiseled( 6,  3,  9);
        room.set     ( 7,  3,  6, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_Z_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:string", 0, 1+room.next(8)))));
        room.set     ( 7,  3,  7, SIDE_UNKNOWN, 25377, OldTag.make(NBT_CONNECTION    , 60, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 7,  3,  8, SIDE_UNKNOWN, 25377, OldTag.make(NBT_CONNECTION    , 60, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 7,  3,  9, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:redstone", 0, 1+room.next(8)))));
        room.set     ( 8,  3,  6, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_Z_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:spider_eye", 0, 1+room.next(8)))));
        room.set     ( 8,  3,  7, SIDE_UNKNOWN, 25377, OldTag.make(NBT_CONNECTION    , 60, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 8,  3,  8, SIDE_UNKNOWN, 25377, OldTag.make(NBT_CONNECTION    , 63, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 8,  3,  9, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:glowstone_dust", 0, 1+room.next(8)))));
        room.chiseled( 9,  3,  6);
        room.set     ( 9,  3,  7, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:bone", 0, 1+room.next(8)))));
        room.set     ( 9,  3,  8, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:stick", 0, 1+room.next(8)))));
        room.chiseled( 9,  3,  9);
        
        room.chiseled( 6,  2,  6);
        room.smooth  ( 6,  2,  7); // Nothing can be placed here without messing up the Restrictor Pipe!
        room.set     ( 6,  2,  8, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_X_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:feather", 0, 1+room.next(8)))));
        room.chiseled( 6,  2,  9);
        room.set     ( 7,  2,  6, SIDE_UNKNOWN,  4009, OldTag.make(NBT_FACING, SIDE_Z_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 7,  2,  7, SIDE_UNKNOWN, 25377, OldTag.make(NBT_CONNECTION    , 60, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 7,  2,  8, SIDE_UNKNOWN, 25377, OldTag.make(NBT_CONNECTION    , 60, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 7,  2,  9, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:gunpowder", 0, 1+room.next(8)))));
        room.set     ( 8,  2,  6, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_Z_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:rotten_flesh", 0, 1+room.next(8)))));
        room.set     ( 8,  2,  7, SIDE_UNKNOWN, 25377, OldTag.make(NBT_CONNECTION    , 60, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 8,  2,  8, SIDE_UNKNOWN, 25377, OldTag.make(NBT_CONNECTION    , 62, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     ( 8,  2,  9, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:sugar", 0, 1+room.next(8)))));
        room.chiseled( 9,  2,  6);
        room.set     ( 9,  2,  7, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.of("minecraft:arrow", 0, 1+room.next(8)))));
        room.set     ( 9,  2,  8, SIDE_UNKNOWN,  6009, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true, NBT_INV_LIST, OldTag.inventory(OldStack.material("arrowGtWood", "Empty", 1+room.next(8)))));
        room.chiseled( 9,  2,  9);
        
        return true;
    }
    
    static void makePlatForms(DungeonRoom room, int offsetX, int offsetZ) {
        for (int endX = offsetX+15, x = offsetX; x <= endX; x++)
        for (int endZ = offsetZ+15, z = offsetZ; z <= endZ; z++) {
            // Roof, two Blocks thick due to Sunlight glitches.
            room.tiles     (x, 43, z);
            room.smalltiles(x, 42, z);
            // Floor for the Water to flow on without dripping beneath.
            room.smalltiles(x,  8, z);
            room.tiles     (x,  7, z);
            room.tiles     (x,  6, z);
            // Outer Walls filled with Air.
            for (int y = 9; y < 42; y++) {
                if (x == offsetX || x == endX || z == offsetZ || z == endZ) {
                    room.bricks(x, y, z);
                } else {
                    room.air(x, y, z);
                }
            }
        }
        
        // Platforms for Mobs to spawn on.
        final boolean[] platforms = {false, true, true, false, false, false, true, true, true, true, false, false, false, true, true, false};
        for (int y = 12; y < 42; y++) if (y % 3 == 0) {
            for (int i = 1; i <= 14; i++) for (int j = 1; j <= 14; j++) if (platforms[i] || platforms[j]) room.mossycobble(offsetX+ i, y, offsetZ+ j);
        }
        
        // Blue or Red Steel Omni-Spikes, so all possible Mobs are taken care of!
        int spike = (room.next1in2() ? 6 : 14);
        room.set     (offsetX+ 7,  9, offsetZ+ 7, Originals.SPIKES_STEEL, spike);
        room.set     (offsetX+ 7,  9, offsetZ+ 8, Originals.SPIKES_STEEL, spike);
        room.set     (offsetX+ 8,  9, offsetZ+ 7, Originals.SPIKES_STEEL, spike);
        room.set     (offsetX+ 8,  9, offsetZ+ 8, Originals.SPIKES_STEEL, spike);
        
        // Steel Hoppers!
        room.set     (offsetX+ 7,  8, offsetZ+ 7, SIDE_UNKNOWN,  8010, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     (offsetX+ 7,  8, offsetZ+ 8, SIDE_UNKNOWN,  8010, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     (offsetX+ 8,  8, offsetZ+ 7, SIDE_UNKNOWN,  8010, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        room.set     (offsetX+ 8,  8, offsetZ+ 8, SIDE_UNKNOWN,  8010, OldTag.make(NBT_FACING, SIDE_BOTTOM, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        
        // Item Pipes.
        room.chiseled(offsetX+ 7,  7, offsetZ+ 7);
        room.chiseled(offsetX+ 7,  7, offsetZ+ 8);
        room.chiseled(offsetX+ 8,  7, offsetZ+ 7);
        room.set     (offsetX+ 8,  7, offsetZ+ 8, SIDE_BOTTOM, 25377, OldTag.make(NBT_CONNECTION,              63, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        if (offsetX > 0) for (int x = offsetX- 7, endX = offsetX+ 7; x <= endX; x++)
        room.set     (x   ,  7, offsetZ+ 8, SIDE_X_NEG, 25377, OldTag.make(NBT_CONNECTION, 16 | 32, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        if (offsetX < 0) for (int x = offsetX+ 9, endX = offsetX+23; x <= endX; x++)
        room.set     (x   ,  7, offsetZ+ 8, SIDE_X_POS, 25377, OldTag.make(NBT_CONNECTION, 16 | 32, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        if (offsetZ > 0) for (int z = offsetZ- 7, endZ = offsetZ+ 7; z <= endZ; z++)
        room.set     (offsetX+ 8,  7, z   , SIDE_Z_NEG, 25377, OldTag.make(NBT_CONNECTION, 4 | 8, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        if (offsetZ < 0) for (int z = offsetZ+ 9, endZ = offsetZ+23; z <= endZ; z++)
        room.set     (offsetX+ 8,  7, z   , SIDE_Z_POS, 25377, OldTag.make(NBT_CONNECTION, 4 | 8, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
        
        // Water Placement in center Area.
        room.mossycobble(offsetX+ 1,  9, offsetZ+ 1); room.mossycobble(offsetX+ 2,  9, offsetZ+ 1); room.mossycobble(offsetX+ 3,  9, offsetZ+ 1); room.mossycobble(offsetX+ 4,  9, offsetZ+ 1);
        room.mossycobble(offsetX+ 1,  9, offsetZ+ 2); room.mossycobble(offsetX+ 2,  9, offsetZ+ 2); room.mossycobble(offsetX+ 3,  9, offsetZ+ 2);
        room.mossycobble(offsetX+ 1,  9, offsetZ+ 3); room.mossycobble(offsetX+ 2,  9, offsetZ+ 3);
        room.mossycobble(offsetX+ 1,  9, offsetZ+ 4);
        room.mossycobble(offsetX+14,  9, offsetZ+ 1); room.mossycobble(offsetX+13,  9, offsetZ+ 1); room.mossycobble(offsetX+12,  9, offsetZ+ 1); room.mossycobble(offsetX+11,  9, offsetZ+ 1);
        room.mossycobble(offsetX+14,  9, offsetZ+ 2); room.mossycobble(offsetX+13,  9, offsetZ+ 2); room.mossycobble(offsetX+12,  9, offsetZ+ 2);
        room.mossycobble(offsetX+14,  9, offsetZ+ 3); room.mossycobble(offsetX+13,  9, offsetZ+ 3);
        room.mossycobble(offsetX+14,  9, offsetZ+ 4);
        room.mossycobble(offsetX+ 1,  9, offsetZ+14); room.mossycobble(offsetX+ 2,  9, offsetZ+14); room.mossycobble(offsetX+ 3,  9, offsetZ+14); room.mossycobble(offsetX+ 4,  9, offsetZ+14);
        room.mossycobble(offsetX+ 1,  9, offsetZ+13); room.mossycobble(offsetX+ 2,  9, offsetZ+13); room.mossycobble(offsetX+ 3,  9, offsetZ+13);
        room.mossycobble(offsetX+ 1,  9, offsetZ+12); room.mossycobble(offsetX+ 2,  9, offsetZ+12);
        room.mossycobble(offsetX+ 1,  9, offsetZ+11);
        room.mossycobble(offsetX+14,  9, offsetZ+14); room.mossycobble(offsetX+13,  9, offsetZ+14); room.mossycobble(offsetX+12,  9, offsetZ+14); room.mossycobble(offsetX+11,  9, offsetZ+14);
        room.mossycobble(offsetX+14,  9, offsetZ+13); room.mossycobble(offsetX+13,  9, offsetZ+13); room.mossycobble(offsetX+12,  9, offsetZ+13);
        room.mossycobble(offsetX+14,  9, offsetZ+12); room.mossycobble(offsetX+13,  9, offsetZ+12);
        room.mossycobble(offsetX+14,  9, offsetZ+11);
        room.set(offsetX+ 1, 10, offsetZ+ 1, "minecraft:flowing_water", 0);
        room.set(offsetX+ 1, 10, offsetZ+14, "minecraft:flowing_water", 0);
        room.set(offsetX+14, 10, offsetZ+ 1, "minecraft:flowing_water", 0);
        room.set(offsetX+14, 10, offsetZ+14, "minecraft:flowing_water", 0);
        
    }
}
