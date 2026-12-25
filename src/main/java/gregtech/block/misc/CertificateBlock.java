package gregtech.block.misc;

import gregtech.registry.GTMiscBlocks;
import gregtech.tool.Turnable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Hangs on a wall and says who has supported the original mod. Its name decides whether it is worth anything. */
public final class CertificateBlock extends Block implements EntityBlock, Turnable {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Supporters.Rank> RANK = EnumProperty.create("rank", Supporters.Rank.class);
    private static final float STEEP = 65;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.NORTH, box(1, 1, 15, 15, 15, 16), Direction.SOUTH, box(1, 1, 0, 15, 15, 1),
            Direction.WEST, box(15, 1, 1, 16, 15, 15), Direction.EAST, box(0, 1, 1, 1, 15, 15),
            Direction.DOWN, box(1, 15, 1, 15, 16, 15), Direction.UP, box(1, 0, 1, 15, 1, 15)));

    public CertificateBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).sound(SoundType.STONE).strength(0.5F, 0.3F).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(RANK, Supporters.Rank.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RANK);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public CertificateBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CertificateBlockEntity(pos, state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        float pitch = context.getPlayer() == null ? 0 : context.getPlayer().getXRot();
        Direction front = pitch >= STEEP ? Direction.UP : pitch <= -STEEP ? Direction.DOWN : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, front).setValue(RANK, rankOf(context.getItemInHand()));
    }

    private static Supporters.Rank rankOf(ItemStack certificate) {
        Component name = certificate.get(DataComponents.CUSTOM_NAME);
        return name == null ? Supporters.Rank.NONE : Supporters.rankOf(name.getString());
    }

    /** Whoever hangs one up with a name on it does not get another one, even if it is not their own name. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        if (name != null && level.getServer() != null && !level.isClientSide) SupporterGifts.of(level.getServer()).remember(name.getString());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof CertificateBlockEntity certificate)) return InteractionResult.SUCCESS;
        Supporters.Rank rank = state.getValue(RANK);
        player.displayClientMessage(rank == Supporters.Rank.NONE || certificate.getCustomName() == null ? Component.translatable("message.gregtech.certificate.invalid")
                : Component.translatable("message.gregtech.certificate.owner", certificate.getCustomName().copy()
                        .withStyle(rank == Supporters.Rank.GOLD ? ChatFormatting.YELLOW : ChatFormatting.AQUA)), false);
        return InteractionResult.CONSUME;
    }

    /** Not even an explosion takes it away. */
    @Override
    protected void onExplosionHit(BlockState state, Level level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> drops) {}

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = GTMiscBlocks.CERTIFICATE.toStack();
        if (level.getBlockEntity(pos) instanceof CertificateBlockEntity certificate) stack.applyComponents(certificate.collectComponents());
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.certificate").withStyle(ChatFormatting.DARK_GRAY));
    }
}
