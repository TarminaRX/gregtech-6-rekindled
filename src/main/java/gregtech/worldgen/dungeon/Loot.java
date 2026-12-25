package gregtech.worldgen.dungeon;

/** The original's names of kinds of treasure, those of Forge's {@code ChestGenHooks}. {@code DungeonLoot.byOldName()} knows them. */
final class Loot {
    static final String STRONGHOLD_LIBRARY = "strongholdLibrary", STRONGHOLD_CORRIDOR = "strongholdCorridor", STRONGHOLD_CROSSING = "strongholdCrossing",
            PYRAMID_DESERT_CHEST = "pyramidDesertyChest", PYRAMID_JUNGLE_CHEST = "pyramidJungleChest", VILLAGE_BLACKSMITH = "villageBlacksmith",
            MINESHAFT_CORRIDOR = "mineshaftCorridor", DUNGEON_CHEST = "dungeonChest", BONUS_CHEST = "bonusChest";

    /** What barracks and libraries pick from. */
    static final String[] ANY = {STRONGHOLD_LIBRARY, STRONGHOLD_CORRIDOR, STRONGHOLD_CROSSING, PYRAMID_DESERT_CHEST, PYRAMID_JUNGLE_CHEST,
            VILLAGE_BLACKSMITH, MINESHAFT_CORRIDOR, DUNGEON_CHEST, BONUS_CHEST};

    private Loot() {}
}
