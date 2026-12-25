package gregtech.block.building;

import gregtech.registry.GTBuildingBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * A can that sprays something onto a block. It holds enough for 256 blocks or twice as many slabs, and leaves an empty can
 * behind. The hardener and the remover are plain ones, {@link FoamSprayItem} makes foam.
 *
 * <p>A full can and one that has been used are two items in the original. Here a full one just has no number on it.
 */
public class FoamCanItem extends Item {
    /** In tenths of a block. */
    public static final int CAPACITY = 2560;
    static final int BLOCK = 10;
    static final int SLAB = 5;

    /** What a can does to foam. */
    public enum Effect {
        HARDEN {
            @Override
            boolean apply(Foamable foam, Level level, BlockPos pos, BlockState state, Player player) {
                return foam.dryFoam(level, pos, state);
            }
        },
        REMOVE {
            @Override
            boolean apply(Foamable foam, Level level, BlockPos pos, BlockState state, Player player) {
                return foam.removeFoam(level, pos, state, player);
            }
        };

        abstract boolean apply(Foamable foam, Level level, BlockPos pos, BlockState state, Player player);
    }

    private final Effect effect;

    /** @param effect null if a subclass does something else */
    public FoamCanItem(Effect effect) {
        super(new Properties());
        this.effect = effect;
    }

    /**
     * Sprays at a block, on the server only.
     *
     * @param left how much is in the can
     * @return how much was used
     */
    protected int spray(ItemStack can, UseOnContext context, Player player, int left) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof Foamable foam) || !effect.apply(foam, level, pos, state, player)) return 0;
        boolean isFreshSlab = state.getBlock() instanceof ColoredSlabBlock slab && slab.kind() == BuildingKind.FRESH_FOAM;
        return isFreshSlab ? SLAB : BLOCK;
    }

    /** Whether a click with it does nothing to the block. */
    protected boolean leavesBlockAlone(Player player) {
        return false;
    }

    public static int left(ItemStack can) {
        return can.getOrDefault(GTBuildingBlocks.SPRAY_LEFT, CAPACITY);
    }

    @Override
    public final InteractionResult onItemUseFirst(ItemStack can, UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getLevel().isClientSide || player == null || can.getCount() != 1 || leavesBlockAlone(player)
                || !player.mayUseItemAt(context.getClickedPos(), context.getClickedFace(), can)) return InteractionResult.PASS;
        boolean isFree = player.hasInfiniteMaterials();
        int used = spray(can, context, player, isFree ? CAPACITY : left(can));
        if (used <= 0) return InteractionResult.PASS;
        if (isFree) return InteractionResult.SUCCESS;
        int left = left(can) - used;
        if (left > 0) can.set(GTBuildingBlocks.SPRAY_LEFT, left);
        else player.setItemInHand(context.getHand(), GTBuildingBlocks.EMPTY_CAN.toStack());
        return InteractionResult.SUCCESS;
    }

    protected MutableComponent state(boolean isUsed) {
        return Component.translatable("tooltip.gregtech.spray_can." + (isUsed ? "used" : "full"));
    }

    protected MutableComponent description() {
        return Component.translatable(getDescriptionId() + ".tooltip");
    }

    @Override
    public void appendHoverText(ItemStack can, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(state(can.has(GTBuildingBlocks.SPRAY_LEFT)).withStyle(ChatFormatting.GRAY));
        lines.add(description().withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.gregtech.spray_can.left", left(can) / BLOCK + "." + left(can) % BLOCK).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.gregtech.spray_can.unstackable").withStyle(ChatFormatting.GRAY));
    }
}
