package gregtech.machine.storage.garbage;

import com.mojang.serialization.MapCodec;
import gregtech.machine.storage.CoverLimits;
import gregtech.machine.storage.SlotsMenu;
import gregtech.registry.GTStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Makes items and fluids disappear every five seconds, unless it gets redstone. */
public final class GarbageBinBlock extends BaseEntityBlock implements CoverLimits {
    private static final int TOOLTIPS = 3;

    public GarbageBinBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<GarbageBinBlock> codec() {
        return simpleCodec(GarbageBinBlock::new);
    }

    @Override
    public boolean takesCovers() {
        return false;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return false;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GarbageBinBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTStorage.GARBAGE_BIN_ENTITY.get(), (tickLevel, pos, tickState, bin) -> bin.tick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GarbageBinBlockEntity bin) SlotsMenu.openTrash(player, bin);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GarbageBinBlockEntity bin) bin.hurry();
    }

    /** Whoever breaks it does not get back what is in there. The original forgets it altogether, but a dump may as well have it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof GarbageBinBlockEntity bin) bin.throwAway();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        addTooltips("garbage_bin", lines);
    }

    static void addTooltips(String key, List<Component> lines) {
        for (int line = 1; line <= TOOLTIPS; line++) {
            lines.add(Component.translatable("tooltip.gregtech.container." + key + "." + line).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
