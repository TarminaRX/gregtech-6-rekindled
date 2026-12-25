package gregtech.worldgen.dungeon;

import java.util.List;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** A portal to the nether that only needs lighting, with what it takes to get on there. */
class NetherPortalRoom extends PortalRoom {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.tags.contains(DungeonBuilder.NETHER_PORTAL) || !super.generate(room)) return false;
        room.tags.add(DungeonBuilder.NETHER_PORTAL);

        List<Object> inventory = List.of(
                OldStack.of("minecraft:obsidian", 0, 16).inSlot(4),
                OldStack.of("minecraft:netherrack", 0, 16).inSlot(11),
                OldStack.of("minecraft:glowstone", 0, 16).inSlot(15),
                OldStack.book(DungeonItems.BOOKS, 3, "Manual_Hunting_Blaze").inSlot(22),
                OldStack.of("minecraft:ghast_tear", 0, 4).inSlot(29),
                OldStack.of("minecraft:blaze_rod", 0, 4).inSlot(33),
                OldStack.of(DungeonItems.SMALL_THINGS, DungeonItems.MATCHBOX_FULL, 1).inSlot(40));

        for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
            if ((x == 3 || x == 6 || x == 9 || x == 12) && (z == 3 || z == 6 || z == 9 || z == 12)) {
                room.set(x, 0, z, "minecraft:glowstone", 0);
            } else {
                room.set(x, 0, z, "minecraft:netherrack", 0);
            }
        }

        // The original takes these from a mod that brings back what the nether has today.
        int wartKind = room.next(3);
        if (room.newerBlocks) {
            for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
                if ((x == 3 || x == 6 || x == 9 || x == 12) && (z == 3 || z == 6 || z == 9 || z == 12)) {
                    room.set(x, 7, z, "minecraft:shroomlight");
                } else {
                    room.set(x, 7, z, "minecraft:nether_wart_block", wartKind);
                }
                room.tiles(x, 8, z);
            }
        }

        if (room.cell(1, 0) != 0) {
            room.set( 1, 2,  5, SIDE_UNKNOWN, 502, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_INV_LIST, inventory));
            
            for (int i = 1; i < 15; i++) {
                room.set   ( i, 1,  1, "minecraft:soul_sand");
                room.set   ( i, 2,  1, "minecraft:nether_wart", room.next(4));
                room.smoothSlab( i, 3,  1, SIDE_TOP);
                room.set   ( i, 1, 14, "minecraft:soul_sand");
                room.set   ( i, 2, 14, "minecraft:nether_wart", room.next(4));
                room.smoothSlab( i, 3, 14, SIDE_TOP);
                room.smoothSlab( i, 1,  2, SIDE_Z_NEG);
                room.smoothSlab( i, 1, 13, SIDE_Z_POS);
            }
            
            room.obsidian( 2, 1,  6);
            room.obsidian( 2, 1,  7);
            room.obsidian( 2, 1,  8);
            room.obsidian( 2, 1,  9);
            room.obsidian( 2, 2,  6);
            room.obsidian( 2, 2,  9);
            room.obsidian( 2, 3,  6);
            room.obsidian( 2, 3,  9);
            room.obsidian( 2, 4,  6);
            room.obsidian( 2, 4,  9);
            room.obsidian( 2, 5,  6);
            room.obsidian( 2, 5,  7);
            room.obsidian( 2, 5,  8);
            room.obsidian( 2, 5,  9);
        }
        if (room.cell(-1, 0) != 0) {
            room.set(14, 2, 10, SIDE_UNKNOWN, 502, OldTag.make(NBT_FACING, SIDE_X_NEG, NBT_INV_LIST, inventory));
            
            for (int i = 1; i < 15; i++) {
                room.set   ( i, 1,  1, "minecraft:soul_sand");
                room.set   ( i, 2,  1, "minecraft:nether_wart", room.next(4));
                room.smoothSlab( i, 3,  1, SIDE_TOP);
                room.set   ( i, 1, 14, "minecraft:soul_sand");
                room.set   ( i, 2, 14, "minecraft:nether_wart", room.next(4));
                room.smoothSlab( i, 3, 14, SIDE_TOP);
                room.smoothSlab( i, 1,  2, SIDE_Z_NEG);
                room.smoothSlab( i, 1, 13, SIDE_Z_POS);
            }
            
            room.obsidian(13, 1,  6);
            room.obsidian(13, 1,  7);
            room.obsidian(13, 1,  8);
            room.obsidian(13, 1,  9);
            room.obsidian(13, 2,  6);
            room.obsidian(13, 2,  9);
            room.obsidian(13, 3,  6);
            room.obsidian(13, 3,  9);
            room.obsidian(13, 4,  6);
            room.obsidian(13, 4,  9);
            room.obsidian(13, 5,  6);
            room.obsidian(13, 5,  7);
            room.obsidian(13, 5,  8);
            room.obsidian(13, 5,  9);
        }
        if (room.cell(0, 1) != 0) {
            room.set( 5, 2,  1, SIDE_UNKNOWN, 502, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_INV_LIST, inventory));
            
            for (int i = 1; i < 15; i++) {
                room.set   ( 1, 1,  i, "minecraft:soul_sand");
                room.set   ( 1, 2,  i, "minecraft:nether_wart", room.next(4));
                room.smoothSlab( 1, 3,  i, SIDE_TOP);
                room.set   (14, 1,  i, "minecraft:soul_sand");
                room.set   (14, 2,  i, "minecraft:nether_wart", room.next(4));
                room.smoothSlab(14, 3,  i, SIDE_TOP);
                room.smoothSlab( 2, 1,  i, SIDE_X_NEG);
                room.smoothSlab(13, 1,  i, SIDE_X_POS);
            }
            
            room.obsidian( 6, 1,  2);
            room.obsidian( 7, 1,  2);
            room.obsidian( 8, 1,  2);
            room.obsidian( 9, 1,  2);
            room.obsidian( 6, 2,  2);
            room.obsidian( 9, 2,  2);
            room.obsidian( 6, 3,  2);
            room.obsidian( 9, 3,  2);
            room.obsidian( 6, 4,  2);
            room.obsidian( 9, 4,  2);
            room.obsidian( 6, 5,  2);
            room.obsidian( 7, 5,  2);
            room.obsidian( 8, 5,  2);
            room.obsidian( 9, 5,  2);
        }
        if (room.cell(0, -1) != 0) {
            room.set(10, 2, 14, SIDE_UNKNOWN, 502, OldTag.make(NBT_FACING, SIDE_Z_NEG, NBT_INV_LIST, inventory));
            
            for (int i = 1; i < 15; i++) {
                room.set   ( 1, 1,  i, "minecraft:soul_sand");
                room.set   ( 1, 2,  i, "minecraft:nether_wart", room.next(4));
                room.smoothSlab( 1, 3,  i, SIDE_TOP);
                room.set   (14, 1,  i, "minecraft:soul_sand");
                room.set   (14, 2,  i, "minecraft:nether_wart", room.next(4));
                room.smoothSlab(14, 3,  i, SIDE_TOP);
                room.smoothSlab( 2, 1,  i, SIDE_X_NEG);
                room.smoothSlab(13, 1,  i, SIDE_X_POS);
            }
            
            room.obsidian( 6, 1, 13);
            room.obsidian( 7, 1, 13);
            room.obsidian( 8, 1, 13);
            room.obsidian( 9, 1, 13);
            room.obsidian( 6, 2, 13);
            room.obsidian( 9, 2, 13);
            room.obsidian( 6, 3, 13);
            room.obsidian( 9, 3, 13);
            room.obsidian( 6, 4, 13);
            room.obsidian( 9, 4, 13);
            room.obsidian( 6, 5, 13);
            room.obsidian( 7, 5, 13);
            room.obsidian( 8, 5, 13);
            room.obsidian( 9, 5, 13);
        }
        return true;
    }
}
