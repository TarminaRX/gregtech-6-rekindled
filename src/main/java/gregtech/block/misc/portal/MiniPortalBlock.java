package gregtech.block.misc.portal;

import com.mojang.serialization.MapCodec;
import gregtech.machine.GTItemAbilities;
import gregtech.machine.Lighters;
import gregtech.pipe.item.ItemGateway;
import gregtech.registry.GTMiscBlocks;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A portal for pipes and wires: whatever goes in on one side comes out at the other end, in another dimension. */
public final class MiniPortalBlock extends BaseEntityBlock implements ToolTarget, ItemGateway {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final PortalKind kind;

    public MiniPortalBlock(PortalKind kind) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.STONE).strength(kind.hardness, kind.resistance)
                .requiresCorrectToolForDrops().noOcclusion().isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<MiniPortalBlock> codec() {
        return simpleCodec(properties -> new MiniPortalBlock(kind));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    public PortalKind kind() {
        return kind;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MiniPortalBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTMiscBlocks.MINI_PORTAL_ENTITY.get(), (tickLevel, pos, tickState, portal) -> portal.tick());
    }

    // Opening and closing

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (kind == PortalKind.END) {
            if (!held.is(Items.ENDER_EYE)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) {
                set(level, pos, player, true, SoundEvents.PORTAL_AMBIENT);
                held.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean lights = Lighters.isLighter(held);
        if (!lights && !held.canPerformAction(GTItemAbilities.EXTINGUISH)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (lights && Lighters.failsToSpark(held, level, player, hand)) return ItemInteractionResult.CONSUME;
        // A lighter closes an open portal as well.
        set(level, pos, player, lights && !state.getValue(ACTIVE), lights ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRE_EXTINGUISH);
        if (held.isDamageableItem()) held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        else if (lights) held.consume(1, player);
        return ItemInteractionResult.CONSUME;
    }

    /** Whoever is on fire can light it with their bare hands. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (kind != PortalKind.NETHER || !player.isOnFire() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) set(level, pos, player, !state.getValue(ACTIVE), SoundEvents.FLINTANDSTEEL_USE);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void set(Level level, BlockPos pos, Player player, boolean open, SoundEvent sound) {
        if (!(level.getBlockEntity(pos) instanceof MiniPortalBlockEntity portal)) return;
        portal.setOpen(open);
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 1);
        if (portal.target() != null) player.displayClientMessage(place(portal.target().getBlockPos()), false);
    }

    private static Component place(BlockPos pos) {
        return Component.literal("X: " + pos.getX() + "   Y: " + pos.getY() + "   Z: " + pos.getZ());
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof MiniPortalBlockEntity portal)) return 0;
        ToolTarget.tell(context, portal.target() == null ? Component.translatable("message.gregtech.mini_portal.no_target") : place(portal.target().getBlockPos()));
        return LOOKING;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE) || kind != PortalKind.NETHER) return;
        for (int i = 0; i < 4; i++) {
            level.addParticle(ParticleTypes.PORTAL, pos.getX() + random.nextFloat(), pos.getY() + random.nextFloat(), pos.getZ() + random.nextFloat(),
                    (random.nextFloat() - 0.5) * 0.5, (random.nextFloat() - 0.5) * 0.5, (random.nextFloat() - 0.5) * 0.5);
        }
    }

    // Redstone

    @Override
    protected boolean isSignalSource(BlockState state) {
        return state.getValue(ACTIVE);
    }

    /** @param direction from whoever asks to this block */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof MiniPortalBlockEntity portal ? portal.signalAt(direction.getOpposite()) : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MiniPortalBlockEntity portal ? portal.comparatorSignal() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        String own = "mini_portal." + (kind == PortalKind.NETHER ? "nether" : "end");
        for (String line : new String[] {"mini_portal.everything", "mini_portal.closest", own + ".dimensions", own + ".tolerance"}) lines.add(line(line, ChatFormatting.AQUA));
        lines.add(line(own + ".activation", ChatFormatting.GOLD));
        lines.add(line("mini_portal.chunk_loader", ChatFormatting.GOLD));
    }

    private static Component line(String key, ChatFormatting color) {
        return Component.translatable("tooltip.gregtech." + key).withStyle(color);
    }
}
