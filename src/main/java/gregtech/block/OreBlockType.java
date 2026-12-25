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
 * @param kind           whether this is a normal ore, a small one, or rubble
 * @param formName       name of the {@link MaterialForm} these blocks belong to
 * @param baseHardness   hardness at tool level 0
 * @param baseResistance blast resistance at tool level 0
 * @param lowestLevel    the tool level that the ground needs, whatever the ore is
 * @param groundMaterial name of the material that small ores sometimes drop as dust, or {@link #NOTHING}
 * @param dragonProof    whether the ender dragon cannot fly through it
 * @param experience     experience for mining it
 */
public record OreBlockType(
        String host, OreKind kind, String formName, OreGround ground, HostTexture texture,
        float baseHardness, float baseResistance, int lowestLevel, String groundMaterial, boolean dragonProof,
        IntProvider experience) {
    /** The original stored the level in four bits. */
    static final int HIGHEST_TOOL_LEVEL = 15;
    /** Mud leaves no dust. */
    public static final String NOTHING = "";
    /** The hardness of bedrock. */
    static final float UNBREAKABLE = -1;

    public MaterialForm form() {
        return MaterialCatalog.get().form(formName);
    }

    /** Name of all blocks of this type together, such as {@code broken_ore/netherrack}. */
    public String path() {
        return kind.path() + "/" + host;
    }

    /** The identifier path of one block. It ends up in saved worlds, so it must not change. */
    public String blockPath(Material material) {
        return path() + "/" + ResourceNames.toSnakeCase(material.name());
    }

    /** Such ores stay where they are, whatever happens, and drop nothing. */
    public boolean isUnbreakable() {
        return baseHardness == UNBREAKABLE;
    }

    public boolean falls() {
        return kind == OreKind.BROKEN || ground.isLoose();
    }

    /** The mining level a tool needs. Rubble and small ores are one level easier than normal ones. */
    public int toolLevel(Material material) {
        int level = Math.clamp(material.toolQuality(), 0, HIGHEST_TOOL_LEVEL);
        return Math.max(lowestLevel, level - kind.levelsEasier());
    }

    public float hardness(Material material) {
        return isUnbreakable() ? UNBREAKABLE : Math.max(1, baseHardness * (1 + toolLevel(material)));
    }

    /**
     * The blast resistance that explosions use.
     *
     * <p>Minecraft 1.7.10 scaled the number given to {@code setResistance} by 3/5, but the original ores overrode the
     * method that explosions ask. Their number is therefore already on the scale of today's Minecraft.
     */
    public float explosionResistance(Material material) {
        if (isUnbreakable()) return baseResistance;
        return material.hasTag(MaterialTags.EXPLOSIVE) ? 0 : baseResistance * (1 + toolLevel(material));
    }

    public Block createBlock(Material material) {
        BlockBehaviour.Properties properties = ground.properties()
                .strength(hardness(material), explosionResistance(material))
                // The original ores had block entities, which pistons cannot move.
                .pushReaction(PushReaction.BLOCK);
        if (isUnbreakable()) properties.noLootTable().isValidSpawn((state, level, pos, entity) -> false);
        // Nothing gets at the ores in bedrock.
        Material reacting = isUnbreakable() ? null : material;
        return falls() ? new FallingOreBlock(experience, reacting, properties) : new OreBlock(experience, reacting, properties);
    }
}
