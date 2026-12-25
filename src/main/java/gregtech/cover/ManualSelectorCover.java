package gregtech.cover;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Sets a block to a number that is entered with buttons. */
public final class ManualSelectorCover extends SelectorCover {
    private final List<List<CoverPicture>> pictures = RedstoneSelectorCover.numbers("manualselector");

    @Override
    protected void onPlaced(CoverSide side) {
        showSetting(side);
    }

    @Override
    protected void onNeighbourChanged(CoverSide side) {
        if (!side.isStopped()) showSetting(side);
    }

    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        if (side.isStopped() || context.getClickedFace() != side.side()) return false;
        int number = Buttons.clicked(context).pressed(number(side.design()));
        if (number >= 0 && !player.level().isClientSide) select(side, number);
        return number >= 0;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return pictures.get(number(design));
    }
}
