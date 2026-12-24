package gregtech.block;

import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;

import java.util.List;
import java.util.stream.Stream;

import static gregtech.block.HostTexture.vanilla;
import static gregtech.block.HostTexture.vanillaColumn;

/** The grounds that ores exist in, with the numbers from the original mod's {@code Loader_Ores}. */
public final class OreBlockTypes {
    private static final IntProvider NO_EXPERIENCE = ConstantInt.of(0);
    private static final IntProvider LITTLE_EXPERIENCE = UniformInt.of(0, 1);
    private static final IntProvider END_EXPERIENCE = UniformInt.of(2, 5);

    private static final List<OreBlockType> ALL = Stream.of(
            rock("stone", "oreVanillastone", vanilla("stone"), 1.0F, 1.0F, vanilla("cobblestone"), 0.5F, 0.5F, false, LITTLE_EXPERIENCE),
            rock("sandstone", "oreSandstone", vanillaColumn("sandstone"), 0.6F, 0.8F, vanillaColumn("sandstone"), 0.3F, 0.4F, false, LITTLE_EXPERIENCE),
            rock("netherrack", "oreNetherrack", vanilla("netherrack"), 0.5F, 0.5F, vanilla("netherrack"), 0.2F, 0.2F, false, LITTLE_EXPERIENCE),
            rock("end_stone", "oreEndstone", vanilla("end_stone"), 1.0F, 2.0F, vanilla("end_stone"), 0.5F, 1.0F, true, END_EXPERIENCE),
            loose("gravel", "oreGravel", OreGround.GRAVEL, vanilla("gravel"), 0.6F, 0.8F),
            loose("sand", "oreSand", OreGround.SAND, vanilla("sand"), 0.4F, 0.6F),
            loose("red_sand", "oreRedSand", OreGround.SAND, vanilla("red_sand"), 0.4F, 0.6F)
    ).flatMap(List::stream).toList();

    private OreBlockTypes() {}

    public static List<OreBlockType> all() {
        return ALL;
    }

    /** Rock ores crumble when mined, so they come with a second type for the rubble. */
    private static List<OreBlockType> rock(
            String host, String form, HostTexture texture, float hardness, float resistance,
            HostTexture brokenTexture, float brokenHardness, float brokenResistance,
            boolean dragonProof, IntProvider experience) {
        return List.of(
                new OreBlockType(host, false, form, OreGround.ROCK, texture,
                        hardness, resistance, dragonProof, experience),
                new OreBlockType(host, true, form, OreGround.ROCK, brokenTexture,
                        brokenHardness, brokenResistance, dragonProof, NO_EXPERIENCE));
    }

    private static List<OreBlockType> loose(
            String host, String form, OreGround ground, HostTexture texture, float hardness, float resistance) {
        return List.of(new OreBlockType(
                host, false, form, ground, texture, hardness, resistance, false, LITTLE_EXPERIENCE));
    }
}
