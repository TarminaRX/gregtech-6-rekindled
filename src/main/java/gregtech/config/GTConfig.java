package gregtech.config;

import gregtech.GregTech;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;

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
    private GTConfig() {}

    /** Registers all files. Has to come first, because registering blocks and items already reads the startup files. */
    public static void register() {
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

        private Startup() {}

        static {
            FILE.spec();
        }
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

        // Monsters and their drops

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

        static {
            FILE.spec();
        }

        private Client() {}
    }
}
