package gregtech.block.misc;

import gregtech.material.Material;
import gregtech.registry.GTMiscBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A coin. Coins that lie around for ten seconds gather in piles. */
public final class CoinItem extends BlockItem {
    static final int LIFESPAN = 200;

    private final Material material;

    public CoinItem(CoinBlock block, Material material) {
        super(block, new Properties());
        this.material = material;
    }

    /** What kind of coin it is, or null if it is something else. */
    public static @Nullable CoinData dataOf(ItemStack stack) {
        return stack.getItem() instanceof CoinItem coin ? new CoinData(coin.material.name(), stack.getOrDefault(GTMiscBlocks.COIN_PICTURE, CoinPicture.SMOOTH)) : null;
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, @Nullable Player player, ItemStack stack, BlockState state) {
        boolean changed = super.updateCustomBlockEntityTag(pos, level, player, stack, state);
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof CoinBlockEntity coins)) return changed;
        coins.setCoin(dataOf(stack));
        return true;
    }

    /** The first one goes to where the click was. */
    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) return false;
        BlockPos pos = context.getClickedPos();
        Vec3 hit = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        if (!context.getLevel().isClientSide && context.getLevel().getBlockEntity(pos) instanceof CoinBlockEntity coins) coins.add(CoinBlockEntity.pileAt(hit.x, hit.z), 1);
        return true;
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return LIFESPAN;
    }

    /** @return whether some are left, which stay for as long again */
    static boolean gather(ItemEntity entity) {
        Level level = entity.level();
        ItemStack stack = entity.getItem();
        CoinData coin = dataOf(stack);
        if (coin == null || !entity.onGround()) return true;
        BlockPos middle = entity.blockPosition();
        BlockPos[] places = new BlockPos[1 + Direction.values().length];
        Direction[] around = {null, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};
        for (int i = 0; i < places.length; i++) places[i] = around[i] == null ? middle : middle.relative(around[i]);
        int left = stack.getCount();
        for (BlockPos pos : places) {
            if (left > 0 && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CoinBlockEntity coins && coins.isOf(coin)) left -= coins.pour(left, level.random);
        }
        for (BlockPos pos : places) {
            if (left == 0 || !level.isInWorldBounds(pos) || !level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced()) continue;
            level.setBlockAndUpdate(pos, GTMiscBlocks.COIN.get().defaultBlockState());
            if (!(level.getBlockEntity(pos) instanceof CoinBlockEntity coins)) continue;
            coins.setCoin(coin);
            left -= coins.pour(left, level.random);
        }
        entity.setItem(stack.copyWithCount(left));
        return left > 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        CoinData coin = dataOf(stack);
        MutableComponent name = Component.literal(material.displayName());
        lines.add((coin.picture().unique() ? name.append(Component.translatable("tooltip.gregtech.coin.unique")) : name).withStyle(ChatFormatting.AQUA));
    }
}
