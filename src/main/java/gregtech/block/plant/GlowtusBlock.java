package gregtech.block.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A glowing lily pad. Boats glide over it and leave it whole. */
public final class GlowtusBlock extends WaterlilyBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 0.25, 16);
    private static final int BRIGHTEST = 15;

    public GlowtusBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noOcclusion()
                .lightLevel(state -> BRIGHTEST).pushReaction(PushReaction.DESTROY));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean isBoat = context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Boat;
        return isBoat ? Shapes.empty() : SHAPE;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {}

    /** Only still water, but not ice. */
    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return ground.getFluidState().is(FluidTags.WATER) && ground.getFluidState().isSource() && ground.getCollisionShape(level, pos).isEmpty()
                && level.getFluidState(pos.above()).is(Fluids.EMPTY);
    }
}
