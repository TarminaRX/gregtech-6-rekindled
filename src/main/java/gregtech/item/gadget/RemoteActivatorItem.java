package gregtech.item.gadget;

import com.mojang.serialization.Codec;
import gregtech.block.explosive.RemoteActivated;
import gregtech.registry.GTGadgets;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Remembers up to 64 blocks of every dimension, and sets off all of them that are near enough. */
public final class RemoteActivatorItem extends Item {
    public static final Codec<List<GlobalPos>> CODEC = GlobalPos.CODEC.listOf();
    public static final StreamCodec<ByteBuf, List<GlobalPos>> STREAM_CODEC = GlobalPos.STREAM_CODEC.apply(ByteBufCodecs.list());

    private static final int MOST_PER_DIMENSION = 64;
    /** In every direction. */
    private static final int REACH = 128;

    public RemoteActivatorItem() {
        super(new Properties());
    }

    private static List<GlobalPos> targets(ItemStack remote) {
        return new ArrayList<>(remote.getOrDefault(GTGadgets.REMOTE_TARGETS, List.of()));
    }

    private static void save(ItemStack remote, List<GlobalPos> targets) {
        if (targets.isEmpty()) remote.remove(GTGadgets.REMOTE_TARGETS);
        else remote.set(GTGadgets.REMOTE_TARGETS, List.copyOf(targets));
    }

    /** Sneaking and clicking adds a block, or takes it off the list. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack remote, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (level.isClientSide || player == null || !player.isShiftKeyDown()
                || !player.mayUseItemAt(context.getClickedPos(), context.getClickedFace(), remote)) return InteractionResult.PASS;
        List<GlobalPos> targets = targets(remote);
        GlobalPos clicked = GlobalPos.of(level.dimension(), context.getClickedPos().immutable());
        if (targets.remove(clicked)) {
            tell(player, "removed", true, clicked.pos());
        } else if (targets.stream().filter(target -> target.dimension() == level.dimension()).count() >= MOST_PER_DIMENSION) {
            tell(player, "full", false, clicked.pos());
        } else if (level.getBlockState(clicked.pos()).getBlock() instanceof RemoteActivated) {
            targets.add(clicked);
            tell(player, "added", true, clicked.pos());
        } else {
            tell(player, "impossible", false, clicked.pos());
        }
        save(remote, targets);
        return InteractionResult.SUCCESS;
    }

    private static void tell(Player player, String message, boolean isGood, BlockPos pos) {
        player.displayClientMessage(Component.translatable("message.gregtech.remote." + message), false);
        player.level().playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.5F, isGood ? 1 : 0.5F);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack remote = player.getItemInHand(hand);
        if (player.isShiftKeyDown() || !remote.has(GTGadgets.REMOTE_TARGETS)) return InteractionResultHolder.pass(remote);
        if (level.isClientSide) return InteractionResultHolder.success(remote);
        List<GlobalPos> targets = targets(remote);
        // What is out of reach stays on the list, and so does what is still there afterwards.
        targets.removeIf(target -> target.dimension() == level.dimension() && isInReach(player.position(), target.pos()) && !activate(level, target.pos()));
        save(remote, targets);
        level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 1, 1);
        return InteractionResultHolder.consume(remote);
    }

    /** @return whether it can be set off again. False if there is nothing any more */
    private static boolean activate(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof RemoteActivated block && block.activateRemotely(level, pos);
    }

    private static boolean isInReach(Vec3 from, BlockPos pos) {
        return Math.abs(pos.getX() - from.x) <= REACH && Math.abs(pos.getY() - from.y) <= REACH && Math.abs(pos.getZ() - from.z) <= REACH;
    }

    @Override
    public void appendHoverText(ItemStack remote, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GTGadgets.addDescription(this, lines);
    }
}
