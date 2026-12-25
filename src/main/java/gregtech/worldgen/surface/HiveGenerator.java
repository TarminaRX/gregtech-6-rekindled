package gregtech.worldgen.surface;

import gregtech.bee.BeeFamily;
import gregtech.bee.BeeKind;
import gregtech.bee.BeeStacks;
import gregtech.bee.BeeStage;
import gregtech.bee.FlowerSearch;
import gregtech.bee.Genes;
import gregtech.bee.HiveBlockEntity;
import gregtech.bee.HiveClimate;
import gregtech.block.RockShape;
import gregtech.registry.GTBees;
import gregtech.registry.GTRocks;
import gregtech.worldgen.OldBiomes;
import gregtech.worldgen.SeededGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Hives of bumblebees: in the walls of caves, under overhangs, and in the ground of the Nether and the End. One place is tried in every chunk.
 *
 * <p>The original has ten of these, one for each dimension that it knows. The other seven belong to dimensions of other mods.
 */
public final class HiveGenerator implements SeededGenerator {
    public static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenHives";

    /** What the hives of a family look like. */
    private enum Look {
        BUFF(BeeFamily.NORMAL, 0xFFDD99), BROWN(BeeFamily.NORMAL, 0x604000), LIGHT_BLUE(BeeFamily.WATER, 0x8080FF), PURPLE(BeeFamily.MAGIC, 0x800080),
        BLACK(BeeFamily.NETHER, 0x202020), DARK_RED(BeeFamily.NETHER, 0xAA0000), TEAL(BeeFamily.END, 0x00AAAA), LIGHT_GRAY(BeeFamily.ROCK, 0xC0C0C0),
        GREEN(BeeFamily.JUNGLE, 0x00FF00), WHITE(BeeFamily.FROZEN, 0xFFFFFF), PINK(BeeFamily.SHROOM, 0xFFC0C0), YELLOW(BeeFamily.SANDY, 0xFFFF00),
        RED(BeeFamily.SANDY, 0xFF0000);

        private final BeeFamily family;
        private final int color;

        Look(BeeFamily family, int color) {
            this.family = family;
            this.color = color;
        }
    }

    /** Groups of biomes in the order in which they count, with the names that the original knows them by. */
    private enum Home {
        MAGICAL(Look.PURPLE, "magical forest", "eldritch", "enchanted forest", "mystic grove", "alfheim", "tainted land", "eerie", "wyvernbiome", "ominous woods"),
        VOLCANIC(Look.BLACK, "fire swamp", "volcano", "volcano island", "volcanic desert"),
        END(Look.TEAL, "sky"),
        NETHER(Look.DARK_RED, "hell", "ruptured chasm", "abyssal shadowland", "crystalline crag", "basalt deltas", "crimson forest", "soul sand valley",
                "warped forest", "foxfire swamp"),
        SHROOM(Look.PINK, "mushroomisland", "mushroomislandshore", "fungal forest", "mushroom forest", "deep mushroom forest"),
        WATER(Look.LIGHT_BLUE, "ocean", "frozenocean", "deep ocean", "beach", "cold beach", "stone beach", "mushroomislandshore", "coral reef", "kelp forest",
                "mangrove", "ocean oil field", "improved oceans", "tropical ocean", "rwg_oceanice", "rwg_oceancold", "rwg_oceantemperate", "rwg_oceanhot",
                "rwg_oceanwet", "rwg_oceanoasis", "ice ocean", "cold ocean", "temperate ocean", "hot ocean", "wet ocean", "ocean oasis", "tropical beach",
                "tropical lake", "twilight lake", "lake", "oasis", "woodland lake", "woodland lake edge", "ephemeral lake", "ephemeral lake edge"),
        JUNGLE(Look.GREEN, "jungle", "junglehills", "jungleedge", "undergound jungle", "jungle island", "extreme jungle", "mini jungle", "rainforest hills",
                "jungle (rwg)"),
        FROZEN(Look.WHITE, "ice plains", "ice mountains", "cold taiga", "cold taiga hills", "frozenriver", "snow island", "ice plains spikes", "ice wasteland",
                "frost forest", "snowy rainforest", "snow forest", "snowy forest", "snow desert", "twilight glacier", "alpine", "glacier", "tundra",
                "snowy desert", "snowy plateau", "snowy ranges", "snowy wastelands", "polar desert", "ice sheet", "frozen archipelago", "alpine mountains",
                "alpine mountains edge", "alpine tundra", "rwg_riverice", "ice river", "ice ocean");

        private final Look look;
        private final Set<String> names;

        Home(Look look, String... names) {
            this.look = look;
            this.names = Set.of(names);
        }

        /** There is a mutated variant of each, called M. */
        private boolean hasAny(Collection<String> biomes) {
            return biomes.stream().anyMatch(biome -> names.contains(biome.endsWith(" m") ? biome.substring(0, biome.length() - 2) : biome));
        }
    }

    private static final int CHUNK = 16;
    private static final int NETHER = -1;
    private static final int THE_END = 1;
    private static final int LOWEST = 16;
    private static final int HIGHEST = 128;
    private static final int LOWEST_IN_ROCK = 8;
    private static final int HIGHEST_IN_ROCK = 28;
    /** Where the original stops to look for the ground. */
    private static final int LOWEST_GROUND = 2;
    private static final int COMBS = 10;
    private static final int COVER_ABOVE = 5;
    private static final List<Direction> BESIDE_AND_BELOW = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN);

    private final String name;

    public HiveGenerator(String name) {
        this.name = name;
    }

    /** Needs the blocks of this mod. */
    private static final class Rocks {
        static final Set<Block> PLAIN = GTRocks.rocks().values().stream().map(shapes -> (Block) shapes.get(RockShape.STONE).get())
                .collect(Collectors.toUnmodifiableSet());
        /** Bricks and cobblestone of the original's rocks, which are the work of somebody. */
        static final Set<Block> WORKED = GTRocks.rocks().values().stream().flatMap(shapes -> Arrays.stream(RockShape.values())
                .filter(shape -> shape != RockShape.STONE).map(shape -> (Block) shapes.get(shape).get())).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void generate(Site site) {
        Random random = site.random();
        BlockPos column = new BlockPos(site.chunk().getMinBlockX() + random.nextInt(CHUNK), 0, site.chunk().getMinBlockZ() + random.nextInt(CHUNK));
        switch (site.dimension()) {
            case NETHER -> inNetherrack(site, column.atY(LOWEST + random.nextInt(96)));
            case THE_END -> inEndStone(site, column);
            default -> {
                inRock(site, column);
                underGround(site, column);
            }
        }
    }

    private static void inNetherrack(Site site, BlockPos pos) {
        if (site.level().getBlockState(pos).is(Blocks.NETHERRACK) && isInWall(site.level(), pos)) place(site, pos, Look.DARK_RED);
    }

    private static void inEndStone(Site site, BlockPos column) {
        if (site.random().nextInt(3) > 0) return;
        // The original stops at the first wet place.
        for (int y = LOWEST; y < HIGHEST; y++) {
            BlockPos pos = column.atY(y);
            if (!site.level().getBlockState(pos).is(Blocks.END_STONE)) continue;
            if (isWet(site.level(), pos)) return;
            if (!isInWall(site.level(), pos)) continue;
            place(site, pos, Look.TEAL);
            return;
        }
    }

    private static void inRock(Site site, BlockPos column) {
        for (int y = LOWEST_IN_ROCK; y < HIGHEST_IN_ROCK; y++) {
            BlockPos pos = column.atY(y);
            if (!isRock(site.level().getBlockState(pos)) || !isInWall(site.level(), pos)) continue;
            place(site, pos, Look.LIGHT_GRAY);
            return;
        }
    }

    /** Below the highest full block, if there is open space beside or below that place. */
    private static void underGround(Site site, BlockPos column) {
        WorldGenLevel level = site.level();
        for (int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()); y > LOWEST_GROUND; y--) {
            BlockPos pos = column.atY(y);
            BlockState contact = level.getBlockState(pos);
            if (contact.isAir()) continue;
            if (!contact.getFluidState().isEmpty() && contact.getCollisionShape(level, pos).isEmpty() || Rocks.WORKED.contains(contact.getBlock())) return;
            if (!Surface.isFull(contact) || contact.is(BlockTags.LEAVES) || contact.is(BlockTags.LOGS) || contact.is(BlockTags.PLANKS)
                    || contact.is(BlockTags.ICE)) continue;
            BlockPos below = pos.below();
            for (Direction side : BESIDE_AND_BELOW) {
                BlockState neighbour = level.getBlockState(below.relative(side));
                if (!neighbour.getCollisionShape(level, below.relative(side)).isEmpty()) continue;
                place(site, below, lookBelow(contact, neighbour, site.biomes()));
                return;
            }
            return;
        }
    }

    private static Look lookBelow(BlockState contact, BlockState neighbour, Set<String> biomes) {
        if (FlowerSearch.isWater(neighbour)) return Look.LIGHT_BLUE;
        for (Home home : Home.values()) if (home.hasAny(biomes)) return home.look;
        if (contact.is(Blocks.MYCELIUM)) return Look.PINK;
        if (contact.is(Blocks.RED_SAND)) return Look.RED;
        // Gravel is a kind of sand here, as in the original.
        if (contact.is(Blocks.SANDSTONE) || Surface.isSand(contact)) return Look.YELLOW;
        if (contact.is(Blocks.GRASS_BLOCK)) return Look.BUFF;
        if (Surface.isSoil(contact)) return Look.BROWN;
        // Nobody finds a magical biome without other mods, so everything else is for them.
        return Surface.isRock(contact) ? Look.LIGHT_GRAY : Look.PURPLE;
    }

    private static boolean isRock(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.SANDSTONE) || state.is(Blocks.OBSIDIAN) || Rocks.PLAIN.contains(state.getBlock());
    }

    /** Closed on five sides, dry, and open on the sixth. */
    private static boolean isInWall(WorldGenLevel level, BlockPos pos) {
        if (isWet(level, pos)) return false;
        int closed = 0;
        for (Direction side : Direction.values()) if (isClosed(level.getBlockState(pos.relative(side)))) closed++;
        return closed == Direction.values().length - 1;
    }

    private static boolean isWet(WorldGenLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) if (!level.getFluidState(pos.relative(side)).isEmpty()) return true;
        return false;
    }

    private static boolean isClosed(BlockState state) {
        return Surface.isFull(state) && !state.is(BlockTags.LEAVES);
    }

    /** Combs, one princess and her drones, who all like the place that they come from. */
    private static void place(Site site, BlockPos pos, Look look) {
        WorldGenLevel level = site.level();
        HiveClimate climate = HiveClimate.at(level, pos);
        boolean seesSky = level.dimensionType().hasSkyLight()
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() + COVER_ABOVE;
        boolean isNightActive;
        if (site.dimension() == NETHER || site.dimension() == THE_END) {
            isNightActive = !HiveClimate.isDay(level.getLevel());
        } else {
            Set<String> names = level.getBiome(pos).unwrapKey().map(OldBiomes::namesOf).orElse(Set.of());
            isNightActive = OldBiomeGroup.DESERT.hasAny(names) || OldBiomeGroup.MESA.hasAny(names);
        }
        Genes genes = Genes.wild(new Genes.Home(climate.temperature(), climate.humidity(), seesSky, !isNightActive, isNightActive), site.random());
        BeeKind kind = BeeKind.first(look.family);
        level.setBlock(pos, GTBees.HIVE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        if (!(level.getBlockEntity(pos) instanceof HiveBlockEntity hive)) return;
        hive.settle(look.color, List.of(new ItemStack(GTBees.comb(look.family.comb()), Math.ceilDiv(genes.workForce() * COMBS, Genes.CERTAIN)),
                BeeStacks.create(kind, BeeStage.PRINCESS, 1, genes), BeeStacks.create(kind, BeeStage.DRONE, genes.offspring(), genes)));
    }
}
