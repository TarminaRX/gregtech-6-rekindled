package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/**
 * A shaft down to an ore in bedrock, with scaffolds along the walls, bars around the hole and dynamite at the bottom. One per
 * dungeon. The shaft reaches from the floor down to just above the bedrock, wherever the world's bottom is.
 */
class BedrockMiningRoom extends EmptyRoom {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.tags.contains(DungeonBuilder.MINING_BEDROCK) || !super.generate(room)) return false;
        room.tags.add(DungeonBuilder.MINING_BEDROCK);
        // The first of the original's list only stands in for a pick that fails, which cannot happen.
        String material = room.select("Redstone", "Sulfur", "Hematite", "Pyrolusite", "Apatite", "Molybdenite", "Bauxite",
                "Sphalerite", "Tetrahedrite", "Cassiterite", "Garnierite", "Galena");
        if (!room.vein.generate(room, material)) return false;

        boolean isBrass = room.next1in2();
        int scaffold = isBrass ? 8408 : 8410;
        String bars = isBrass ? Originals.BARS_BRASS : Originals.BARS_STEEL;
        int bottom = room.bottom();

        for (int y = bottom + 5; y < 0; y++) {
            for (int x = 0; x <= 15; x++) for (int z = 0; z <= 15; z++) {
                if (x == 0 || x == 15 || z == 0 || z == 15) {
                    room.bricks(x, y, z);
                } else if (z == 7 && x == 2 && room.isOpen(-1, 0)) {
                    room.set(x, y, z, scaffold, OldTag.make(NBT_FACING, SIDE_X_POS));
                } else if (z == 7 && x == 13 && room.isOpen(1, 0)) {
                    room.set(x, y, z, scaffold, OldTag.make(NBT_FACING, SIDE_X_NEG));
                } else if (x == 7 && z == 2 && room.isOpen(0, -1)) {
                    room.set(x, y, z, scaffold, OldTag.make(NBT_FACING, SIDE_Z_POS));
                } else if (x == 7 && z == 13 && room.isOpen(0, 1)) {
                    room.set(x, y, z, scaffold, OldTag.make(NBT_FACING, SIDE_Z_NEG));
                } else if (y == -1 && (x == 2 || x == 13 || z == 2 || z == 13)) {
                    room.bricks(x, y, z);
                } else {
                    room.air(x, y, z);
                }
            }
        }

        for (int x = 2; x <= 13; x++) for (int z = 2; z <= 13; z++) {
            if (x == 2) {
                if (z != 2 && z != 13) {
                    room.set(x, 1, z, bars, 8);
                    room.set(x, 0, z, scaffold, OldTag.make(NBT_FACING, SIDE_X_POS));
                } else {
                    room.lamp(x, 0, z, -1);
                }
            } else if (x == 13) {
                if (z != 2 && z != 13) {
                    room.set(x, 1, z, bars, 4);
                    room.set(x, 0, z, scaffold, OldTag.make(NBT_FACING, SIDE_X_NEG));
                } else {
                    room.lamp(x, 0, z, -1);
                }
            } else if (z == 2) {
                room.set(x, 1, z, bars, 2);
                room.set(x, 0, z, scaffold, OldTag.make(NBT_FACING, SIDE_Z_POS));
            } else if (z == 13) {
                room.set(x, 1, z, bars, 1);
                room.set(x, 0, z, scaffold, OldTag.make(NBT_FACING, SIDE_Z_NEG));
            } else {
                room.air(x, 0, z);
            }
        }

        // A bridge of scaffolds across the hole where the room is a passage.
        if (room.isOpen(1, 0) && room.isOpen(-1, 0)) {
            room.air(2, 1, 8);
            room.air(13, 1, 8);
            for (int x = 3; x <= 12; x++) {
                room.set(x, 0, 8, scaffold, OldTag.make(NBT_FACING, SIDE_X_NEG));
                room.set(x, 1, 8, bars, 3);
            }
        } else if (room.isOpen(0, 1) && room.isOpen(0, -1)) {
            room.air(8, 1, 2);
            room.air(8, 1, 13);
            for (int z = 3; z <= 12; z++) {
                room.set(8, 0, z, scaffold, OldTag.make(NBT_FACING, SIDE_Z_NEG));
                room.set(8, 1, z, bars, 12);
            }
        }

        for (int x = 5; x <= 10; x++) for (int z = 5; z <= 10; z++) {
            if (x != 5 && x != 10 || z != 5 && z != 10) room.air(x, bottom + 4, z);
        }
        for (int x = 6; x <= 9; x++) for (int z = 6; z <= 9; z++) room.air(x, bottom + 3, z);

        // Explosives right above the bedrock, ready to be lit.
        room.set(6, bottom + 3, 6, 32104, OldTag.make(NBT_FACING, SIDE_TOP, NBT_MODE, true));
        room.set(6, bottom + 3, 9, 32713, OldTag.make(NBT_FACING, SIDE_TOP, NBT_MODE, true));
        room.set(9, bottom + 3, 6, 32713, OldTag.make(NBT_FACING, SIDE_TOP, NBT_MODE, true));
        room.set(9, bottom + 3, 9, 32712, OldTag.make(NBT_FACING, SIDE_TOP, NBT_MODE, true));

        // Raw ore that has been mined already, in the corners.
        int[] start = {1, 11}, end = {4, 14};
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            for (int i = start[a]; i <= end[a]; i++) for (int j = start[b]; j <= end[b]; j++) {
                if (room.next3in4()) {
                    room.setMaterial(Originals.BLOCK_RAW, i, bottom + 5, j, material);
                    if (room.next2in3()) {
                        room.setMaterial(Originals.BLOCK_RAW, i, bottom + 6, j, material);
                        if (room.next1in2()) room.setMaterial(Originals.BLOCK_RAW, i, bottom + 7, j, material);
                    }
                }
            }
        }
        return true;
    }
}
