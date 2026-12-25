package gregtech.machine.storage;

import gregtech.machine.MachineDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Only opens in front, and only for the right person: a mechanical one for whoever used it first, the other kind for
 * whoever has the key. Nobody else can turn it, put covers on it or take it down, and no pipe gets anything out of it.
 */
public final class SafeBlock extends ContainerBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether somebody has unlocked it. Always false for those without a lock. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    /** Nobody is that patient, but at least the original's cracks appear. */
    private static final float SLOWEST_PROGRESS = 0.0001F;

    private final boolean hasLock;

    public SafeBlock(MachineDefinition definition, boolean hasLock) {
        super(definition);
        this.hasLock = hasLock;
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    public boolean hasLock() {
        return hasLock;
    }

    int slots() {
        return definition().parameters().getInt("gt.invsize");
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, facingTowardsPlayer(context));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SafeBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.playSound(placer instanceof Player player ? player : null, pos, SoundType.ANVIL.getStepSound(), SoundSource.BLOCKS,
                (SoundType.ANVIL.getVolume() + 1) / 2, SoundType.ANVIL.getPitch() * 0.8F);
        // Otherwise the first one to touch it is the owner.
        if (placer instanceof Player player && player.isSecondaryUseActive()) mayUse(level, pos, player);
    }

    static boolean mayUse(BlockGetter level, BlockPos pos, Player player) {
        return !(level.getBlockEntity(pos) instanceof SafeBlockEntity safe) || safe.mayUse(player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(FACING)) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SafeBlockEntity safe && safe.mayUse(player)) safe.open(player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return mayUse(level, pos, player) ? Math.max(super.getDestroyProgress(state, player, level, pos), SLOWEST_PROGRESS) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(tooltip(hasLock ? "key_controlled" : "owner_controlled").withStyle(ChatFormatting.GOLD));
        super.appendHoverText(stack, context, lines, flag);
        lines.add(toolTooltip("facing"));
    }
}
