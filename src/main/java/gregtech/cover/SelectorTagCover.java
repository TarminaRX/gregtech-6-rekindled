package gregtech.cover;

import java.util.List;

/** Sets a block to the number on the tag for as long as it is there. */
public final class SelectorTagCover extends FittingCover {
    private final int number;
    private final List<CoverPicture> pictures;

    /** @param number up to {@link Adjustable#HIGHEST}; tags with higher ones are no covers */
    public SelectorTagCover(int number) {
        this.number = number;
        this.pictures = List.of(CoverPicture.of("selectortag/underlay"), CoverPicture.glowing("selectortag/" + number));
    }

    @Override
    protected boolean fits(CoverSide side) {
        return side.host() instanceof Adjustable;
    }

    @Override
    protected void onPlaced(CoverSide side) {
        if (side.host() instanceof Adjustable block) block.adjust(number);
    }

    @Override
    protected void onRemoved(CoverSide side) {
        if (side.host() instanceof Adjustable block) block.adjust(0);
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void beforeBlock(CoverSide side, long time) {
        onPlaced(side);
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return pictures;
    }
}
