package gregtech.block;

import com.mojang.serialization.MapCodec;
import gregtech.material.Material;
import gregtech.material.MaterialTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** An ore that falls when nothing is below it, and hurts whoever it lands on. It reacts like an {@link OreBlock}. */
public class FallingOreBlock extends FallingBlock {
    private static final float DAMAGE_PER_BLOCK = 2;
    private static final int HIGHEST_DAMAGE = 40;

    private final IntProvider experience;
    private final @Nullable Material material;

    public FallingOreBlock(IntProvider experience, @Nullable Material material, Properties properties) {
        super(properties);
        this.experience = experience;
        this.material = material;
    }

    @Override
    protected MapCodec<FallingOreBlock> codec() {
        return simpleCodec(properties -> new FallingOreBlock(experience, material, properties));
    }

    /** Falling comes first, as in the original. Gravel and sand schedule a tick whenever something changes next to them. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (material != null && level.getBlockState(pos) == state) MaterialReactions.reactAsOre(level, pos, material);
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
