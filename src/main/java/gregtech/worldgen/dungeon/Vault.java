package gregtech.worldgen.dungeon;

import static gregtech.worldgen.dungeon.DungeonRoom.*;

/** A dead end behind a piston door. */
class Vault extends EmptyRoom {
    @Override
    public boolean generate(DungeonRoom room) {
        if (room.connectionCount != 1 || !super.generate(room)) return false;
        DungeonBuilder.PISTON_DOOR.generate(room);
        return true;
    }
}
