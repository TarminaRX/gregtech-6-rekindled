package gregtech.worldgen.dungeon;

import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * One chunk of a dungeon while it is built, and the toolkit that the original's {@code DungeonData} offers its rooms. Coordinates
 * are relative to the chunk's corner on the floor of the dungeon. Everything goes to a {@link DungeonCanvas}, in the original's
 * own words.
 */
public final class DungeonRoom {
    static final int COBBLESTONE = 1, MOSSY_COBBLESTONE = 2, BRICKS = 3, CHISELED = 6, SMOOTH = 7, REDSTONE_BRICKS = 9, TILES = 10,
            SMALL_TILES = 11, SMALL_BRICKS = 12;
    static final byte SIDE_BOTTOM = 0, SIDE_TOP = 1, SIDE_Z_NEG = 2, SIDE_Z_POS = 3, SIDE_X_NEG = 4, SIDE_X_POS = 5, SIDE_UNKNOWN = 6;
    static final String NBT_COLOR = "gt.color", NBT_PAINTED = "gt.painted", NBT_KEY = "gt.key", NBT_MODE = "gt.mode", NBT_STATE = "gt.state",
            NBT_FACING = "gt.facing", NBT_CONNECTION = "gt.connection", NBT_VALUE = "gt.value", NBT_ACTIVE_ENERGY = "gt.active.energy",
            NBT_INV_LIST = "gt.invlist", NBT_TANK = "gt.tank", LOOT = "gt.dungeonloot", LOOT_FRONT = "gt.dungeonloot.front",
            LOOT_BACK = "gt.dungeonloot.back";
    static final int RED = Originals.DYES[1], YELLOW = Originals.DYES[11], LIGHT_BLUE = Originals.DYES[12];
    static final int ZPM = 14999, INGOTS = 32084, PLATES = 32085, GEM_PLATES = 32086, COIN = 32700, CUP = 32739;

    final Dungeon dungeon;
    final int roomX, roomZ, connectionCount;
    /** The chunk's corner, with y on the floor. */
    final int x, y, z;
    /** Of the room's own numbers. */
    final long seed;
    final Random random;
    /** Stands in for the original's generator without a seed. */
    final Random chance;
    final boolean[] keys;
    final Set<String> tags;
    final DungeonCanvas canvas;
    /** Pillars below rooms draw from this, so that what lies below cannot change the room. */
    final Random pillarRandom;
    final BedrockVein vein;
    /** Whether to use blocks that only mods brought to 1.7.10, which the original takes when they are there. */
    final boolean newerBlocks;

    /** Gives pillars below rooms numbers of their own. */
    private static final long PILLAR = 0x70696C6C6172L;

    /**
     * @param seed           of the room's own numbers
     * @param chanceSeed     of the numbers that the original took from its generator without a seed
     * @param separatePillar whether a pillar below gets numbers of its own. The original's do not, but then what lies below would
     *                       decide which key lies where in the room, and that must be known before anything below exists
     */
    DungeonRoom(Dungeon dungeon, int roomX, int roomZ, long seed, long chanceSeed, boolean[] keys, Set<String> tags, DungeonCanvas canvas,
                DungeonBuilder.Options options, boolean separatePillar) {
        this.dungeon = dungeon;
        this.roomX = roomX;
        this.roomZ = roomZ;
        this.connectionCount = dungeon.connections(roomX, roomZ);
        this.x = dungeon.originX() + roomX * 16;
        this.y = dungeon.y();
        this.z = dungeon.originZ() + roomZ * 16;
        this.seed = seed;
        this.random = new Random(seed);
        this.chance = new Random(chanceSeed);
        this.keys = keys;
        this.tags = tags;
        this.canvas = canvas;
        this.pillarRandom = separatePillar ? new Random(seed ^ PILLAR) : random;
        this.vein = options.vein();
        this.newerBlocks = options.newerBlocks();
    }

    // The neighbours

    byte cell(int offsetX, int offsetZ) {
        return dungeon.layout()[roomX + offsetX][roomZ + offsetZ];
    }

    boolean isOpen(int offsetX, int offsetZ) {
        return cell(offsetX, offsetZ) != 0;
    }

    /** The original's y 0, where its bedrock was, seen from the floor. */
    int bottom() {
        return canvas.bottom() - y;
    }

    // What is there before

    boolean isLiquid(int x, int y, int z) {
        return canvas.isLiquid(this.x + x, this.y + y, this.z + z);
    }

    boolean canSeeSky(int x, int y, int z) {
        return canvas.canSeeSky(this.x + x, this.y + y, this.z + z);
    }

    // Random numbers

    int next(int bound) {
        return random.nextInt(bound);
    }

    int nextStack() {
        return 1 + random.nextInt(64);
    }

    int nextMetaA() {
        return next1in3() ? dungeon.color() : next(16);
    }

    boolean next1in2() {return random.nextBoolean();}
    boolean next1in3() {return next(3) < 1;}
    boolean next1in4() {return next(4) < 1;}
    boolean next1in6() {return next(6) < 1;}
    boolean next1in8() {return next(8) < 1;}
    boolean next2in3() {return next(3) < 2;}
    boolean next3in4() {return next(4) < 3;}

    /** The original's {@code UT.Code.select}: a pick that its generator without a seed makes. */
    @SafeVarargs
    final <T> T select(T... choices) {
        return choices[chance.nextInt(choices.length)];
    }

    /** {@code UT.Code.select} of a Hexorium monolith, which only uses up a number without that mod. */
    void selectHexorium() {
        chance.nextInt(Originals.HEXORIUM_MONOLITHS);
    }

    // Rocks of the dungeon: the secondary one on the middle height of walls

    String stone(int y) {
        return y == 2 ? dungeon.secondary() : dungeon.primary();
    }

    String slab(boolean isPrimary, int side) {
        return (isPrimary ? dungeon.primary() : dungeon.secondary()) + ".slab." + side;
    }

    void stone(int x, int y, int z, int shape) {
        set(x, y, z, stone(y), shape);
    }

    void slab(int x, int y, int z, int side, int shape) {
        set(x, y, z, slab(y != 2, side), shape);
    }

    void bricks(int x, int y, int z) {stone(x, y, z, BRICKS + next(3));}
    void cobbles(int x, int y, int z) {stone(x, y, z, COBBLESTONE + next(2));}
    void cobble(int x, int y, int z) {stone(x, y, z, COBBLESTONE);}
    void mossycobble(int x, int y, int z) {stone(x, y, z, MOSSY_COBBLESTONE);}
    void redstoned(int x, int y, int z) {stone(x, y, z, REDSTONE_BRICKS);}
    void chiseled(int x, int y, int z) {stone(x, y, z, CHISELED);}
    void tiles(int x, int y, int z) {stone(x, y, z, TILES);}
    void smalltiles(int x, int y, int z) {stone(x, y, z, SMALL_TILES);}
    void smooth(int x, int y, int z) {stone(x, y, z, SMOOTH);}

    void bricksSlab(int x, int y, int z, int side) {slab(x, y, z, side, BRICKS + next(3));}
    void smoothSlab(int x, int y, int z, int side) {slab(x, y, z, side, SMOOTH);}
    void tilesSlab(int x, int y, int z, int side) {slab(x, y, z, side, TILES);}

    void air(int x, int y, int z) {set(x, y, z, "minecraft:air", 0);}
    void glassglow(int x, int y, int z) {set(x, y, z, Originals.GLOW_GLASS, dungeon.color());}
    void colored(int x, int y, int z) {set(x, y, z, Originals.CONCRETE, dungeon.color());}

    /** @param redstoneBelowOrAbove where to put redstone bricks that light it, or 0 for an unlit lamp */
    void lamp(int x, int y, int z, int redstoneBelowOrAbove) {
        if (redstoneBelowOrAbove != 0) redstoned(x, y + redstoneBelowOrAbove, z);
        set(x, y, z, redstoneBelowOrAbove == 0 ? "minecraft:redstone_lamp" : "minecraft:lit_redstone_lamp", 0);
    }

    void coins(int x, int y, int z) {
        OldTag coin = OldTag.make("gt.material", dungeon.coinMaterial());
        for (int i = 0; i < 16; i++) coin.put("gt.coin.stacksize." + i, (byte) (next1in3() ? next(8) : 0));
        coin.put("gt.coin.stacksize." + next(16), (byte) (1 + next(8)));
        set(x, y, z, SIDE_UNKNOWN, COIN, coin);
    }

    // Placing

    void set(int x, int y, int z, String block, int meta) {
        canvas.set(this.x + x, this.y + y, this.z + z, block == null ? OldPlacement.AIR : OldPlacement.block(block, meta));
    }

    void set(int x, int y, int z, String block) {
        set(x, y, z, block, 0);
    }

    void set(int x, int y, int z, int machine) {
        set(x, y, z, SIDE_UNKNOWN, machine, null);
    }

    void set(int x, int y, int z, int side, int machine, OldTag data) {
        canvas.set(this.x + x, this.y + y, this.z + z, new OldPlacement.Machine(machine, side, data == null ? new OldTag() : data.copy()));
    }

    void set(int x, int y, int z, int machine, OldTag data) {
        set(x, y, z, SIDE_UNKNOWN, machine, data);
    }

    /** One of two blocks, where null stands for a block of a mod that is not there. */
    void set(int x, int y, int z, String block1, int meta1, String block2, int meta2) {
        if (block1 == null) {set(x, y, z, block2, meta2); return;}
        if (block2 == null) {set(x, y, z, block1, meta1); return;}
        if (next(2) == 0) set(x, y, z, block1, meta1); else set(x, y, z, block2, meta2);
    }

    void set(int x, int y, int z, String block1, int meta1, String block2, int meta2, String block3, int meta3) {
        if (block1 == null) {set(x, y, z, block2, meta2, block3, meta3); return;}
        if (block2 == null) {set(x, y, z, block1, meta1, block3, meta3); return;}
        if (block3 == null) {set(x, y, z, block1, meta1, block2, meta2); return;}
        switch (next(3)) {
            case 0 -> set(x, y, z, block1, meta1);
            case 1 -> set(x, y, z, block2, meta2);
            default -> set(x, y, z, block3, meta3);
        }
    }

    /** A block made of one of these materials, such as a crate. */
    void setMaterial(String block, int x, int y, int z, List<String> materials) {
        canvas.set(this.x + x, this.y + y, this.z + z, new OldPlacement.MaterialBlock(block, materials.get(next(materials.size()))));
    }

    void setMaterial(String block, int x, int y, int z, String material) {
        canvas.set(this.x + x, this.y + y, this.z + z, new OldPlacement.MaterialBlock(block, material));
    }

    void setMaterial(String[] blocks, int x, int y, int z, List<String> materials) {
        String block = blocks[next(blocks.length)];
        setMaterial(block, x, y, z, materials);
    }

    /** Obsidian. The mods that the original would take others from are not there, but it still picks one of two. */
    void obsidian(int x, int y, int z) {
        next(2);
        set(x, y, z, "minecraft:obsidian", 0);
    }

    void flower(int x, int y, int z) {
        switch (next(3)) {
            case 0 -> {set(x, y, z, Originals.FLOWERS_A, next(Originals.FLOWERS_A_KINDS)); return;}
            case 1 -> {set(x, y, z, Originals.FLOWERS_B, next(Originals.FLOWERS_B_KINDS)); return;}
            default -> {}
        }
        setTile(x, y, z, Originals.FLOWERS.get(next(Originals.FLOWERS.size())));
    }

    private void setTile(int x, int y, int z, String tile) {
        int separator = tile.lastIndexOf(':');
        set(x, y, z, tile.substring(0, separator), Integer.parseInt(tile.substring(separator + 1)));
    }

    void ingotsOrPlates(int x, int y, int z, List<String> materials) {
        OldStack ingot = OldStack.material("ingot", materials.get(next(materials.size())), nextStack());
        OldStack plate = OldStack.material("plate", materials.get(next(materials.size())), nextStack());
        if (next1in2()) set(x, y, z, PLATES, OldTag.make(NBT_VALUE, plate));
        else set(x, y, z, INGOTS, OldTag.make(NBT_VALUE, ingot));
    }

    void shelf(int x, int y, int z, int machine, int facing, String lootFront) {
        set(x, y, z, machine, OldTag.make(NBT_FACING, (byte) facing, LOOT_FRONT, lootFront));
    }

    /** A shelf with treasure of one of these kinds, picked by the generator without a seed. */
    void shelf(int x, int y, int z, int machine, int facing, String[] lootFront, List<Object> inventory) {
        set(x, y, z, machine, OldTag.make(NBT_FACING, (byte) facing, LOOT_FRONT, select(lootFront), NBT_INV_LIST, inventory));
    }

    boolean zpm(int x, int y, int z) {
        set(x, y, z, ZPM, OldTag.make(NBT_ACTIVE_ENERGY, next2in3()));
        return true;
    }

    /** A painted cup, with a quarter of a bucket of something in it, or nothing. */
    void cup(int x, int y, int z, String fluid) {
        OldTag data = OldTag.make(NBT_COLOR, Originals.DYES[dungeon.color()], NBT_PAINTED, true);
        if (fluid != null) data.put(NBT_TANK, tank(fluid, 250));
        set(x, y, z, CUP, data);
    }

    /** Where the original would put a monolith of Hexorium from another mod half of the time. It picks which one either way. */
    void cupOrMonolith(int x, int y, int z, String fluid) {
        next1in2();
        cup(x, y, z, fluid);
    }

    static OldTag tank(String fluid, int amount) {
        return OldTag.make("Amount", amount, "FluidName", fluid);
    }

    /** A flower pot with something growing in it. */
    void pot(int x, int y, int z) {
        String tile = Originals.POT_FLOWERS.get(next(Originals.POT_FLOWERS.size()));
        String plant;
        if (next1in2()) plant = tile;
        else if (next1in2()) plant = Originals.FLOWERS_A + ":" + next(Originals.FLOWERS_A_KINDS);
        else plant = Originals.FLOWERS_B + ":" + next(Originals.FLOWERS_B_KINDS);
        canvas.set(this.x + x, this.y + y, this.z + z, new OldPlacement.Pot(plant));
    }

    /** A painted machine, as so many of them are in dungeons. */
    OldTag painted(Object... pairs) {
        OldTag data = OldTag.make(NBT_COLOR, Originals.DYES[dungeon.color()], NBT_PAINTED, true);
        for (int i = 1; i < pairs.length; i += 2) data.put(pairs[i - 1].toString(), pairs[i]);
        return data;
    }

    OldStack key(int index) {
        return dungeon.keyItems()[index];
    }

    OldTag.KeyNumber keyNumber(int index) {
        return new OldTag.KeyNumber(index);
    }
}
