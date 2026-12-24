package gregtech.machine.burningbox;

import gregtech.machine.GTItemAbilities;
import gregtech.machine.HeatDamage;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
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

/** Burns solid fuel and heats the block above. It has no screen: everything happens by clicking its front. */
public final class SolidBurningBoxBlock extends MachineBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** Slightly lower than a full block, so that whoever stands on it touches the hot top. */
    private static final VoxelShape COLLISION_SHAPE = Block.box(0, 0, 0, 16, 14, 16);
    private static final int BURNING_HARDNESS_FACTOR = 16;
    private static final int FLINT_AND_STEEL_CHANCE = 30;

    private final long rate;
    private final int efficiency;

    public SolidBurningBoxBlock(MachineDefinition definition) {
        super(definition);
        this.rate = definition.parameters().getLong("gt.output");
        this.efficiency = definition.parameters().getInt("gt.eff");
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    /** Heat given off per tick. */
    public long rate() {
        return rate;
    }

    /** How much of the fuel's energy becomes heat, in 1/10000. */
    public int efficiency() {
        return efficiency;
    }

    @Override
    public boolean canTurn(BlockState state) {
        return !state.getValue(LIT);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolidBurningBoxBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, GTMachines.SOLID_BURNING_BOX_ENTITY.get(), level.isClientSide
                ? (tickLevel, pos, tickState, box) -> BurningParticles.spawn(tickLevel, pos, tickState)
                : (tickLevel, pos, tickState, box) -> box.tick(tickLevel, pos, tickState));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPE;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        float progress = super.getDestroyProgress(state, player, level, pos);
        return state.getValue(LIT) ? progress / BURNING_HARDNESS_FACTOR : progress;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && state.getValue(LIT)) HeatDamage.apply(entity, Math.min(10, rate / 10F));
    }

    /** Lighters and extinguishers, including those of other mods, work through this. */
    @Override
    public @Nullable BlockState getToolModifiedState(
            BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        if (context.getClickedFace() == state.getValue(FACING) && context.getItemInHand().canPerformAction(ability)) {
            if (ability == ItemAbilities.FIRESTARTER_LIGHT) return state.setValue(LIT, true);
            if (ability == GTItemAbilities.EXTINGUISH) return state.setValue(LIT, false);
        }
        return super.getToolModifiedState(state, context, ability, simulate);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty() || hit.getDirection() != state.getValue(FACING)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (held.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT) || held.canPerformAction(GTItemAbilities.EXTINGUISH)) {
            if (!failsToSpark(held, level, player)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        } else if (!level.isClientSide && level.getBlockEntity(pos) instanceof SolidBurningBoxBlockEntity box) {
            box.handAccess().useItem(player, hand);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Flint and steel only works sometimes in GregTech. Decided on the server alone, so the client never guesses. */
    private static boolean failsToSpark(ItemStack held, Level level, Player player) {
        return held.is(Items.FLINT_AND_STEEL) && !level.isClientSide && !player.hasInfiniteMaterials()
                && level.random.nextInt(100) >= FLINT_AND_STEEL_CHANCE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(FACING)) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SolidBurningBoxBlockEntity box) {
            if (player.isOnFire()) {
                level.setBlockAndUpdate(pos, state.setValue(LIT, true));
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS);
            } else {
                box.handAccess().useEmptyHand(player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
