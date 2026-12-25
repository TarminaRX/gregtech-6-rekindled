package gregtech.machine.storage.garbage;

import com.mojang.serialization.MapCodec;
import gregtech.registry.GTStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Gives back what was thrown away anywhere in the world. Only admins can get one, and nobody can pick it up. */
public final class GarbageDumpBlock extends BaseEntityBlock {
    public GarbageDumpBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<GarbageDumpBlock> codec() {
        return simpleCodec(GarbageDumpBlock::new);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GarbageDumpBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTStorage.GARBAGE_DUMP_ENTITY.get(), (tickLevel, pos, tickState, dump) -> dump.tick());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GarbageBinBlock.addTooltips("garbage_dump", lines);
        lines.add(Component.translatable("tooltip.gregtech.container.admin_only").withStyle(ChatFormatting.RED));
    }
}
