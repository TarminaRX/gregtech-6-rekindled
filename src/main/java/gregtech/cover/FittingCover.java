package gregtech.cover;

import gregtech.tool.ToolProperties;
import net.minecraft.world.item.context.UseOnContext;

import java.util.ArrayList;
import java.util.List;

/** A cover that is built into the side of a block, which can still be used. */
abstract class FittingCover extends Cover {
    static final CoverPicture BASE = CoverPicture.of("base");

    @Override
    protected boolean blocksClicks() {
        return false;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        return LEAVE_TO_BLOCK;
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return face == Face.FRONT ? onBase(surface(design)) : holder(design);
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return List.of(BASE);
    }

    static List<CoverPicture> onBase(List<CoverPicture> pictures) {
        List<CoverPicture> all = new ArrayList<>(List.of(BASE));
        all.addAll(pictures);
        return all;
    }

    @Override
    public boolean showsConnection() {
        return false;
    }
}
