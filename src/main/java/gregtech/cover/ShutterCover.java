package gregtech.cover;

import gregtech.pipe.ConnectorBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.function.Consumer;

/** Closes its side while a cover controller stops it, and opens pipes and wires when it does not. Inverted, it is the other way round. */
public final class ShutterCover extends ToggledCover {
    public ShutterCover() {
        super("shutter", "shutter");
    }

    private static boolean isClosed(CoverSide side) {
        return side.isStopped() != isInverted(side);
    }

    @Override
    void onToggled(CoverSide side) {
        onStopped(side, side.isStopped());
    }

    @Override
    protected void onStopped(CoverSide side, boolean stopped) {
        if (!(side.host().getBlockState().getBlock() instanceof ConnectorBlock connector)) return;
        if (isClosed(side)) connector.disconnect(side.level(), side.pos(), side.side());
        else connector.connect(side.level(), side.pos(), side.side());
    }

    @Override
    protected boolean blocksItemIn(CoverSide side, ItemStack stack) {
        return isClosed(side);
    }

    @Override
    protected boolean blocksItemOut(CoverSide side, ItemStack stack) {
        return isClosed(side);
    }

    @Override
    protected boolean blocksFluidIn(CoverSide side, FluidStack fluid) {
        return isClosed(side);
    }

    @Override
    protected boolean blocksFluidOut(CoverSide side, FluidStack fluid) {
        return isClosed(side);
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("cover_controller"));
        lines.accept(line("screwdriver"));
    }
}
