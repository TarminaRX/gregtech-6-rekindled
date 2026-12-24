package gregtech.block.tree;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/** What all blocks of wood have in common. */
final class WoodProperties {
    private WoodProperties() {}

    /** No creature spawns on any wood of the original. */
    static BlockBehaviour.Properties of(float hardness, float resistance) {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .instrument(NoteBlockInstrument.BASS)
                .strength(hardness, resistance)
                .sound(SoundType.WOOD)
                .isValidSpawn((state, level, pos, entity) -> false)
                .ignitedByLava();
    }
}
