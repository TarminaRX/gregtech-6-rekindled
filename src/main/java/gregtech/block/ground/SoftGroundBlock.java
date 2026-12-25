package gregtech.block.ground;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriState;

/** Mud and turf. They fall, slow down everyone who walks on them, and nearly every plant grows on them. */
public final class SoftGroundBlock extends LooseGroundBlock {
    private static final double SLOWNESS = 0.5;

    public SoftGroundBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<SoftGroundBlock> codec() {
        return simpleCodec(SoftGroundBlock::new);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (entity instanceof LivingEntity) entity.setDeltaMovement(entity.getDeltaMovement().multiply(SLOWNESS, 1, SLOWNESS));
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction side, BlockState plant) {
        boolean grows = side == Direction.UP && (plant.getBlock() instanceof BushBlock || plant.getBlock() instanceof SugarCaneBlock);
        return grows ? TriState.TRUE : TriState.DEFAULT;
    }
}
