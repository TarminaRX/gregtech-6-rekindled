package gregtech.block;

import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/**
 * One of this mod's rocks. Most of them make up the ground.
 *
 * @param material    name of the material it consists of
 * @param originalId  registry name in the original mod
 * @param resistance  blast resistance, as a multiple of stone
 * @param hardness    hardness, as a multiple of stone
 * @param toolLevel   the mining level a tool needs
 * @param witherProof whether the wither cannot break it
 */
public record RockType(
        String material, String originalId, float resistance, float hardness, int toolLevel, boolean witherProof) {
    private static final float STONE_HARDNESS = 1.5F;
    private static final float STONE_RESISTANCE = 6;

    /** The last part of block identifiers. It ends up in saved worlds, so it must not change. */
    public String path() {
        return ResourceNames.toSnakeCase(material);
    }

    public String englishName() {
        return MaterialCatalog.get().material(material).displayName();
    }

    public String blockPath(RockShape shape) {
        return shape.path() + "/" + path();
    }

    public String slabPath(RockShape shape) {
        return shape.path() + "_slab/" + path();
    }

    /** Half a block is half as hard, and iron rods make it twice as hard. */
    BlockBehaviour.Properties properties(RockShape shape, boolean isSlab) {
        float strength = (shape == RockShape.REINFORCED_BRICKS ? 2 : 1) * (isSlab ? 0.5F : 1);
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .strength(STONE_HARDNESS * hardness * strength, STONE_RESISTANCE * resistance * strength)
                .sound(SoundType.STONE)
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops();
        if (isSlab || !shape.isNatural()) properties.isValidSpawn((state, level, pos, creature) -> false);
        // Redstone would otherwise be led through the block that gives it.
        if (isSlab || shape == RockShape.REDSTONE_BRICKS) properties.isRedstoneConductor((state, level, pos) -> false);
        return properties;
    }
}
