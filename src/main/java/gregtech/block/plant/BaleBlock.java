package gregtech.block.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Nine pieces of grass or of a crop, tied together. Unlike hay, it does not break a fall. */
public class BaleBlock extends RotatedPillarBlock {
    private static final float STRENGTH_OF_HAY = 0.5F;
    private static final int FLAMMABILITY = 150;

    public BaleBlock(MapColor color) {
        super(BlockBehaviour.Properties.of().mapColor(color).strength(STRENGTH_OF_HAY).sound(SoundType.GRASS));
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }
}
