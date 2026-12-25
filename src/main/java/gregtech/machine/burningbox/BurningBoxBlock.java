package gregtech.machine.burningbox;

import gregtech.machine.GTItemAbilities;
import gregtech.machine.HeatDamage;
import gregtech.machine.Lighters;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/** Heats the block above with a fire behind its front. */
public abstract class BurningBoxBlock extends MachineBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** Slightly lower than a full block, so that whoever stands on it touches the hot top. */
    public static final VoxelShape COLLISION_SHAPE = Block.box(0, 0, 0, 16, 14, 16);
    private static final int BURNING_HARDNESS_FACTOR = 16;

    private final long rate;
    private final int efficiency;

    protected BurningBoxBlock(MachineDefinition definition) {
        super(definition);
        this.rate = definition.parameters().getLong("gt.output");
        this.efficiency = definition.parameters().getInt("gt.eff");
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    /** Heat given off per tick. */
    public final long rate() {
        return rate;
    }

    /** How much of the fuel's energy becomes heat, in 1/10000. */
    public final int efficiency() {
        return efficiency;
    }

    /** What a click on its front with an item does, if that is nothing to light or extinguish it with. */
    protected ItemInteractionResult useItemOnFront(Level level, BlockPos pos, Player player, InteractionHand hand) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** What an empty hand does. */
    protected InteractionResult useEmptyHandOnFront(Level level, BlockPos pos, Player player) {
        return InteractionResult.PASS;
    }

    /** Whether touching its top hurts. */
    protected boolean isHot(BlockState state, Level level, BlockPos pos) {
        return state.getValue(LIT);
    }

    /** How much longer it takes to pick it up while it burns. */
    protected int burningHardness() {
        return BURNING_HARDNESS_FACTOR;
    }

    @Override
    public final boolean canTurn(BlockState state) {
        return !state.getValue(LIT);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    protected final VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPE;
    }

    @Override
    protected final float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        float progress = super.getDestroyProgress(state, player, level, pos);
        return state.getValue(LIT) ? progress / burningHardness() : progress;
    }

    @Override
    protected final void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && isHot(state, level, pos)) HeatDamage.apply(entity, Math.min(10, rate / 10F));
    }

    /** Lighters and extinguishers, including those of other mods, work through this. */
    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        if (context.getClickedFace() == state.getValue(FACING) && context.getItemInHand().canPerformAction(ability)) {
            if (ability == ItemAbilities.FIRESTARTER_LIGHT) return state.setValue(LIT, true);
            if (ability == GTItemAbilities.EXTINGUISH) return state.setValue(LIT, false);
        }
        return super.getToolModifiedState(state, context, ability, simulate);
    }

    @Override
    protected final ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                                    Player player, InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty() || hit.getDirection() != state.getValue(FACING)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (held.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT) || held.canPerformAction(GTItemAbilities.EXTINGUISH)) {
            return Lighters.failsToSpark(held, level, player, hand) ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                    : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return useItemOnFront(level, pos, player, hand);
    }

    @Override
    protected final InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(FACING) || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!player.isOnFire()) return useEmptyHandOnFront(level, pos, player);
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(LIT, true));
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
