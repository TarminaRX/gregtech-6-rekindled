package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;
import java.util.function.Consumer;

/** Switches something by the redstone signal in front of it. A screwdriver says whether that has to be on or off. */
abstract class RedstoneCover extends FittingCover {
    private final String name;
    private final List<CoverPicture> picture;

    /** @param name what it is called in messages */
    RedstoneCover(String picture, String name) {
        this.name = name;
        this.picture = List.of(CoverPicture.of(picture));
    }

    /** Whether redstone says that it should run. */
    static boolean isWanted(CoverSide side) {
        return side.signalInFront() > 0 != wantsNoSignal(side);
    }

    private static boolean wantsNoSignal(CoverSide side) {
        return side.value() != 0;
    }

    /** Has to be called whenever something is different. */
    abstract void update(CoverSide side);

    @Override
    protected void onPlaced(CoverSide side) {
        update(side);
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void beforeBlock(CoverSide side, long time) {
        update(side);
    }

    @Override
    protected void onNeighbourChanged(CoverSide side) {
        update(side);
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.SCREWDRIVER) {
            side.setValue(wantsNoSignal(side) ? 0 : 1);
            tellSetting(side, context);
            update(side);
            return SMALL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return LEAVE_TO_BLOCK;
        tellSetting(side, context);
        return ToolTarget.LOOKING;
    }

    private void tellSetting(CoverSide side, UseOnContext context) {
        ToolTarget.tell(context, "cover." + name + (wantsNoSignal(side) ? ".runs_when_off" : ".runs_when_on"));
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return picture;
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("screwdriver"));
        lines.accept(line("magnifying_glass"));
    }
}
