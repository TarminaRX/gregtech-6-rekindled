package gregtech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/** What boxinators fill and unboxinators leave behind. It counts as planks, as in the original. */
public final class EmptyCrateBlock extends Block {
    private static final float HARDNESS = 2;
    private static final float RESISTANCE = 3;
    private static final int FLAMMABILITY = 20;
    private static final int FIRE_SPREAD_SPEED = 5;

    private final boolean isFireproof;

    public EmptyCrateBlock(boolean isFireproof) {
        super(properties(isFireproof));
        this.isFireproof = isFireproof;
    }

    private static BlockBehaviour.Properties properties(boolean isFireproof) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).sound(SoundType.WOOD)
                .strength(HARDNESS, RESISTANCE)
                .isValidSpawn((state, level, pos, type) -> false);
        return isFireproof ? properties : properties.ignitedByLava();
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : FIRE_SPREAD_SPEED;
    }
}
