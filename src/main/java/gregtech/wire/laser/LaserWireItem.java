package gregtech.wire.laser;

import gregtech.pipe.ConnectorItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Connects a wire to what it is placed against. */
public final class LaserWireItem extends BlockItem {
    private final LaserWireBlock wire;

    public LaserWireItem(LaserWireBlock wire) {
        super(wire, new Properties().stacksTo(wire.definition().stackSize()));
        this.wire = wire;
    }

    /** It leaves enough room to be placed where somebody stands. */
    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        return true;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Direction placedAgainst = ConnectorItem.placedAgainst(context);
        if (!super.placeBlock(context, state)) return false;
        if (!context.getLevel().isClientSide) wire.connectAfterPlacing(context.getLevel(), context.getClickedPos(), placedAgainst, context.getPlayer());
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.laser_wire.lossless").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.wire.wire_cutter").withStyle(ChatFormatting.DARK_GRAY));
    }
}
