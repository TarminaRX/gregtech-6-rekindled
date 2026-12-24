package gregtech.block;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/**
 * Ores in one kind of ground, such as "netherrack ore". There is one block for every material in it.
 *
 * @param host           name of the ground in block identifiers
 * @param broken         whether this is the rubble that is left after mining a rock ore
 * @param formName       name of the {@link MaterialForm} these blocks belong to
 * @param baseHardness   hardness at tool level 0
 * @param baseResistance blast resistance at tool level 0
 * @param dragonProof    whether the ender dragon cannot fly through it
 * @param experience     experience for mining it
 */
public record OreBlockType(
        String host, boolean broken, String formName, OreGround ground, HostTexture texture,
        float baseHardness, float baseResistance, boolean dragonProof, IntProvider experience) {
    /** The original stored the level in four bits. */
    private static final int HIGHEST_TOOL_LEVEL = 15;

    public MaterialForm form() {
        return MaterialCatalog.get().form(formName);
    }

    /** Name of all blocks of this type together, such as {@code broken_ore/netherrack}. */
    public String path() {
        return (broken ? "broken_ore/" : "ore/") + host;
    }

    /** The identifier path of one block. It ends up in saved worlds, so it must not change. */
    public String blockPath(Material material) {
        return path() + "/" + ResourceNames.toSnakeCase(material.name());
    }

    public boolean falls() {
        return broken || ground.isLoose();
    }

    /** The mining level a tool needs. Rubble is one level easier than the ore it came from. */
    public int toolLevel(Material material) {
        int level = Math.clamp(material.toolQuality(), 0, HIGHEST_TOOL_LEVEL);
        return broken ? Math.max(0, level - 1) : level;
    }

    public float hardness(Material material) {
        return Math.max(1, baseHardness * (1 + toolLevel(material)));
    }

    /**
     * The blast resistance that explosions use.
     *
     * <p>Minecraft 1.7.10 scaled the number given to {@code setResistance} by 3/5, but the original ores overrode the
     * method that explosions ask. Their number is therefore already on the scale of today's Minecraft.
     */
    public float explosionResistance(Material material) {
        return material.hasTag(MaterialTags.EXPLOSIVE) ? 0 : baseResistance * (1 + toolLevel(material));
    }

    public Block createBlock(Material material) {
        BlockBehaviour.Properties properties = ground.properties()
                .strength(hardness(material), explosionResistance(material))
                // The original ores had block entities, which pistons cannot move.
                .pushReaction(PushReaction.BLOCK);
        return falls() ? new FallingOreBlock(experience, properties) : new OreBlock(experience, properties);
    }
}
