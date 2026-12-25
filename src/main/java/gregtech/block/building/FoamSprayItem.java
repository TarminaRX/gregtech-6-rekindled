package gregtech.block.building;

import gregtech.registry.GTBuildingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;

/** Sprays construction foam: a block, a line, a wall, and halves of them. Sneaking and clicking switches between those. */
public final class FoamSprayItem extends FoamCanItem {
    private static final int LINE = 4;
    /** Looking further down or up than this counts as looking straight down or up. */
    private static final float STEEP = 65;

    /** In the order of the original, whose names they have in the language file. */
    public enum Mode {
        BLOCK, LINE, AREA, SLAB, SLAB_AREA;

        private static final int WITH_OWNER = 3;

        /** There are no slabs with an owner. */
        Mode next(boolean isOwned) {
            return values()[(ordinal() + 1) % (isOwned ? WITH_OWNER : values().length)];
        }

        public String translationKey() {
            return "message.gregtech.foam_spray." + name().toLowerCase(Locale.ROOT);
        }
    }

    private final DyeColor color;
    private final boolean isOwned;

    /** @param isOwned whether only the one who sprayed it can break the foam once it is dry */
    public FoamSprayItem(DyeColor color, boolean isOwned) {
        super(null);
        this.color = color;
        this.isOwned = isOwned;
    }

    public static Mode mode(ItemStack can) {
        return Mode.values()[Math.floorMod(can.getOrDefault(GTBuildingBlocks.SPRAY_MODE, 0), Mode.values().length)];
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack can = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(can);
        if (!level.isClientSide) {
            Mode next = mode(can).next(isOwned);
            can.set(GTBuildingBlocks.SPRAY_MODE, next.ordinal());
            player.displayClientMessage(Component.translatable(next.translationKey()), false);
        }
        return InteractionResultHolder.sidedSuccess(can, level.isClientSide);
    }

    @Override
    protected MutableComponent state(boolean isUsed) {
        return isOwned ? super.state(isUsed).append(Component.translatable("tooltip.gregtech.spray_can.owned")) : super.state(isUsed);
    }

    @Override
    protected boolean leavesBlockAlone(Player player) {
        return player.isShiftKeyDown();
    }

    @Override
    protected int spray(ItemStack can, UseOnContext context, Player player, int left) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockState state = level.getBlockState(clicked);
        if (state.getBlock() instanceof Foamable foamable && !foamable.hasFoam(level, clicked, state)) {
            // Things without a place for foam, such as concrete, are walls like any other.
            if (foamable.applyFoam(level, clicked, state, player, color, isOwned)) return BLOCK;
        }
        Direction face = context.getClickedFace();
        Direction ahead = lookingAlong(player);
        BlockPos first = clicked.relative(face);
        return switch (mode(can)) {
            case BLOCK -> place(level, first, player, left);
            case LINE -> {
                int used = 0;
                for (int i = 0; i < LINE; i++) {
                    int more = place(level, first.relative(ahead, i), player, left - used);
                    if (more == 0) break;
                    used += more;
                }
                yield used;
            }
            case AREA -> {
                int used = 0;
                for (BlockPos pos : area(first, ahead.getAxis())) used += place(level, pos, player, left - used);
                yield used;
            }
            case SLAB -> placeSlab(level, first, face.getOpposite(), left);
            case SLAB_AREA -> {
                int used = 0;
                for (BlockPos pos : area(first, ahead.getAxis())) used += placeSlab(level, pos, ahead, left - used);
                yield used;
            }
        };
    }

    /** Three by three blocks across the view. */
    private static Iterable<BlockPos> area(BlockPos middle, Axis view) {
        int x = view == Axis.X ? 0 : 1;
        int y = view == Axis.Y ? 0 : 1;
        int z = view == Axis.Z ? 0 : 1;
        return BlockPos.betweenClosed(middle.offset(-x, -y, -z), middle.offset(x, y, z));
    }

    private static Direction lookingAlong(Player player) {
        if (player.getXRot() >= STEEP) return Direction.DOWN;
        if (player.getXRot() <= -STEEP) return Direction.UP;
        return player.getDirection();
    }

    private int place(Level level, BlockPos pos, Player player, int left) {
        if (left < BLOCK || !level.isEmptyBlock(pos)) return 0;
        boolean isPlaced = isOwned
                ? OwnedFoamBlock.place(level, pos, player, color, GTBuildingBlocks.OWNED_FOAM.get().defaultBlockState())
                : level.setBlock(pos, GTBuildingBlocks.block(BuildingKind.FRESH_FOAM, color).get().defaultBlockState(), Block.UPDATE_ALL);
        return isPlaced ? BLOCK : 0;
    }

    private int placeSlab(Level level, BlockPos pos, Direction against, int left) {
        if (left < SLAB || !level.isEmptyBlock(pos)) return 0;
        BlockState slab = GTBuildingBlocks.slab(BuildingKind.FRESH_FOAM, color).get().defaultBlockState().setValue(ColoredSlabBlock.SIDE, against);
        return level.setBlock(pos, slab, Block.UPDATE_ALL) ? SLAB : 0;
    }
}
