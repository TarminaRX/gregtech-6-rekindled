package gregtech.block;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/** The kind of ground an ore sits in. Decides the tool, the sound and whether the block holds itself up. */
public enum OreGround {
    ROCK(BlockTags.MINEABLE_WITH_PICKAXE, SoundType.STONE, MapColor.STONE, NoteBlockInstrument.BASEDRUM),
    GRAVEL(BlockTags.MINEABLE_WITH_SHOVEL, SoundType.GRAVEL, MapColor.SAND, NoteBlockInstrument.SNARE),
    SAND(BlockTags.MINEABLE_WITH_SHOVEL, SoundType.SAND, MapColor.SAND, NoteBlockInstrument.SNARE),
    MUD(BlockTags.MINEABLE_WITH_SHOVEL, SoundType.GRAVEL, MapColor.TERRACOTTA_BROWN, NoteBlockInstrument.HARP);

    private final TagKey<Block> mineableTag;
    private final SoundType sound;
    private final MapColor mapColor;
    private final NoteBlockInstrument instrument;

    OreGround(TagKey<Block> mineableTag, SoundType sound, MapColor mapColor, NoteBlockInstrument instrument) {
        this.mineableTag = mineableTag;
        this.sound = sound;
        this.mapColor = mapColor;
        this.instrument = instrument;
    }

    /** The tag for blocks that this ground's tool mines faster. */
    public TagKey<Block> mineableTag() {
        return mineableTag;
    }

    /** Loose ground falls, and gives its drops to bare hands. */
    public boolean isLoose() {
        return this != ROCK;
    }

    BlockBehaviour.Properties properties() {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(sound).mapColor(mapColor).instrument(instrument);
        return isLoose() ? properties : properties.requiresCorrectToolForDrops();
    }
}
