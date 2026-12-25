package gregtech.worldgen.dungeon;

import java.util.ArrayList;
import java.util.List;

import static gregtech.worldgen.dungeon.DungeonRoom.*;
import static gregtech.worldgen.dungeon.OldFluids.*;

/** A workshop with metal parts, manuals, a smeltery, an anvil and what a chemist needs. One per dungeon. */
class Workshop extends EmptyRoom {
    static final List<String> METALS = List.of("DamascusSteel", "DamascusSteel", "DamascusSteel", "BlackSteel", "RedSteel", "BlueSteel",
            "VanadiumSteel", "Steel", "Iron", "Brass", "Bronze", "BismuthBronze", "BlackBronze");
    private static final String[] PARTS = {"stick", "ingot", "plate", "plateCurved", "screw", "ring", "gearGt", "gearGtSmall"};
    /** How many of each part at least, and how many more at most. */
    private static final int[][] AMOUNTS = {{32, 33}, {32, 33}, {32, 33}, {16, 49}, {16, 49}, {8, 25}, {1, 4}, {8, 25}};
    private static final String[] MANUALS = {"Manual_Elements", "Manual_Alloys", "Manual_Smeltery", "Manual_Random", "Manual_Extenders",
            "Manual_Steam", "Manual_Tools", "Manual_Printer"};
    private static final int[] MANUAL_DAMAGE = {32001, 32001, 32000, 32000, 32000, 32000, 32000, 32000};

    @Override
    public boolean generate(DungeonRoom room) {
        if (room.tags.contains(DungeonBuilder.WORKSHOP) || !super.generate(room)) return false;
        room.tags.add(DungeonBuilder.WORKSHOP);

        room.set(5, 1, 1, SIDE_UNKNOWN, 32055, OldTag.make(NBT_COLOR, RED, NBT_PAINTED, true, NBT_TANK, tank(PROPANE, 8000)));
        room.set(3, 1, 1, SIDE_UNKNOWN, 11, room.painted(NBT_FACING, SIDE_Z_POS, LOOT, Loot.MINESHAFT_CORRIDOR));
        room.set(2, 1, 1, SIDE_UNKNOWN, 11, room.painted(NBT_FACING, SIDE_Z_POS, LOOT, Loot.STRONGHOLD_CROSSING));
        room.set(1, 1, 1, "minecraft:crafting_table", 0);
        room.set(1, 2, 1, SIDE_UNKNOWN, 32735, null);
        room.set(1, 1, 2, SIDE_UNKNOWN, 11, room.painted(NBT_FACING, SIDE_X_POS, LOOT, Loot.DUNGEON_CHEST));

        List<Object> inventory = new ArrayList<>();
        String[] drawerMetals = {"StainlessSteel", "Bronze", "Invar", "Brass"};
        for (int metal = 0; metal < drawerMetals.length; metal++) for (int part = 0; part < PARTS.length; part++) {
            OldStack stack = OldStack.material(PARTS[part], drawerMetals[metal], AMOUNTS[part][0] + room.next(AMOUNTS[part][1]));
            inventory.add(stack.inSlot((short) (36 * metal + room.next(36))));
        }
        room.set(1, 1, 3, SIDE_UNKNOWN, 4011, room.painted(NBT_FACING, SIDE_X_POS, NBT_INV_LIST, inventory));
        room.set(1, 2, 3, SIDE_UNKNOWN, 2010, room.painted(NBT_FACING, SIDE_X_POS, LOOT, Loot.PYRAMID_JUNGLE_CHEST));
        room.coins(1, 3, 3);

        inventory = new ArrayList<>();
        for (int part = 0; part < PARTS.length; part++) {
            OldStack stack = OldStack.material(PARTS[part], "Steel", AMOUNTS[part][0] + room.next(AMOUNTS[part][1]));
            inventory.add(stack.inSlot((short) room.next(16)));
        }
        OldStack lighter = OldStack.of(DungeonItems.SMALL_THINGS, room.next1in2() ? DungeonItems.LIGHTER_FULL : DungeonItems.LIGHTER_EMPTY, 1);
        inventory.add(lighter.inSlot((short) (35 + room.next(36))));
        room.set(1, 1, 4, SIDE_UNKNOWN, 5011, room.painted(NBT_FACING, SIDE_X_POS, NBT_INV_LIST, inventory));
        room.set(1, 2, 4, SIDE_UNKNOWN, 32738, room.painted());

        room.set(4, 1, 1, SIDE_UNKNOWN, 6011, room.painted(NBT_FACING, SIDE_Z_POS, NBT_INV_LIST,
                OldTag.inventory(null, stone(room.dungeon.primary(), 10000 + room.next(90001)))));
        room.set(4, 2, 1, SIDE_UNKNOWN, 6011, room.painted(NBT_FACING, SIDE_Z_POS, NBT_INV_LIST,
                OldTag.inventory(null, stone(room.dungeon.secondary(), 1000 + room.next(9001)))));
        OldStack[] books = new OldStack[MANUALS.length + 2];
        for (int i = 0; i < MANUALS.length; i++) books[i] = OldStack.book(DungeonItems.BOOKS, MANUAL_DAMAGE[i], MANUALS[i]);
        books[MANUALS.length] = books[MANUALS.length + 1] = OldStack.of(DungeonItems.SMALL_THINGS, DungeonItems.DUCT_TAPE, 1);
        inventory = new ArrayList<>(OldTag.inventory(books));
        int keyIndex = room.next(room.keys.length * 2);
        if (keyIndex < room.keys.length) {
            room.keys[keyIndex] = true;
            inventory.add(room.key(keyIndex).inSlot((short) (10 + room.next(18))));
        }
        room.set(4, 3, 1, SIDE_UNKNOWN, 7111, room.painted(NBT_FACING, SIDE_Z_POS, NBT_INV_LIST, inventory, LOOT_FRONT, Loot.VILLAGE_BLACKSMITH));

        // The smeltery, in bronze, invar or steel.
        int crucibleType = room.next(3);
        room.set(14, 1, 1, SIDE_UNKNOWN, 11, OldTag.make(LOOT, Loot.VILLAGE_BLACKSMITH, NBT_FACING, SIDE_X_NEG));
        room.smooth(14, 1, 2);
        room.set(14, 1, 3, SIDE_UNKNOWN, 1102 + crucibleType, OldTag.make(NBT_FACING, SIDE_X_NEG));
        room.smooth(14, 1, 4);
        room.ingotsOrPlates(14, 1, 5, METALS);
        room.ingotsOrPlates(10, 1, 1, METALS);
        room.set(11, 1, 1, "minecraft:anvil", 3 | room.next(3) << 2);
        room.set(12, 1, 1, SIDE_UNKNOWN, 32703, OldTag.make(NBT_FACING, SIDE_Z_POS, NBT_STATE, 1 + room.next(4)));
        room.set(11, 1, 4, SIDE_UNKNOWN, 32034 + room.next(4), OldTag.make(NBT_INV_LIST, OldTag.inventory(OldStack.of(DungeonItems.TOOLS, DungeonItems.HARD_HAMMER, 1))));
        room.ingotsOrPlates(11, 1, 5, METALS);

        room.set(14, 2, 2, SIDE_UNKNOWN, 1070 + crucibleType, OldTag.make("gt.mold", Originals.MOLD_SHAPES[room.next(Originals.MOLD_SHAPES.length)]));
        room.set(14, 2, 3, SIDE_UNKNOWN, 1020 + crucibleType, OldTag.make(NBT_FACING, SIDE_X_NEG));
        room.set(14, 2, 4, SIDE_UNKNOWN, 1070 + crucibleType, OldTag.make("gt.mold", Originals.MOLD_SHAPES[room.next(Originals.MOLD_SHAPES.length)]));

        // The chemist's corner.
        String[] bottles = {"Bottle_Mercury", "Bottle_Mercury", "Bottle_Mercury", "Bottle_Glue", "Bottle_Lubricant", "Bottle_Ink"};
        String[] rarerBottles = {"Bottle_Purple_Drink", "Bottle_Holy_Water", "Bottle_Indigo"};
        int facing = DungeonBuilder.HORIZONTAL_SIDES[room.next(4)];
        OldStack[] crate = new OldStack[9];
        for (int i = 0; i < 9; i++) {
            boolean isFull = i < 6 ? room.next3in4() : room.next1in2();
            crate[i] = isFull ? DungeonItems.bottle(i < 6 ? bottles[i] : rarerBottles[i - 6], 1 + room.next(8))
                    : room.next1in2() ? DungeonItems.bottle("Bottle_Empty", 1 + room.next(8)) : null;
        }
        room.set(11, 1, 14, SIDE_UNKNOWN, 8762, OldTag.make(NBT_FACING, (byte) facing, NBT_INV_LIST, OldTag.inventory(crate)));

        room.set(13, 1, 14, SIDE_UNKNOWN, 32705, null);
        room.smooth(14, 1, 14);
        room.set(14, 1, 13, "minecraft:cauldron", room.next(4));
        room.set(14, 1, 11, SIDE_UNKNOWN, 32707, null);

        room.set(13, 2, 14, SIDE_UNKNOWN, 32730, OldTag.make(NBT_FACING, SIDE_X_POS));
        room.set(14, 2, 14, SIDE_UNKNOWN, 32716, OldTag.make(NBT_TANK, tank(WATER, 64000)));
        room.set(14, 2, 13, SIDE_UNKNOWN, 32730, OldTag.make(NBT_FACING, SIDE_Z_POS));

        room.set(14, 3, 14, SIDE_UNKNOWN, 32725, OldTag.make(NBT_FACING, SIDE_BOTTOM));

        // Barrels and bottles of drinks, or gas.
        int amount = room.next1in3() ? 32000 : 16000;
        int barrel = amount > 16000 ? 32734 : 32714;
        String[] drinks = {PURPLE_DRINK, PURPLE_DRINK, PURPLE_DRINK, VODKA, MEAD, WHISKEY, WINE};

        for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
            if (room.next2in3()) for (int k = 0; k < 3; k++) {
                String drink = room.select(drinks);
                if (room.next1in3()) {
                    OldStack bottle = DungeonItems.filledBottle(drink);
                    int bottleFacing = DungeonBuilder.HORIZONTAL_SIDES[room.next(4)];
                    OldStack[] stacks = new OldStack[9];
                    for (int s = 0; s < 9; s++) {
                        stacks[s] = room.next1in3() ? bottle.withCount(1 + room.next(4))
                                : room.next1in2() ? DungeonItems.bottle("Bottle_Empty", 1 + room.next(4)) : null;
                    }
                    room.set(1 + i, 1 + k, 12 + j, SIDE_UNKNOWN, 8762, OldTag.make(NBT_FACING, (byte) bottleFacing, NBT_INV_LIST,
                            OldTag.inventory(stacks)));
                    break;
                }
                room.set(1 + i, 1 + k, 12 + j, SIDE_UNKNOWN, barrel, OldTag.make(NBT_TANK, tank(drink, amount)));
                if (room.next1in3()) break;
            } else if (room.next2in3()) {
                switch (room.next(3)) {
                    case 0 -> room.set(1 + i, 1, 12 + j, SIDE_UNKNOWN, 32055, OldTag.make(NBT_COLOR, RED, NBT_PAINTED, true, NBT_TANK, tank(PROPANE, 8000)));
                    case 1 -> room.set(1 + i, 1, 12 + j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, LIGHT_BLUE, NBT_PAINTED, true, NBT_TANK, tank(OXYGEN, 8000)));
                    default -> room.set(1 + i, 1, 12 + j, SIDE_UNKNOWN, 32056, OldTag.make(NBT_COLOR, YELLOW, NBT_PAINTED, true, NBT_TANK, tank(HELIUM, 8000)));
                }
            }
        }
        return true;
    }

    /** A big stack of the dungeon's cobblestone, for mass storage. */
    private static OldStack stone(String rock, int amount) {
        return OldStack.of(rock, 1, amount);
    }
}
