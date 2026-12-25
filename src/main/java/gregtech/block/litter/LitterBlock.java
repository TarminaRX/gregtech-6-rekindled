package gregtech.block.litter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * A small thing that lies on the ground until somebody picks it up. Its shape follows from its place.
 *
 * <p>Nature's own ones give more with fortune. One that a player has put there gives back what it was.
 */
public abstract class LitterBlock extends Block {
    private final boolean placed;

    protected LitterBlock(boolean placed, BlockBehaviour.Properties properties) {
        super(properties.strength(0.25F, 0).noCollission().noOcclusion().dynamicShape().noLootTable().pushReaction(PushReaction.BLOCK));
        this.placed = placed;
    }

    protected final boolean isPlaced() {
        return placed;
    }

    public abstract LitterShape shapeAt(BlockPos pos);

    /** What somebody gets who picks it up. Things that were placed ignore the count. */
    protected abstract ItemStack pieces(LevelReader level, BlockPos pos, int count);

    /** Snow around it covers it as well. */
    public static boolean isInSnow(BlockGetter level, BlockPos pos) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            if (level.getBlockState(near).is(Blocks.SNOW)) return true;
        }
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeAt(pos).toVoxels();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return hasGround(level, pos) && !isFlooded(level, pos);
    }

    static boolean hasGround(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    private static boolean isFlooded(LevelReader level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (side != Direction.DOWN && !level.getFluidState(pos.relative(side)).isEmpty()) return true;
        }
        return false;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        if (level.isClientSide || canSurvive(state, level, pos)) return;
        ItemStack piece = pieces(level, pos, 1);
        takeAway(level, pos);
        popResource(level, pos, piece);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) pickUp(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    protected final void pickUp(Level level, BlockPos pos, Player player) {
        ItemStack piece = pieces(level, pos, 1);
        takeAway(level, pos);
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1 + level.random.nextFloat());
        if (!player.getInventory().add(piece)) popResource(level, pos, piece);
    }

    /** Where there is snow all around, it closes over the place. */
    private static void takeAway(Level level, BlockPos pos) {
        level.removeBlock(pos, false);
        if (isInSnow(level, pos) && level.getBlockState(pos.below()).isSolidRender(level, pos.below())) {
            level.setBlockAndUpdate(pos, Blocks.SNOW.defaultBlockState());
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ServerLevel level = params.getLevel();
        BlockPos pos = BlockPos.containing(params.getParameter(LootContextParams.ORIGIN));
        ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
        int fortune = tool == null ? 0 : tool.getEnchantmentLevel(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE));
        ItemStack drop = dropped(params, pos, 1 + level.random.nextInt(1 + fortune));
        return drop.isEmpty() ? List.of() : List.of(drop);
    }

    /** The block is already gone here, but not what it knew. */
    protected ItemStack dropped(LootParams.Builder params, BlockPos pos, int count) {
        return pieces(params.getLevel(), pos, count);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return pieces(level, pos, 1);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return !(entity instanceof EnderDragon);
    }
}
