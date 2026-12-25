package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.WrenchItem;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Stops all other covers of the block, unless there is a signal. */
public final class CoverControllerCover extends RedstoneCover {
    private static final List<CoverPicture> OWN_BASE = List.of(CoverPicture.of("coverswitch/base"));

    public CoverControllerCover() {
        super("coverswitch/circuit", "controller");
    }

    @Override
    void update(CoverSide side) {
        side.covers().setStopped(!isWanted(side));
    }

    /** As in the original, the others stay as they are now, also if nothing can start them again but another controller. */
    @Override
    protected void onRemoved(CoverSide side) {
        update(side);
    }

    /** Its edges stand for the sides next to it, as they do for a wrench. Clicks there go to the covers of those. */
    private static Direction clickedSide(CoverSide side, UseOnContext context) {
        if (context.getClickedFace() != side.side()) return side.side();
        return WrenchItem.targetSide(side.side(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos())));
    }

    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        Direction clicked = clickedSide(side, context);
        CoverSide other = clicked == side.side() ? null : side.covers().at(clicked);
        return other != null && other.cover().click(other, player, context);
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        Direction clicked = clickedSide(side, context);
        if (clicked != side.side()) {
            CoverSide other = side.covers().at(clicked);
            return other == null ? 0 : other.cover().useTool(other, tool, context);
        }
        long effort = super.useTool(side, tool, context);
        return effort == LEAVE_TO_BLOCK ? 0 : effort;
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return OWN_BASE;
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return face == Face.FRONT ? List.of(OWN_BASE.getFirst(), surface(design).getFirst()) : OWN_BASE;
    }
}
