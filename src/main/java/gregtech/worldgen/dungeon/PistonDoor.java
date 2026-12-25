package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** Doors of sticky pistons that open with a hand crank, on every side that leads somewhere. */
class PistonDoor implements DungeonChunk {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.cell(1, 0) != 0) {
            room.smooth(15, 3,  6);
            room.smooth(15, 3,  9);
            
            for (int x = 11; x <= 14; x++) {
                room.smooth(x, 0,  6);
                room.smooth(x, 0,  7);
                room.smooth(x, 0,  8);
                room.smooth(x, 0,  9);
            }
            for (int y = 1; y <= 6; y++) {
                room.smooth(14, y,  4);
                room.smooth(13, y,  4);
                room.smooth(12, y,  4);
                room.smooth(11, y,  5);
                if (y >= 3) {
                room.smooth(11, y,  6);
                if (y >= 4) {
                room.smooth(11, y,  7);
                room.smooth(11, y,  8);
                }
                room.smooth(11, y,  9);
                }
                room.smooth(11, y, 10);
                room.smooth(12, y, 11);
                room.smooth(13, y, 11);
                room.smooth(14, y, 11);
            }
            for (int y = 1; y <= 2; y++) {
                room.smooth(14, y,  5);
                room.smooth(14, y,  6);
                room.smooth(14, y,  9);
                room.smooth(14, y, 10);
                room.smooth(12, y,  5);
                room.smooth(12, y,  6);
                room.smooth(12, y,  9);
                room.smooth(12, y, 10);
            }
            room.smooth (12, 3,  7);
            room.smooth (12, 3,  8);
            room.smooth (14, 3,  7);
            room.smooth (14, 3,  8);
            room.smooth (13, 4,  7);
            room.smooth (13, 4,  8);
            room.smooth (13, 3,  5);
            room.smooth (13, 3,  6);
            room.smooth (13, 3,  7);
            room.smooth (13, 3,  8);
            room.smooth (13, 3,  9);
            room.smooth (13, 3, 10);

            room.lamp   (15, 4,  7, +1);
            room.lamp   (15, 4,  8, +1);
            room.colored(13, 1,  7);
            room.colored(13, 1,  8);
            room.colored(13, 2,  7);
            room.colored(13, 2,  8);
            
            room.set    (11, 2,  9, SIDE_UNKNOWN, 32111, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
            room.set    (15, 2,  6, SIDE_UNKNOWN, 32111, OldTag.make(NBT_FACING, SIDE_X_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
            room.set    (13, 1,  5, "minecraft:sticky_piston", 3);
            room.set    (13, 1, 10, "minecraft:sticky_piston", 2);
            room.set    (13, 2,  5, "minecraft:sticky_piston", 3);
            room.set    (13, 2, 10, "minecraft:sticky_piston", 2);
            room.set    (12, 3,  6, "minecraft:redstone_wire", 0);
            room.set    (12, 3,  9, "minecraft:redstone_wire", 0);
            room.set    (14, 3,  6, "minecraft:redstone_wire", 0);
            room.set    (14, 3,  9, "minecraft:redstone_wire", 0);
            room.set    (12, 4,  7, "minecraft:redstone_wire", 0);
            room.set    (12, 4,  8, "minecraft:redstone_wire", 0);
            room.set    (13, 4,  5, "minecraft:redstone_wire", 0);
            room.set    (13, 4, 10, "minecraft:redstone_wire", 0);
            room.set    (14, 4,  7, "minecraft:redstone_wire", 0);
            room.set    (14, 4,  8, "minecraft:redstone_wire", 0);
            room.set    (13, 5,  7, "minecraft:redstone_wire", 0);
            room.set    (13, 5,  8, "minecraft:redstone_wire", 0);
            room.set    (13, 4,  6, "minecraft:redstone_torch", 4);
            room.set    (13, 4,  9, "minecraft:redstone_torch", 3);
        }
        if (room.cell(-1, 0) != 0) {
            room.smooth( 0, 3,  6);
            room.smooth( 0, 3,  9);
            for (int x =  1; x <=  4; x++) {
                room.smooth(x, 0,  6);
                room.smooth(x, 0,  7);
                room.smooth(x, 0,  8);
                room.smooth(x, 0,  9);
            }
            for (int y = 1; y <= 6; y++) {
                room.smooth( 1, y,  4);
                room.smooth( 2, y,  4);
                room.smooth( 3, y,  4);
                room.smooth( 4, y,  5);
                if (y >= 3) {
                room.smooth( 4, y,  6);
                if (y >= 4) {
                room.smooth( 4, y,  7);
                room.smooth( 4, y,  8);
                }
                room.smooth( 4, y,  9);
                }
                room.smooth( 4, y, 10);
                room.smooth( 1, y, 11);
                room.smooth( 2, y, 11);
                room.smooth( 3, y, 11);
            }
            for (int y = 1; y <= 2; y++) {
                room.smooth( 1, y,  5);
                room.smooth( 1, y,  6);
                room.smooth( 1, y,  9);
                room.smooth( 1, y, 10);
                room.smooth( 3, y,  5);
                room.smooth( 3, y,  6);
                room.smooth( 3, y,  9);
                room.smooth( 3, y, 10);
            }
            room.smooth ( 3, 3,  7);
            room.smooth ( 3, 3,  8);
            room.smooth ( 1, 3,  7);
            room.smooth ( 1, 3,  8);
            room.smooth ( 2, 4,  7);
            room.smooth ( 2, 4,  8);
            room.smooth ( 2, 3,  5);
            room.smooth ( 2, 3,  6);
            room.smooth ( 2, 3,  7);
            room.smooth ( 2, 3,  8);
            room.smooth ( 2, 3,  9);
            room.smooth ( 2, 3, 10);

            room.lamp   ( 0, 4,  7, +1);
            room.lamp   ( 0, 4,  8, +1);
            room.colored( 2, 1,  7);
            room.colored( 2, 1,  8);
            room.colored( 2, 2,  7);
            room.colored( 2, 2,  8);
            
            room.set    ( 0, 2,  9, SIDE_UNKNOWN, 32111, OldTag.make(NBT_FACING, SIDE_X_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
            room.set    ( 4, 2,  6, SIDE_UNKNOWN, 32111, OldTag.make(NBT_FACING, SIDE_X_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
            room.set    ( 2, 1,  5, "minecraft:sticky_piston", 3);
            room.set    ( 2, 1, 10, "minecraft:sticky_piston", 2);
            room.set    ( 2, 2,  5, "minecraft:sticky_piston", 3);
            room.set    ( 2, 2, 10, "minecraft:sticky_piston", 2);
            room.set    ( 3, 3,  6, "minecraft:redstone_wire", 0);
            room.set    ( 3, 3,  9, "minecraft:redstone_wire", 0);
            room.set    ( 1, 3,  6, "minecraft:redstone_wire", 0);
            room.set    ( 1, 3,  9, "minecraft:redstone_wire", 0);
            room.set    ( 3, 4,  7, "minecraft:redstone_wire", 0);
            room.set    ( 3, 4,  8, "minecraft:redstone_wire", 0);
            room.set    ( 2, 4,  5, "minecraft:redstone_wire", 0);
            room.set    ( 2, 4, 10, "minecraft:redstone_wire", 0);
            room.set    ( 1, 4,  7, "minecraft:redstone_wire", 0);
            room.set    ( 1, 4,  8, "minecraft:redstone_wire", 0);
            room.set    ( 2, 5,  7, "minecraft:redstone_wire", 0);
            room.set    ( 2, 5,  8, "minecraft:redstone_wire", 0);
            room.set    ( 2, 4,  6, "minecraft:redstone_torch", 4);
            room.set    ( 2, 4,  9, "minecraft:redstone_torch", 3);
        }
        if (room.cell(0, 1) != 0) {
            room.smooth( 6, 3, 15);
            room.smooth( 9, 3, 15);
            for (int z = 11; z <= 14; z++) {
                room.smooth( 6, 0, z);
                room.smooth( 7, 0, z);
                room.smooth( 8, 0, z);
                room.smooth( 9, 0, z);
            }
            for (int y = 1; y <= 6; y++) {
                room.smooth( 4, y, 14);
                room.smooth( 4, y, 13);
                room.smooth( 4, y, 12);
                room.smooth( 5, y, 11);
                if (y >= 3) {
                room.smooth( 6, y, 11);
                if (y >= 4) {
                room.smooth( 7, y, 11);
                room.smooth( 8, y, 11);
                }
                room.smooth( 9, y, 11);
                }
                room.smooth(10, y, 11);
                room.smooth(11, y, 12);
                room.smooth(11, y, 13);
                room.smooth(11, y, 14);
            }
            for (int y = 1; y <= 2; y++) {
                room.smooth( 5, y, 14);
                room.smooth( 6, y, 14);
                room.smooth( 9, y, 14);
                room.smooth(10, y, 14);
                room.smooth( 5, y, 12);
                room.smooth( 6, y, 12);
                room.smooth( 9, y, 12);
                room.smooth(10, y, 12);
            }
            room.smooth ( 7, 3, 12);
            room.smooth ( 8, 3, 12);
            room.smooth ( 7, 3, 14);
            room.smooth ( 8, 3, 14);
            room.smooth ( 7, 4, 13);
            room.smooth ( 8, 4, 13);
            room.smooth ( 5, 3, 13);
            room.smooth ( 6, 3, 13);
            room.smooth ( 7, 3, 13);
            room.smooth ( 8, 3, 13);
            room.smooth ( 9, 3, 13);
            room.smooth (10, 3, 13);
            
            room.lamp   ( 7, 4, 15, +1);
            room.lamp   ( 8, 4, 15, +1);
            room.colored( 7, 1, 13);
            room.colored( 8, 1, 13);
            room.colored( 7, 2, 13);
            room.colored( 8, 2, 13);
            
            room.set    ( 6, 2, 11, SIDE_UNKNOWN, 32111, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
            room.set    ( 9, 2, 15, SIDE_UNKNOWN, 32111, OldTag.make(NBT_FACING, SIDE_Z_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
            room.set    ( 5, 1, 13, "minecraft:sticky_piston", 5);
            room.set    (10, 1, 13, "minecraft:sticky_piston", 4);
            room.set    ( 5, 2, 13, "minecraft:sticky_piston", 5);
            room.set    (10, 2, 13, "minecraft:sticky_piston", 4);
            room.set    ( 6, 3, 12, "minecraft:redstone_wire", 0);
            room.set    ( 9, 3, 12, "minecraft:redstone_wire", 0);
            room.set    ( 6, 3, 14, "minecraft:redstone_wire", 0);
            room.set    ( 9, 3, 14, "minecraft:redstone_wire", 0);
            room.set    ( 7, 4, 12, "minecraft:redstone_wire", 0);
            room.set    ( 8, 4, 12, "minecraft:redstone_wire", 0);
            room.set    ( 5, 4, 13, "minecraft:redstone_wire", 0);
            room.set    (10, 4, 13, "minecraft:redstone_wire", 0);
            room.set    ( 7, 4, 14, "minecraft:redstone_wire", 0);
            room.set    ( 8, 4, 14, "minecraft:redstone_wire", 0);
            room.set    ( 7, 5, 13, "minecraft:redstone_wire", 0);
            room.set    ( 8, 5, 13, "minecraft:redstone_wire", 0);
            room.set    ( 6, 4, 13, "minecraft:redstone_torch", 2);
            room.set    ( 9, 4, 13, "minecraft:redstone_torch", 1);
        }
        if (room.cell(0, -1) != 0) {
            room.smooth( 6, 3,  0);
            room.smooth( 9, 3,  0);
            for (int z =  1; z <=  4; z++) {
                room.smooth( 6, 0, z);
                room.smooth( 7, 0, z);
                room.smooth( 8, 0, z);
                room.smooth( 9, 0, z);
            }
            for (int y = 1; y <= 6; y++) {
                room.smooth( 4, y,  1);
                room.smooth( 4, y,  2);
                room.smooth( 4, y,  3);
                room.smooth( 5, y,  4);
                if (y >= 3) {
                room.smooth( 6, y,  4);
                if (y >= 4) {
                room.smooth( 7, y,  4);
                room.smooth( 8, y,  4);
                }
                room.smooth( 9, y,  4);
                }
                room.smooth(10, y,  4);
                room.smooth(11, y,  1);
                room.smooth(11, y,  2);
                room.smooth(11, y,  3);
            }
            for (int y = 1; y <= 2; y++) {
                room.smooth( 5, y,  1);
                room.smooth( 6, y,  1);
                room.smooth( 9, y,  1);
                room.smooth(10, y,  1);
                room.smooth( 5, y,  3);
                room.smooth( 6, y,  3);
                room.smooth( 9, y,  3);
                room.smooth(10, y,  3);
            }
            room.smooth ( 7, 3,  3);
            room.smooth ( 8, 3,  3);
            room.smooth ( 7, 3,  1);
            room.smooth ( 8, 3,  1);
            room.smooth ( 7, 4,  2);
            room.smooth ( 8, 4,  2);
            room.smooth ( 5, 3,  2);
            room.smooth ( 6, 3,  2);
            room.smooth ( 7, 3,  2);
            room.smooth ( 8, 3,  2);
            room.smooth ( 9, 3,  2);
            room.smooth (10, 3,  2);
            
            room.lamp   ( 7, 4,  0, +1);
            room.lamp   ( 8, 4,  0, +1);
            room.colored( 7, 1,  2);
            room.colored( 8, 1,  2);
            room.colored( 7, 2,  2);
            room.colored( 8, 2,  2);
            
            room.set    ( 6, 2,  0, SIDE_UNKNOWN, 32111, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
            room.set    ( 9, 2,  4, SIDE_UNKNOWN, 32111, OldTag.make(NBT_FACING, SIDE_Z_NEG, NBT_COLOR, Originals.DYES[room.dungeon.color()], NBT_PAINTED, true));
            room.set    ( 5, 1,  2, "minecraft:sticky_piston", 5);
            room.set    (10, 1,  2, "minecraft:sticky_piston", 4);
            room.set    ( 5, 2,  2, "minecraft:sticky_piston", 5);
            room.set    (10, 2,  2, "minecraft:sticky_piston", 4);
            room.set    ( 6, 3,  3, "minecraft:redstone_wire", 0);
            room.set    ( 9, 3,  3, "minecraft:redstone_wire", 0);
            room.set    ( 6, 3,  1, "minecraft:redstone_wire", 0);
            room.set    ( 9, 3,  1, "minecraft:redstone_wire", 0);
            room.set    ( 7, 4,  3, "minecraft:redstone_wire", 0);
            room.set    ( 8, 4,  3, "minecraft:redstone_wire", 0);
            room.set    ( 5, 4,  2, "minecraft:redstone_wire", 0);
            room.set    (10, 4,  2, "minecraft:redstone_wire", 0);
            room.set    ( 7, 4,  1, "minecraft:redstone_wire", 0);
            room.set    ( 8, 4,  1, "minecraft:redstone_wire", 0);
            room.set    ( 7, 5,  2, "minecraft:redstone_wire", 0);
            room.set    ( 8, 5,  2, "minecraft:redstone_wire", 0);
            room.set    ( 6, 4,  2, "minecraft:redstone_torch", 2);
            room.set    ( 9, 4,  2, "minecraft:redstone_torch", 1);
        }
        return true;
    }
}
