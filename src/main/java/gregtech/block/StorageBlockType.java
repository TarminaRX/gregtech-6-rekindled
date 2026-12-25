package gregtech.block;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.List;
import java.util.stream.Stream;

/**
 * Kinds of blocks that hold many pieces of a material, with the numbers of the original's {@code Loader_PrefixBlocks}.
 *
 * @param path           name in block identifiers
 * @param formName       the original's name for the form
 * @param body           what the block is made of, apart from its contents
 * @param baseHardness   hardness at tool level 0
 * @param baseResistance blast resistance at tool level 0
 * @param levelsEasier   how many levels less a tool needs than for the material itself
 */
public record StorageBlockType(String path, String formName, Body body, float baseHardness, float baseResistance, int levelsEasier) {
    /** Decides the sound, the tool and how the block behaves. */
    public enum Body {
        ROCK(MapColor.STONE, NoteBlockInstrument.BASEDRUM),
        METAL(MapColor.METAL, NoteBlockInstrument.HARP),
        SAND(MapColor.SAND, NoteBlockInstrument.SNARE),
        CRATE(MapColor.WOOD, NoteBlockInstrument.BASS);

        private final MapColor mapColor;
        private final NoteBlockInstrument instrument;

        Body(MapColor mapColor, NoteBlockInstrument instrument) {
            this.mapColor = mapColor;
            this.instrument = instrument;
        }

        /** Whether bare hands get the block, if they have the patience. */
        public boolean needsNoTool() {
            return this == SAND || this == CRATE;
        }

        public boolean falls() {
            return this == SAND || this == CRATE;
        }
    }

    /** Basins cast these, so {@link MachineCasing} registers them. */
    public static final StorageBlockType SOLID = new StorageBlockType("storage/solid", "blockSolid", Body.METAL, 1.7F, 5, 0);

    public static final List<StorageBlockType> ALL = Stream.concat(
            Stream.of(
                    new StorageBlockType("storage/raw", "blockRaw", Body.ROCK, 1.5F, 4.5F, 0),
                    new StorageBlockType("storage/gem", "blockGem", Body.ROCK, 1.5F, 4.5F, 0),
                    new StorageBlockType("storage/dust", "blockDust", Body.SAND, 0.5F, 4.5F, 2),
                    new StorageBlockType("storage/ingot", "blockIngot", Body.METAL, 1, 3, 0),
                    new StorageBlockType("storage/plate", "blockPlate", Body.METAL, 1, 3, 0),
                    new StorageBlockType("storage/plate_gem", "blockPlateGem", Body.METAL, 1, 3, 0)),
            Stream.of("crate:crateGt", "crate_64:crateGt64").flatMap(size -> Stream.of("Raw", "Gem", "Dust", "Ingot", "Plate", "PlateGem")
                    .map(contents -> crate(size.split(":")[0], size.split(":")[1], contents)))).toList();

    private static StorageBlockType crate(String path, String form, String contents) {
        return new StorageBlockType(path + "/" + ResourceNames.toSnakeCase(contents), form + contents, Body.CRATE, 1, 0.2F, 0);
    }

    public MaterialForm form() {
        return MaterialCatalog.get().form(formName);
    }

    /** The identifier path of one block. It ends up in saved worlds, so it must not change. */
    public String blockPath(Material material) {
        return path + "/" + ResourceNames.toSnakeCase(material.name());
    }

    public boolean isCrate() {
        return body == Body.CRATE;
    }

    /** Beacons stand on pressed ones only. */
    public boolean isBeaconBase() {
        return !body.falls() && !formName.equals("blockRaw");
    }

    /** The mining level a tool needs. Crates are only wood, whatever is in them. */
    public int toolLevel(Material material) {
        return isCrate() ? 0 : Math.max(0, material.toolQuality() - levelsEasier);
    }

    public StorageBlock createBlock(Material material) {
        int levels = 1 + toolLevel(material);
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .mapColor(body.mapColor)
                .instrument(body.instrument)
                .sound(switch (body) {
                    case ROCK -> formName.equals("blockRaw") ? SoundType.GRAVEL : SoundType.STONE;
                    case METAL -> SoundType.METAL;
                    case SAND -> SoundType.SAND;
                    case CRATE -> SoundType.WOOD;
                })
                .strength(Math.max(1, baseHardness * levels), StorageBlock.blowsUp(this, material) ? 0 : baseResistance * levels)
                .isValidSpawn((state, level, pos, type) -> false)
                // The original had block entities, which pistons cannot move.
                .pushReaction(PushReaction.BLOCK);
        if (!body.needsNoTool()) properties.requiresCorrectToolForDrops();
        if (isCrate()) properties.ignitedByLava();
        return new StorageBlock(this, material, properties);
    }
}
