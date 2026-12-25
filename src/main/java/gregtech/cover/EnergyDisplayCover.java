package gregtech.cover;

import java.util.List;
import java.util.stream.IntStream;

/** Shows how much energy a machine holds, in ten steps. */
public final class EnergyDisplayCover extends FittingCover {
    private static final int STEPS = 10;

    private final List<List<CoverPicture>> pictures = IntStream.rangeClosed(0, STEPS)
            .mapToObj(step -> List.of(CoverPicture.of("energydisplay/underlay"), CoverPicture.glowing("energydisplay/" + step))).toList();

    @Override
    protected boolean fits(CoverSide side) {
        return CoverHosts.canWork(side) && Machines.energyOf(side.host(), side.side()) != null;
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void afterBlock(CoverSide side, long time) {
        Gauge energy = Machines.energyOf(side.host(), side.side());
        if (energy != null) side.setDesign(energy.steps(STEPS));
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return pictures.get(Math.clamp(design, 0, STEPS));
    }
}
