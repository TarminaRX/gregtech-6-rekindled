package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** A cover with a normal and an inverted setting that can be told apart by its picture. A screwdriver switches it. */
abstract class ToggledCover extends FittingCover {
    private static final int NORMAL = 0;
    private static final int INVERTED = 1;

    private final String name;
    private final List<CoverPicture> normal;
    private final List<CoverPicture> inverted;

    /**
     * @param folder below {@code textures/block/cover}
     * @param name   what it is called in messages
     */
    ToggledCover(String folder, String name) {
        this.name = name;
        normal = List.of(CoverPicture.of(folder + "/normal"));
        inverted = List.of(CoverPicture.of(folder + "/inverted"));
    }

    static boolean isInverted(CoverSide side) {
        return side.design() != NORMAL;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.SCREWDRIVER) {
            side.setDesign(isInverted(side) ? NORMAL : INVERTED);
            tellSetting(side, context);
            onToggled(side);
            return SMALL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        tellSetting(side, context);
        return ToolTarget.LOOKING;
    }

    void onToggled(CoverSide side) {}

    private void tellSetting(CoverSide side, UseOnContext context) {
        ToolTarget.tell(context, "cover." + name + (isInverted(side) ? ".inverted" : ".normal"));
    }

    @Override
    protected boolean guards() {
        return true;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return design == NORMAL ? normal : inverted;
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return face == Face.EDGE ? holder(design) : onBase(surface(design));
    }
}
