package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** A pond with glowtus, and chests in the corners. One per dungeon. */
class FishFarm extends EmptyRoom {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.tags.contains(DungeonBuilder.FARM_FISH) || !super.generate(room)) return false;
        room.tags.add(DungeonBuilder.FARM_FISH);
        
        for (int x = 3; x <= 12; x++) for (int z = 3; z <= 12; z++) {
            if ((x == 3 || x == 12 || z == 3 || z == 12)) {
                room.colored(x,  0, z);
                room.colored(x, -1, z);
                room.bricks (x, -2, z);
            } else {
                room.bricks (x, -3, z);
                room.colored(x, -2, z);
                room.set    (x,  0, z, "minecraft:water", 0);
                room.set    (x, -1, z, "minecraft:water", 0);
                if (room.next1in2()) room.set(x, 1, z, Originals.GLOWTUS, room.nextMetaA());
            }
        }
        
        // Fish traps of another mod would stand in the pond.

        if (room.next1in2()) room.set( 1, 1,  1, SIDE_UNKNOWN, 508+room.next(3), OldTag.make(LOOT, Loot.BONUS_CHEST, NBT_FACING, SIDE_Z_POS));
        if (room.next1in2()) room.set(14, 1,  1, SIDE_UNKNOWN, 508+room.next(3), OldTag.make(LOOT, Loot.BONUS_CHEST, NBT_FACING, SIDE_X_NEG));
        if (room.next1in2()) room.set( 1, 1, 14, SIDE_UNKNOWN, 508+room.next(3), OldTag.make(LOOT, Loot.BONUS_CHEST, NBT_FACING, SIDE_X_POS));
        if (room.next1in2()) room.set(14, 1, 14, SIDE_UNKNOWN, 508+room.next(3), OldTag.make(LOOT, Loot.BONUS_CHEST, NBT_FACING, SIDE_Z_NEG));
        return true;
    }
}
