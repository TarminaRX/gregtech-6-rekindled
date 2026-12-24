package gregtech.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** An ore that falls when nothing is below it, and hurts whoever it lands on. */
public class FallingOreBlock extends FallingBlock {
    private static final float DAMAGE_PER_BLOCK = 2;
    private static final int HIGHEST_DAMAGE = 40;

    private final IntProvider experience;

    public FallingOreBlock(IntProvider experience, Properties properties) {
        super(properties);
        this.experience = experience;
    }

    @Override
    protected MapCodec<FallingOreBlock> codec() {
        return simpleCodec(properties -> new FallingOreBlock(experience, properties));
    }

    @Override
    protected void falling(FallingBlockEntity entity) {
        entity.setHurtsEntities(DAMAGE_PER_BLOCK, HIGHEST_DAMAGE);
    }

    @Override
    public int getExpDrop(BlockState state, LevelAccessor level, BlockPos pos, @Nullable BlockEntity blockEntity,
                          @Nullable Entity breaker, ItemStack tool) {
        return experience.sample(level.getRandom());
    }

    @Override
    public int getDustColor(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getMapColor(level, pos).col;
    }
}
