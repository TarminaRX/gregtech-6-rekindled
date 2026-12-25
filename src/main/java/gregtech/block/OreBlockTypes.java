package gregtech.block;

import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;

import java.util.List;
import java.util.stream.Stream;

import static gregtech.block.HostTexture.vanilla;
import static gregtech.block.HostTexture.vanillaColumn;

/** The grounds that ores exist in, with the numbers from the original mod's {@code Loader_Ores} and {@code Loader_Rocks}. */
public final class OreBlockTypes {
    private static final String SMALL_ORE_FORM = "oreSmall";
    private static final IntProvider NO_EXPERIENCE = ConstantInt.of(0);
    private static final IntProvider LITTLE_EXPERIENCE = UniformInt.of(0, 1);
    private static final IntProvider SMALL_ORE_EXPERIENCE = UniformInt.of(1, 3);
    private static final IntProvider END_EXPERIENCE = UniformInt.of(2, 5);

    private static final List<OreBlockType> ALL = Stream.of(
            rock("stone", "oreVanillastone", "Stone", vanilla("stone"), 1.0F, 1.0F, vanilla("cobblestone"), 0.5F, 0.5F, false, LITTLE_EXPERIENCE),
            rock("sandstone", "oreSandstone", "Sand", vanillaColumn("sandstone"), 0.6F, 0.8F, vanillaColumn("sandstone"), 0.3F, 0.4F, false, LITTLE_EXPERIENCE),
            rock("netherrack", "oreNetherrack", "Netherrack", vanilla("netherrack"), 0.5F, 0.5F, vanilla("netherrack"), 0.2F, 0.2F, false, LITTLE_EXPERIENCE),
            rock("end_stone", "oreEndstone", "Endstone", vanilla("end_stone"), 1.0F, 2.0F, vanilla("end_stone"), 0.5F, 1.0F, true, END_EXPERIENCE),
            loose("gravel", "oreGravel", "Stone", OreGround.GRAVEL, vanilla("gravel"), 0.6F, 0.8F),
            loose("sand", "oreSand", "Sand", OreGround.SAND, vanilla("sand"), 0.4F, 0.6F),
            loose("red_sand", "oreRedSand", "RedSand", OreGround.SAND, vanilla("red_sand"), 0.4F, 0.6F),
            // Where dirty water soaks into sand with ores.
            loose("mud", "oreMud", OreBlockType.NOTHING, OreGround.MUD, HostTexture.own("ground/mud"), 0.3F, 0.5F),
            unbreakable("bedrock", "oreBedrock", vanilla("bedrock"), 3_600_000),
            rock("GraniteBlack", "oreBlackgranite", 3.0F, 6.0F, 1.5F, 3.0F),
            rock("GraniteRed", "oreRedgranite", 3.0F, 6.0F, 1.5F, 3.0F),
            rock("Basalt", "oreBasalt", 2.0F, 3.0F, 1.0F, 1.5F),
            rock("Marble", "oreMarble", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("Limestone", "oreLimestone", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("Granite", "oreVanillagranite", 1.0F, 1.5F, 0.5F, 0.75F),
            rock("Diorite", "oreDiorite", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("Andesite", "oreAndesite", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("Komatiite", "oreKomatiite", 2.0F, 3.0F, 1.0F, 1.5F),
            rock("Greenschist", "oreGreenschist", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("Blueschist", "oreBlueschist", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("Kimberlite", "oreKimberlite", 2.0F, 3.0F, 1.0F, 1.5F),
            rock("Quartzite", "oreQuartzite", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("Slate", "oreSlate", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("Shale", "oreShale", 0.5F, 0.75F, 0.25F, 0.37F),
            // Not in the ground, but bedrock drills find their rubble.
            rock("Prismarine", "oreLightprismarine", 0.5F, 0.75F, 0.25F, 0.37F),
            rock("PrismarineDark", "oreDarkprismarine", 0.5F, 0.75F, 0.25F, 0.37F)
    ).flatMap(List::stream).toList();

    private OreBlockTypes() {}

    public static List<OreBlockType> all() {
        return ALL;
    }

    public static OreBlockType get(String host, OreKind kind) {
        return ALL.stream()
                .filter(type -> type.host().equals(host) && type.kind() == kind)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No " + kind + " ores in " + host));
    }

    /** One of this mod's own rocks. It needs the same tool as the rock itself, or a better one. */
    private static List<OreBlockType> rock(
            String rockName, String form, float hardness, float resistance, float brokenHardness, float brokenResistance) {
        RockType rock = RockTypes.get(rockName);
        int level = rock.toolLevel();
        return List.of(
                new OreBlockType(rock.path(), OreKind.NORMAL, form, OreGround.ROCK, HostTexture.rock(rock, RockShape.STONE),
                        hardness, resistance, level, rockName, false, LITTLE_EXPERIENCE),
                new OreBlockType(rock.path(), OreKind.BROKEN, form, OreGround.ROCK, HostTexture.rock(rock, RockShape.COBBLESTONE),
                        brokenHardness, brokenResistance, Math.max(0, level - 1), rockName, false, NO_EXPERIENCE),
                new OreBlockType(rock.path(), OreKind.SMALL, SMALL_ORE_FORM, OreGround.ROCK, HostTexture.rock(rock, RockShape.STONE),
                        hardness, resistance, level, rockName, false, SMALL_ORE_EXPERIENCE));
    }

    /** Rock ores crumble when mined, so they come with a type for the rubble. */
    private static List<OreBlockType> rock(
            String host, String form, String groundMaterial, HostTexture texture, float hardness, float resistance,
            HostTexture brokenTexture, float brokenHardness, float brokenResistance,
            boolean dragonProof, IntProvider experience) {
        return List.of(
                new OreBlockType(host, OreKind.NORMAL, form, OreGround.ROCK, texture,
                        hardness, resistance, 0, groundMaterial, dragonProof, experience),
                new OreBlockType(host, OreKind.BROKEN, form, OreGround.ROCK, brokenTexture,
                        brokenHardness, brokenResistance, 0, groundMaterial, dragonProof, NO_EXPERIENCE),
                new OreBlockType(host, OreKind.SMALL, SMALL_ORE_FORM, OreGround.ROCK, texture,
                        hardness, resistance, 0, groundMaterial, dragonProof, SMALL_ORE_EXPERIENCE));
    }

    /** Only a drill gets anything out of these. The tool level is the highest there is. */
    private static List<OreBlockType> unbreakable(String host, String form, HostTexture texture, float resistance) {
        return Stream.of(OreKind.NORMAL, OreKind.SMALL).map(kind -> new OreBlockType(
                host, kind, kind == OreKind.SMALL ? SMALL_ORE_FORM : form, OreGround.ROCK, texture,
                OreBlockType.UNBREAKABLE, resistance, OreBlockType.HIGHEST_TOOL_LEVEL, "Stone", true, NO_EXPERIENCE)).toList();
    }

    private static List<OreBlockType> loose(
            String host, String form, String groundMaterial, OreGround ground, HostTexture texture,
            float hardness, float resistance) {
        return List.of(
                new OreBlockType(host, OreKind.NORMAL, form, ground, texture,
                        hardness, resistance, 0, groundMaterial, false, LITTLE_EXPERIENCE),
                new OreBlockType(host, OreKind.SMALL, SMALL_ORE_FORM, ground, texture,
                        hardness, resistance, 0, groundMaterial, false, SMALL_ORE_EXPERIENCE));
    }
}
