package gregtech.cover;

import java.util.List;
import java.util.stream.IntStream;

/** Sets a block to the strength of the signal in front of it. */
public final class RedstoneSelectorCover extends SelectorCover {
    private final List<List<CoverPicture>> pictures = numbers("redstoneselector");

    /** @param folder below {@code textures/block/cover} */
    static List<List<CoverPicture>> numbers(String folder) {
        CoverPicture underlay = CoverPicture.of(folder + "/underlay");
        return IntStream.range(0, NUMBERS).mapToObj(number -> List.of(underlay, CoverPicture.glowing(folder + "/" + number))).toList();
    }

    @Override
    protected void onPlaced(CoverSide side) {
        onNeighbourChanged(side);
    }

    @Override
    protected void onNeighbourChanged(CoverSide side) {
        if (!side.isStopped()) select(side, side.signalInFront());
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return pictures.get(number(design));
    }
}
