package gregtech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** An ore that stays in place. Unlike vanilla ores, it gives no experience when a player blows it up. */
public class OreBlock extends Block {
    private final IntProvider experience;

    public OreBlock(IntProvider experience, Properties properties) {
        super(properties);
        this.experience = experience;
    }

    @Override
    public int getExpDrop(BlockState state, LevelAccessor level, BlockPos pos, @Nullable BlockEntity blockEntity,
                          @Nullable Entity breaker, ItemStack tool) {
        return experience.sample(level.getRandom());
    }
}
