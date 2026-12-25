package gregtech.config;

import gregtech.GregTech;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;

import java.util.List;

/**
 * The settings of the original that mean something without other mods, under their original categories and keys. Their defaults are the
 * original's, so a new world plays exactly as it did before they existed. {@code package-info.java} lists what is left out and why.
 *
 * <ul>
 * <li>{@link Startup}, {@link WorldgenSettings} and {@link MaterialSettings} are read once, before anything is registered: recipes,
 * materials, ores and world generation follow from them. Every player of a server needs the same files, as with the original.
 * <li>{@link Server} belongs to a world and is sent to everybody who joins it.
 * <li>{@link Client} only changes what one player sees.
 * </ul>
 */
public final class GTConfig {
    /** Tests run in several processes that share a folder, and have to see the defaults whatever an earlier run left there. */
    private static final String WITHOUT_FILES = "gregtech.withoutSettingsFiles";

    private GTConfig() {}

    /** Registers all files. Has to come first, because registering blocks and items already reads the startup files. */
    public static void register() {
        if (Boolean.getBoolean(WITHOUT_FILES)) return;
        ModContainer container = ModLoadingContext.get().getActiveContainer();
        container.registerConfig(ModConfig.Type.STARTUP, Startup.FILE.spec(), "gregtech-startup.toml");
        container.registerConfig(ModConfig.Type.STARTUP, WorldgenSettings.get().spec(), WorldgenSettings.FILE);
        container.registerConfig(ModConfig.Type.STARTUP, MaterialSettings.get().spec(), MaterialSettings.FILE);
        container.registerConfig(ModConfig.Type.SERVER, Server.FILE.spec(), "gregtech-server.toml");
        container.registerConfig(ModConfig.Type.CLIENT, Client.FILE.spec(), "gregtech-client.toml");
        GregTech.LOGGER.debug("Settings registered");
    }

    /** Settings of {@code GregTech.cfg} and {@code Recipes.cfg} that decide what exists. */
    public static final class Startup {
        static final SettingsFile FILE = new SettingsFile();

        public static final Setting<Boolean> DISABLE_VANILLA_ORES = FILE.bool("general", "DisableVanillaOres", true,
                "Vanilla's ores do not generate, as this mod brings its own. Off: they generate as well.");
        public static final Setting<Boolean> DISABLE_VANILLA_LAKES = FILE.bool("general", "DisableVanillaLakes", true,
                "Vanilla's lakes of lava do not generate in the overworld. Off: they do.");
        public static final Setting<Boolean> INCREASE_DUNGEON_LOOT = FILE.bool("general", "IncreaseDungeonLoot", true,
                "Chests in dungeons, temples, mineshafts, villages, strongholds and the bonus chest hold more stacks than in vanilla.");

        public static final Setting<Boolean> DRINKS_ALWAYS_DRINKABLE = FILE.bool("general", "drinks_always_drinkable", false,
                "Every drink can be drunk even when not hungry or thirsty.");

        public static final Setting<Boolean> SMALLER_VANILLA_TOOL_DURABILITY = FILE.bool("general", "SmallerVanillaToolDurability", true,
                "Vanilla's tools wear out sooner: wood after 8 uses, stone 16, gold 32, iron 128, diamond 512.");

        // Recipes.cfg

        public static final Setting<Boolean> NO_ENCHANTING_TABLE = FILE.bool("disabledrecipes", "enchantmenttable", false,
                "The enchanting table cannot be crafted, so books from dungeons and an anvil are the way to enchant.");
        public static final Setting<Boolean> NO_ENDER_CHEST = FILE.bool("disabledrecipes", "enderchest", false,
                "The ender chest cannot be crafted.");
        public static final Setting<Boolean> NO_TORCHES_FROM_COAL = FILE.bool("disabledrecipes", "torchesFromCoal", false,
                "Torches cannot be crafted from coal or charcoal and a stick.");
        public static final Setting<Boolean> NO_CHARCOAL_FROM_LOGS = FILE.bool("disabledrecipes", "wood2charcoalsmelting", true,
                "Logs do not turn into charcoal in a furnace. A coke oven or a charcoal pit does that instead.");

        private static final List<Setting<Boolean>> FLAGS = List.of(DISABLE_VANILLA_ORES, DISABLE_VANILLA_LAKES,
                INCREASE_DUNGEON_LOOT, NO_ENCHANTING_TABLE, NO_ENDER_CHEST, NO_TORCHES_FROM_COAL, NO_CHARCOAL_FROM_LOGS);

        /** A switch of this file by its original name, as data pack files name it. */
        static Setting<Boolean> flag(String name) {
            return FLAGS.stream().filter(flag -> flag.name().equals(name)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("There is no startup setting " + name));
        }

        static {
            FILE.spec();
        }

        private Startup() {}
    }

    /** Settings of {@code GregTech.cfg} that decide how a world plays. */
    public static final class Server {
        static final SettingsFile FILE = new SettingsFile();

        // Machines

        public static final Setting<Boolean> EXPLODE_BY_FIRE = FILE.bool("machines", "explode_by_fire", true,
                "Electric and cold machines that run next to fire explode now and then. Off: they only break, if break_by_fire allows.");
        public static final Setting<Boolean> EXPLODE_BY_RAIN = FILE.bool("machines", "explode_by_rain", true,
                "Electric, heated and cold machines that run in the rain explode now and then. A cover keeps the rain off a side.");
        public static final Setting<Boolean> EXPLODE_BY_WATER = FILE.bool("machines", "explode_by_water", true,
                "Electric, heated and cold machines that run next to water or another liquid explode, except from below.");
        public static final Setting<Boolean> EXPLODE_BY_THUNDER = FILE.bool("machines", "explode_by_thunder", true,
                "Electric machines that run under the open sky in a thunderstorm explode now and then.");
        public static final Setting<Boolean> EXPLODE_BY_OVERLOAD = FILE.bool("machines", "explode_by_overload", false,
                "Machines that get more energy per packet than they stand explode, the harder the more voltage. Off: they only make a noise.");
        public static final Setting<Boolean> BREAK_BY_FIRE = FILE.bool("machines", "break_by_fire", true,
                "Like explode_by_fire, but the machine just pops off without harming anything. Only counts while explode_by_fire is off.");
        public static final Setting<Boolean> BREAK_BY_RAIN = FILE.bool("machines", "break_by_rain", true,
                "Like explode_by_rain, but the machine just pops off. Only counts while explode_by_rain is off.");
        public static final Setting<Boolean> BREAK_BY_WATER = FILE.bool("machines", "break_by_water", true,
                "Like explode_by_water, but the machine just pops off. Only counts while explode_by_water is off.");
        public static final Setting<Boolean> BREAK_BY_THUNDER = FILE.bool("machines", "break_by_thunder", true,
                "Like explode_by_thunder, but the machine just pops off. Only counts while explode_by_thunder is off.");
        public static final Setting<Boolean> BREAK_BY_OVERLOAD = FILE.bool("machines", "break_by_overload", false,
                "Like explode_by_overload, but the machine just pops off. Only counts while explode_by_overload is off.");

        // Players and their tools

        public static final Setting<Integer> FLINT_AND_STEEL_CHANCE = FILE.integer("general", "FlintAndSteelChance", 30, 1, 100,
                "In how many of 100 tries flint and steel lights a burning box or a burner. It wears out either way.");
        public static final Setting<Boolean> TOOL_BREAK_FATIGUE = FILE.bool("general", "ToolBreakFatique", true,
                "Whoever works so hard that a vanilla sword or tool breaks gets weakness and mining fatigue for a while.");
        public static final Setting<Boolean> TOOL_SOUNDS = FILE.bool("general", "sound_tools", true,
                "Tools make their sound when they are used in a crafting grid.");
        public static final Setting<Boolean> AFK_HUNGER = FILE.bool("general", "AFK_Hunger", true,
                "Every two minutes a full inventory and armour make players hungry, the more the fuller.");
        public static final Setting<Boolean> FORCE_ADVENTURE_MODE = FILE.bool("general", "forceAdventureMode", false,
                "Players in survival are put into adventure mode, so they can only break blocks with the right tools.");
        public static final Setting<Boolean> ADVENTURE_MODE_KIT = FILE.bool("general", "AdventureModeStartingKit", false,
                "Together with forceAdventureMode: players get a few things to start with when they are put into adventure mode.");

        public static final Setting<Boolean> FOOD_OVERDOSE_DEATH = FILE.bool("general", "DeathByOverdosingCertainFoods", true,
                "Too much alcohol, caffeine, fat or sugar can kill. Off: it still hurts, but never below one heart.");
        public static final Setting<Boolean> NUTRITION_SYSTEM = FILE.bool("general", "NutritionSystem", true,
                "Fat and sugar in food build up and do good and then harm, like alcohol and caffeine.");

        // Blocks and items

        public static final Setting<Integer> HARDNESS_SAND = FILE.integer("general", "HardnessMultiplier_Sand", 1, 1, 1000,
                "How many times as long it takes to dig sand, gravel, dirt and the like that ores can lie in.");
        public static final Setting<Integer> HARDNESS_ROCK = FILE.integer("general", "HardnessMultiplier_Rock", 1, 1, 1000,
                "How many times as long it takes to mine stone, netherrack, end stone and the rocks that ores can lie in.");
        public static final Setting<Integer> HARDNESS_ORES = FILE.integer("general", "HardnessMultiplier_Ores", 1, 1, 1000,
                "How many times as long it takes to mine ores.");
        public static final Setting<Boolean> HARDER_SPAWNERS = FILE.bool("general", "hardermobspawners", true,
                "Monster spawners take a hundred times as long to mine.");
        public static final Setting<Boolean> BLAST_RESISTANT_SPAWNERS = FILE.bool("general", "blastresistantmobspawners", true,
                "Explosions leave monster spawners alone.");
        public static final Setting<Integer> ITEM_DESPAWN_TIME = FILE.integer("general", "ItemDespawnTime", 6000, 1, 1000000,
                "How many ticks items lie on the ground before they vanish. 6000 is five minutes, as in vanilla.");
        public static final Setting<Boolean> FAST_LEAF_DECAY = FILE.bool("general", "FastLeafDecay", true,
                "Leaves decay within five seconds after a log near them was harvested. Off: whenever the game gets round to them.");
        public static final Setting<Boolean> GRAVEL_WITHOUT_FLINT = FILE.bool("general", "GravelWontDropFlint", false,
                "Gravel always drops itself, never flint.");

        // Creatures

        public static final Setting<Integer> ENTITY_CRAMMING = FILE.integer("general", "MaxEqualEntitiesAtOneSpot", 3, 0, 1000,
                "More creatures of the same kind than this in one spot hurt each other, every two and a half seconds. 0 turns it off.");
        public static final Setting<Boolean> SPAWN_ZONE_PROTECTION = FILE.bool("general", "PreventMobSpawnsCloseToSpawn", true,
                "Nothing spawns by itself within 144 blocks of the world spawn, unless it is deep underground.");
        public static final Setting<Boolean> SPAWN_NO_BATS = FILE.bool("general", "PreventBatSpawnsOnNonVanillaStone", true,
                "Bats only spawn where there is plain stone two blocks above and below.");
        public static final Setting<Boolean> SPAWN_HOSTILES_ONLY_IN_DARKNESS = FILE.bool("general", "PreventMobSpawnsAboveLightLevel0", true,
                "Monsters and bats of the overworld only spawn where no lamp or torch shines.");

        // Monsters and their drops

        public static final Setting<Integer> SKELETON_ARROWS = FILE.integer("general", "SkeletonsShootGTArrows", 16, 0, 1000000,
                "One in this many arrows of skeletons is one of ten materials. 0 turns it off.");
        public static final Setting<Boolean> MOBS_DROP_LEAD = FILE.bool("general", "mobs_drop_lead_instead_of_iron", true,
                "Iron and steel that monsters drop becomes lead.");
        public static final Setting<Boolean> MOBS_DROP_MEAT = FILE.bool("general", "mobs_drop_variety_meats", true,
                "Animals leave other kinds of meat than vanilla's, and scraps of it.");
        public static final Setting<Boolean> MOBS_DROP_JUNK = FILE.bool("general", "mobs_drop_random_junk", true,
                "Monsters drop rocks, flint, sticks, matches, raisins and the like, and some of the arrows of skeletons have no head.");
        public static final Setting<Boolean> MOBS_DROP_BOOK = FILE.bool("general", "mobs_drop_books_and_manuals", true,
                "Zombie villagers drop guide books and material dictionaries.");
        public static final Setting<Boolean> MOBS_DROP_NAME = FILE.bool("general", "mobs_drop_nametags_when_named", true,
                "Creatures that were given a name drop a name tag with it.");

        static {
            FILE.spec();
        }

        private Server() {}
    }

    /** Settings of the original's client file, {@code .minecraft/GregTech.cfg}. */
    public static final class Client {
        static final SettingsFile FILE = new SettingsFile();

        public static final Setting<Boolean> HIDDEN_MATERIALS = FILE.bool("visibility", "HiddenGTMaterials", false,
                "Creative tabs also show the items of materials that are normally hidden.");
        public static final Setting<Boolean> ORE_BLOCKS = FILE.bool("visibility", "OreBlocks", false,
                "The creative tab of ores also shows the ores in every other ground, not only those in stone.");
        public static final Setting<Boolean> HIDDEN_ITEMS = FILE.bool("visibility", "HiddenGTItems", false,
                "Recipe viewers also list the machines that are normally hidden.");
        public static final Setting<Boolean> BUMBLEBEES = FILE.bool("visibility", "Bumblebees", false,
                "Recipe viewers also list every kind of bumblebee.");
        public static final Setting<Boolean> CHEMICAL_FORMULAS = FILE.bool("visibility", "ChemTooltips", true,
                "Tooltips show the chemical formula of a material.");
        public static final Setting<Boolean> INTERNAL_NAMES = FILE.bool("visibility", "InternalNames", false,
                "Tooltips show the name every item is registered under.");

        static {
            FILE.spec();
        }

        private Client() {}
    }
}
