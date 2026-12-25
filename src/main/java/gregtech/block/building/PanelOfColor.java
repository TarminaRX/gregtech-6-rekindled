package gregtech.block.building;

import gregtech.GregTech;
import gregtech.cover.CoverPicture;
import gregtech.cover.PanelCover;

import java.util.List;

/** Concrete, foam or asphalt in front of a machine. One walks faster on machines with asphalt on top, see {@link Walking}. */
public final class PanelOfColor extends PanelCover {
    private static final int OPAQUE = 0xFF000000;

    private final boolean isAsphalt;

    public PanelOfColor(PanelItem panel) {
        super(List.of(List.of(new CoverPicture(GregTech.id("block/building/" + panel.kind().path()),
                OPAQUE | BuildingKind.rgb(panel.color()), false))), true, true);
        isAsphalt = panel.kind() == BuildingKind.ASPHALT;
    }

    boolean isAsphalt() {
        return isAsphalt;
    }
}
