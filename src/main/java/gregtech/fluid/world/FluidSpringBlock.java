package gregtech.fluid.world;

import com.mojang.serialization.MapCodec;
import gregtech.registry.GTWorldFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.Nullable;

/** A piece of bedrock that a fluid comes out of, forever. There is a block for every fluid that springs give. */
public final class FluidSpringBlock extends BaseEntityBlock {
    private static final float BEDROCK_RESISTANCE = 3_600_000;

    private final String fluidName;

    /** @param fluidName name of the fluid in the original */
    public FluidSpringBlock(String fluidName) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1, BEDROCK_RESISTANCE).sound(SoundType.STONE)
                .pushReaction(PushReaction.BLOCK).noLootTable().isValidSpawn((state, level, pos, type) -> false));
        this.fluidName = fluidName;
    }

    public String fluidName() {
        return fluidName;
    }

    @Override
    protected MapCodec<FluidSpringBlock> codec() {
        return simpleCodec(properties -> new FluidSpringBlock(fluidName));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getMaxLightLevel();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidSpringBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTWorldFluids.SPRING_ENTITY.get(), (world, pos, block, spring) -> spring.tick(world, pos));
    }
}
