package gregtech.fluid.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * A fluid that lies in the world.
 *
 * <p>It moves in planned ticks of the block and not of the fluid, because the original counts differently from vanilla: see
 * {@link WaterlikeBlock} and {@link FiniteFluidBlock}. For everyone else it is an ordinary {@link LiquidBlock}.
 */
public abstract class WorldFluidBlock extends LiquidBlock {
    private final WorldFluidKind kind;

    WorldFluidBlock(WorldFluidKind kind, BlockBehaviour.Properties properties) {
        super(kind.source(), properties);
        this.kind = kind;
    }

    static BlockBehaviour.Properties properties(WorldFluidKind kind) {
        return BlockBehaviour.Properties.of()
                .mapColor(kind.isWater() ? MapColor.WATER : kind.isGas() ? MapColor.SNOW : MapColor.COLOR_BLACK)
                .replaceable().noCollission().strength(100, resistance(kind)).pushReaction(PushReaction.DESTROY)
                .noLootTable().liquid().sound(SoundType.EMPTY);
    }

    static float resistance(WorldFluidKind kind) {
        return kind.isGas() ? 0.6F : 18;
    }

    public final WorldFluidKind kind() {
        return kind;
    }

    /** What can be taken out of a block at once, or nothing if it is only a trickle. */
    public abstract FluidStack contents(BlockState state);

    /** Whether tools and machines can take from it without it getting less. */
    public abstract boolean isEndless();

    /** The block with so many eighths in it. */
    abstract BlockState withAmount(int eighths);

    /** How many ticks it waits before it flows on. */
    abstract int delay();

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        level.scheduleTick(pos, this, delay());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return state;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        level.scheduleTick(pos, this, delay());
    }

    /** Buckets of vanilla do not work on these, because there are no full ones. */
    @Override
    public ItemStack pickupBlock(@Nullable Player player, LevelAccessor level, BlockPos pos, BlockState state) {
        // Without a player it is something like a sponge, which just wants it gone.
        if (player == null) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        return ItemStack.EMPTY;
    }

    /** Pushes away what is there, with its drops, if it can. */
    final boolean displace(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!canDisplace(state)) return false;
        if (!state.isAir()) Block.dropResources(state, level, pos, state.hasBlockEntity() ? level.getBlockEntity(pos) : null);
        return true;
    }

    /** Never another liquid. Only {@link FiniteFluidBlock} trades places with some. */
    @SuppressWarnings("deprecation") // There is no other way to ask what vanilla asks.
    public static boolean canDisplace(BlockState state) {
        if (state.isAir()) return true;
        if (!state.getFluidState().isEmpty() || state.blocksMotion()) return false;
        return !state.is(BlockTags.DOORS) && !state.is(BlockTags.ALL_SIGNS) && !state.is(BlockTags.PORTALS)
                && !state.is(Blocks.SUGAR_CANE) && !state.is(Blocks.STRUCTURE_VOID);
    }

    static boolean isHeadIn(LivingEntity creature, BlockPos pos) {
        return BlockPos.containing(creature.getX(), creature.getEyeY(), creature.getZ()).equals(pos);
    }

    /** Only creative mode protects so far, because there are no hazmat suits yet. */
    static boolean isProtected(LivingEntity creature) {
        return creature instanceof Player player && player.getAbilities().instabuild;
    }

    static void affect(LivingEntity creature, List<Supplier<MobEffectInstance>> effects) {
        effects.forEach(effect -> creature.addEffect(effect.get()));
    }

    @Override
    protected abstract void entityInside(BlockState state, Level level, BlockPos pos, Entity entity);
}
