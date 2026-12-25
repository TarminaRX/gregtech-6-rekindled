package gregtech.cover;

import gregtech.pipe.ConnectorBlock;
import gregtech.wire.redstone.RedstoneWireBlockEntity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/**
 * A redstone torch or repeater on a wire for redstone. The torch gives a signal while the wire has none, and the repeater a
 * full one as long as the wire has any. The wire itself is not connected on that side.
 */
public final class TorchCover extends FittingCover {
    private static final int ON = 0;
    private static final int OFF = 1;
    private static final int STRENGTH = 15;

    private final boolean isInverter;
    private final List<List<CoverPicture>> fronts;
    private final List<List<CoverPicture>> sides;

    /** @param folder below {@code textures/block/cover} */
    public TorchCover(String folder, boolean isInverter) {
        this.isInverter = isInverter;
        fronts = List.of(List.of(CoverPicture.of(folder + "/on/front")), List.of(CoverPicture.of(folder + "/off/front")));
        sides = List.of(List.of(CoverPicture.of(folder + "/on/side")), List.of(CoverPicture.of(folder + "/off/side")));
    }

    @Override
    protected boolean fits(CoverSide side) {
        return side.host() instanceof RedstoneWireBlockEntity;
    }

    @Override
    protected void onPlaced(CoverSide side) {
        if (side.host().getBlockState().getBlock() instanceof ConnectorBlock wire && ConnectorBlock.isConnected(side.host().getBlockState(), side.side())) {
            wire.disconnect(side.level(), side.pos(), side.side());
        }
    }

    @Override
    protected boolean allowsConnecting(CoverSide side) {
        return false;
    }

    @Override
    protected SoundEvent placingSound() {
        return SoundEvents.WOOD_BREAK;
    }

    @Override
    protected SoundEvent removingSound() {
        return SoundEvents.WOOD_BREAK;
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void afterBlock(CoverSide side, long time) {
        if (!(side.host() instanceof RedstoneWireBlockEntity wire)) return;
        int design = wire.redstone() > 0 == isInverter ? OFF : ON;
        if (side.design() == design) return;
        side.setDesign(design);
        side.updateNeighbours();
    }

    @Override
    protected int signal(CoverSide side, int withoutCover, boolean isStrong) {
        return side.design() == ON ? STRENGTH : 0;
    }

    @Override
    public int rodWidth() {
        return 2;
    }

    @Override
    public boolean isRod() {
        return true;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return fronts.get(design & 1);
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return face == Face.FRONT ? surface(design) : List.of();
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return sides.get(design & 1);
    }
}
