package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.OreBlockType;
import gregtech.block.OreKind;
import gregtech.block.ground.ClayBlock;
import gregtech.block.ground.DyedGrassBlock;
import gregtech.block.ground.LooseGroundBlock;
import gregtech.block.ground.SoftGroundBlock;
import gregtech.item.DescribedItem;
import gregtech.item.MaterialBlockItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Ground that one digs up: mud, clay, turf, black sand and dyed grass, and the crystals that hang in the nether.
 * {@code import_ground_textures.py} reads the paths and texture names below.
 */
public final class GTGround {
    private static final String DIGGABLES = GregTech.MOD_ID + ":gt.block.diggable";
    private static final String SANDS = GregTech.MOD_ID + ":gt.block.sands";
    private static final String GRASS = GregTech.MOD_ID + ":gt.block.grass";
    private static final String CRYSTALS = GregTech.MOD_ID + ":gt.block.crystalores";
    private static final String FOOD = GregTech.MOD_ID + ":gt.multiitem.food";

    private static final String DUST_BLOCK = "blockDust";

    private static final float DIRT = 0.5F;
    private static final float GRASS_STRENGTH = 0.6F;
    private static final float GLOWSTONE = 0.3F;

    /** What the block looks like and drops. */
    public enum Kind {CLAY, SOFT, SAND, GRASS, CRYSTAL}

    /**
     * @param oldName  name in the original
     * @param meta     damage value in the original
     * @param material what it consists of in the original, or null
     */
    public record Ground(Kind kind, String oldName, int meta, String name, @Nullable String material, DeferredBlock<Block> block) implements ItemLike {
        @Override
        public Item asItem() {
            return block.asItem();
        }
    }

    /** @param tooltip what the original says about it, or empty */
    public record Ball(int meta, String name, String tooltip, @Nullable String material, DeferredItem<Item> item) implements ItemLike {
        @Override
        public Item asItem() {
            return item.get();
        }
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final List<Ground> ALL = new ArrayList<>();
    private static final Map<Ground, Ball> BALLS = new HashMap<>();

    public static final Ground MUD = soft(0, "mud", "Mud", null, MapColor.TERRACOTTA_BROWN); // MUD
    public static final Ground BROWN_CLAY = clay(1, "brown_clay", "Brown Clay", "ClayBrown", MapColor.COLOR_BROWN); // CLAY_BROWN
    public static final Ground TURF = soft(2, "turf", "Turf", "Peat", MapColor.COLOR_BROWN); // TURF
    public static final Ground RED_CLAY = clay(3, "red_clay", "Red Clay", "ClayRed", MapColor.COLOR_RED); // CLAY_RED
    public static final Ground YELLOW_CLAY = clay(4, "yellow_clay", "Yellow Clay", "Bentonite", MapColor.COLOR_YELLOW); // CLAY_YELLOW
    public static final Ground BLUE_CLAY = clay(5, "blue_clay", "Blue Clay", "Palygorskite", MapColor.COLOR_BLUE); // CLAY_BLUE
    public static final Ground WHITE_CLAY = clay(6, "white_clay", "White Clay", "Kaolinite", MapColor.SNOW); // CLAY_WHITE
    /** In the order of their damage values, which the noise of the world chooses from. */
    public static final List<Ground> BLACK_SANDS = List.of(
            sand(0, "black_sand", "Black Sand", "Magnetite"), // SAND_MAGNETITE
            sand(1, "basaltic_black_sand", "Basaltic Black Sand", "BasalticMineralSand"), // SAND_BASALT_MAGNETITE
            sand(2, "granitic_black_sand", "Granitic Black Sand", "GraniticMineralSand")); // SAND_GRANITE_MAGNETITE
    /** Medium, light, dark and three withered ones, with the dye that makes them. */
    public static final Map<DyeColor, Ground> GRASSES = grasses();
    /** In the order of their damage values, which the noise of the nether chooses from. */
    public static final List<Ground> CRYSTAL_ORES = crystals("Arsenopyrite", "Chalcopyrite", "Cinnabar", "Cobaltite", "Galena", "Kesterite",
            "Molybdenite", "Pyrite", "Sphalerite", "Stannite", "Stibnite", "Tetrahedrite");

    static {
        ball(MUD, 12300, "mud_ball", "Mud", "");
        ball(BROWN_CLAY, 12310, "clay_ball/brown", "Brown Clay", "Contains small amounts of Lithium");
        ball(RED_CLAY, 12311, "clay_ball/red", "Red Clay", "Perfectly Balanced With No Exploits!");
        ball(YELLOW_CLAY, 12312, "clay_ball/yellow", "Yellow Clay", "Bentonite Clay");
        ball(BLUE_CLAY, 12313, "clay_ball/blue", "Blue Clay", "Palygorskite Clay / Fullers Earth");
        ball(WHITE_CLAY, 12314, "clay_ball/white", "White Clay", "Kaolinite Clay / Porcelain Clay");
    }

    private GTGround() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(GTGround::addToCreativeTab);
    }

    public static List<Ground> all() {
        return Collections.unmodifiableList(ALL);
    }

    /** What mud and clay fall apart into, four pieces for a block. */
    public static Map<Ground, Ball> balls() {
        return Collections.unmodifiableMap(BALLS);
    }

    /** Black sand is what nine piles of its dust are pressed into. */
    static Optional<Item> find(MaterialForm form, Material material) {
        if (!form.name().equals(DUST_BLOCK)) return Optional.empty();
        return BLACK_SANDS.stream().filter(sand -> material.name().equals(sand.material)).findFirst().map(Ground::asItem);
    }

    /** All items by their names and damage values in the original. */
    public static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        ALL.forEach(ground -> items.computeIfAbsent(ground.oldName, name -> new HashMap<>()).put(ground.meta, ground.asItem()));
        BALLS.values().forEach(ball -> items.computeIfAbsent(FOOD, name -> new HashMap<>()).put(ball.meta, ball.asItem()));
        return items;
    }

    /** The original keeps many different things under one name, of which other classes have some. */
    static Map<Integer, Item> join(Map<Integer, Item> first, Map<Integer, Item> second) {
        Map<Integer, Item> all = new HashMap<>(first);
        all.putAll(second);
        return all;
    }

    public static boolean isCrystal(BlockState state) {
        return Lookup.CRYSTALS.contains(state.getBlock());
    }

    /** Whether dirty water can soak into it, or already has. */
    public static boolean isSoftGround(BlockState state) {
        return Lookup.SOFT.contains(state.getBlock());
    }

    /** What dirty water turns a block into, or null if it stays as it is. Ores in sand become ores in mud, if there are any. */
    public static @Nullable BlockState asMud(BlockState state) {
        return Lookup.MUD.get(state.getBlock());
    }

    /** Looked up late, because all blocks have to be there. */
    private static final class Lookup {
        private static final Set<String> SANDY = Set.of("sand", "red_sand");
        private static final String MUDDY = "mud";
        static final Map<Block, BlockState> MUD = new IdentityHashMap<>();
        static final Set<Block> SOFT = new HashSet<>();
        static final Set<Block> CRYSTALS = CRYSTAL_ORES.stream().map(crystal -> crystal.block.get()).collect(Collectors.toSet());

        static {
            for (Block block : List.of(Blocks.SAND, Blocks.RED_SAND, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.GRASS_BLOCK,
                    Blocks.MYCELIUM, Blocks.ROOTED_DIRT)) MUD.put(block, GTGround.MUD.block.get().defaultBlockState());
            ALL.stream().filter(ground -> ground.kind != Kind.CRYSTAL).forEach(ground -> SOFT.add(ground.block.get()));
            Map<OreKind, Map<Material, DeferredBlock<Block>>> inMud = new HashMap<>();
            GTOreBlocks.all().forEach((type, ores) -> {
                if (type.host().equals(MUDDY)) inMud.put(type.kind(), ores);
            });
            for (Map.Entry<OreBlockType, Map<Material, DeferredBlock<Block>>> ores : GTOreBlocks.all().entrySet()) {
                if (ores.getKey().host().equals(MUDDY)) ores.getValue().values().forEach(ore -> SOFT.add(ore.get()));
                if (!SANDY.contains(ores.getKey().host())) continue;
                Map<Material, DeferredBlock<Block>> muddy = inMud.getOrDefault(ores.getKey().kind(), Map.of());
                ores.getValue().forEach((material, ore) -> {
                    SOFT.add(ore.get());
                    if (muddy.containsKey(material)) MUD.put(ore.get(), muddy.get(material).get().defaultBlockState());
                });
            }
            SOFT.addAll(MUD.keySet());
        }
    }

    private static Ground soft(int meta, String path, String name, @Nullable String material, MapColor color) {
        return ground(Kind.SOFT, DIGGABLES, meta, "ground/" + path, name, material,
                SoftGroundBlock::new, BlockBehaviour.Properties.of().mapColor(color).strength(DIRT).sound(SoundType.GRAVEL));
    }

    private static Ground clay(int meta, String path, String name, String material, MapColor color) {
        return ground(Kind.CLAY, DIGGABLES, meta, "ground/" + path, name, material,
                ClayBlock::new, BlockBehaviour.Properties.of().mapColor(color).strength(DIRT).sound(SoundType.GRAVEL));
    }

    private static Ground sand(int meta, String path, String name, String material) {
        return ground(Kind.SAND, SANDS, meta, "ground/" + path, name, material,
                LooseGroundBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(DIRT).sound(SoundType.SAND));
    }

    private static Map<DyeColor, Ground> grasses() {
        Map<DyeColor, Ground> grasses = new LinkedHashMap<>();
        List<DyeColor> dyes = List.of(DyeColor.GREEN, DyeColor.LIME, DyeColor.BLACK, DyeColor.LIGHT_GRAY, DyeColor.YELLOW, DyeColor.BROWN);
        List<String> looks = List.of("medium", "light", "dark", "normal", "yellow", "brown");
        for (int meta = 0; meta < dyes.size(); meta++) {
            grasses.put(dyes.get(meta), ground(Kind.GRASS, GRASS, meta, "dyed_grass/" + looks.get(meta), "Grass", null, DyedGrassBlock::new,
                    BlockBehaviour.Properties.of().mapColor(dyes.get(meta)).strength(GRASS_STRENGTH).sound(SoundType.GRASS)
                            .isValidSpawn((state, level, pos, type) -> false)));
        }
        return Collections.unmodifiableMap(grasses);
    }

    private static List<Ground> crystals(String... materials) {
        List<Ground> crystals = new ArrayList<>();
        for (int meta = 0; meta < materials.length; meta++) {
            crystals.add(ground(Kind.CRYSTAL, CRYSTALS, meta, "crystal_ore/" + ResourceNames.toSnakeCase(materials[meta]),
                    materials[meta] + " Crystal", materials[meta], properties -> new DropExperienceBlock(UniformInt.of(3, 6), properties),
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(GLOWSTONE).sound(SoundType.GLASS)));
        }
        return Collections.unmodifiableList(crystals);
    }

    private static Ground ground(Kind kind, String oldName, int meta, String path, String name, @Nullable String material,
                                 Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        DeferredBlock<Block> block = BLOCKS.register(path, () -> factory.apply(properties));
        // Machines treat black sand as a block of dust, and crystals as dense ore.
        String form = kind == Kind.SAND ? DUST_BLOCK : kind == Kind.CRYSTAL ? "oreDense" : null;
        if (form == null) ITEMS.registerSimpleBlockItem(block);
        else ITEMS.register(path, () -> new MaterialBlockItem(block.get(), MaterialCatalog.get().form(form), MaterialCatalog.get().material(material), Item.DEFAULT_MAX_STACK_SIZE));
        Ground ground = new Ground(kind, oldName, meta, name, material, block);
        ALL.add(ground);
        return ground;
    }

    private static void ball(Ground ground, int meta, String path, String name, String tooltip) {
        BALLS.put(ground, new Ball(meta, name, tooltip, ground.material, ITEMS.register(path, () -> tooltip.isEmpty() ? new Item(new Item.Properties()) : new DescribedItem())));
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) ALL.forEach(event::accept);
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) BALLS.values().forEach(event::accept);
    }
}
