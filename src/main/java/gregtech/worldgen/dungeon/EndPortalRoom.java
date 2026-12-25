package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** A working portal to the end. */
class EndPortalRoom extends Vault {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.tags.contains(DungeonBuilder.END_PORTAL) || !super.generate(room)) return false;
        room.tags.add(DungeonBuilder.END_PORTAL);
        
        for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
            if ((x == 3 || x == 6 || x == 9 || x == 12) && (z == 3 || z == 6 || z == 9 || z == 12)) {
                room.set(x, 0, z, "minecraft:glowstone", 0);
            } else {
                room.set(x, 0, z, "minecraft:end_stone", 0);
            }
        }
        
        // The original takes purpur from a mod that brings back what the end has today.
        if (room.newerBlocks) {
            String tPurpurBlock = "minecraft:purpur_block", tPurpurPillar = "minecraft:purpur_pillar";
            for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
                if ((x == 1 || x == 2 || x == 13 || x == 14) && (z == 1 || z == 2 || z == 13 || z == 14)) {
                    room.set  (x, 0, z, tPurpurPillar, 0);
                    room.set  (x, 1, z, tPurpurPillar, 0);
                    room.set  (x, 2, z, tPurpurPillar, 0);
                    room.set  (x, 3, z, tPurpurPillar, 0);
                    room.set  (x, 4, z, tPurpurPillar, 0);
                    room.set  (x, 5, z, tPurpurPillar, 0);
                    room.set  (x, 6, z, tPurpurPillar, 0);
                    room.set  (x, 7, z, tPurpurPillar, 0);
                } else if ((x == 3 || x == 6 || x == 9 || x == 12) && (z == 3 || z == 6 || z == 9 || z == 12)) {
                    room.set  (x, 0, z, tPurpurPillar, 0);
                    room.set  (x, 7, z, "minecraft:glowstone");
                    room.tiles(x, 8, z);
                } else {
                    room.set  (x, 0, z, tPurpurBlock, 0);
                    room.set  (x, 7, z, tPurpurBlock, 0);
                    room.tiles(x, 8, z);
                }
            }
        }
        
        for (int x = 5; x <= 10; x++) for (int z = 5; z <= 10; z++) {
            if ((x == 5 || x == 10) && (z == 5 || z == 10)) {
                room.obsidian(x,  0, z);
                room.obsidian(x,  1, z);
                room.set(x, 2, z, "minecraft:glowstone", 0);
            }
        }
        room.set     ( 7,  0,  6, "minecraft:end_portal_frame", 4);
        room.set     ( 8,  0,  6, "minecraft:end_portal_frame", 4);
        room.set     ( 9,  0,  7, "minecraft:end_portal_frame", 5);
        room.set     ( 9,  0,  8, "minecraft:end_portal_frame", 5);
        room.set     ( 7,  0,  9, "minecraft:end_portal_frame", 6);
        room.set     ( 8,  0,  9, "minecraft:end_portal_frame", 6);
        room.set     ( 6,  0,  7, "minecraft:end_portal_frame", 7);
        room.set     ( 6,  0,  8, "minecraft:end_portal_frame", 7);
        room.set     ( 7,  0,  7, "minecraft:end_portal", 0);
        room.set     ( 7,  0,  8, "minecraft:end_portal", 0);
        room.set     ( 8,  0,  7, "minecraft:end_portal", 0);
        room.set     ( 8,  0,  8, "minecraft:end_portal", 0);
        room.obsidian( 7, -1,  7);
        room.obsidian( 7, -1,  8);
        room.obsidian( 8, -1,  7);
        room.obsidian( 8, -1,  8);
        return true;
    }
}
