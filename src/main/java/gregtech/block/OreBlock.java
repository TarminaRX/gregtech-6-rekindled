package gregtech.block;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * An ore that stays in place. Unlike vanilla ores, it gives no experience when a player blows it up. Like what is in it,
 * it burns, goes off, or reacts with water.
 */
public class OreBlock extends Block {
    private static final int DELAY = 2;

    private final IntProvider experience;
    /** Null for ores that nothing can happen to, such as those in bedrock. */
    private final @Nullable Material material;

    public OreBlock(IntProvider experience, @Nullable Material material, Properties properties) {
        super(properties);
        this.experience = experience;
        this.material = material;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        if (material != null && MaterialReactions.reacts(material)) level.scheduleTick(pos, this, DELAY);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (material != null && MaterialReactions.reacts(material)) level.scheduleTick(pos, this, DELAY);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (material != null) MaterialReactions.reactAsOre(level, pos, material);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        super.onBlockExploded(state, level, pos, explosion);
        if (!level.isClientSide && material != null && material.hasTag(MaterialTags.EXPLOSIVE)) {
            MaterialReactions.explode(level, pos, MaterialReactions.POWER_IN_EXPLOSION, -1);
        }
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return material == null ? 0 : MaterialReactions.flammability(material);
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return getFlammability(state, level, pos, side);
    }

    @Override
    public boolean isFireSource(BlockState state, LevelReader level, BlockPos pos, Direction side) {
        return material != null && MaterialReactions.isFireSource(material);
    }

    @Override
    public int getExpDrop(BlockState state, LevelAccessor level, BlockPos pos, @Nullable BlockEntity blockEntity,
                          @Nullable Entity breaker, ItemStack tool) {
        return experience.sample(level.getRandom());
    }
}
