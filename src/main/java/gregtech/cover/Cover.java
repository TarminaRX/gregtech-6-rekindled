package gregtech.cover;

import gregtech.registry.GTSounds;
import gregtech.tool.ToolProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.function.Consumer;

/**
 * What one kind of cover does. There is one object for each kind, and {@link CoverSide} has the state of each piece.
 *
 * <p>By default a cover keeps everything away from its side of the block, tools and clicks alike, as a plate does.
 * Those that leave the block within reach extend {@link FittingCover}.
 */
public abstract class Cover {
    /** The sides of the thin box that a cover is on a pipe. */
    public enum Face {FRONT, BACK, EDGE}

    /** An answer of {@link #useTool}: the block behind reacts as if there was no cover. */
    protected static final long LEAVE_TO_BLOCK = -1;
    /** The effort of turning a screw, compared to {@link gregtech.tool.Hammerable#NORMAL_EFFORT}. */
    protected static final long SMALL_EFFORT = 1000;

    // Placing

    /** Whether it is any use there. It is not on the block yet. */
    protected boolean fits(CoverSide side) {
        return true;
    }

    protected void onPlaced(CoverSide side) {}

    /** Called while it is still there. */
    protected void onRemoved(CoverSide side) {}

    /** Whether it only looks good. Wooden barrels and canisters take no others. */
    public boolean isDecorative() {
        return false;
    }

    protected SoundEvent placingSound() {
        return GTSounds.SCREWDRIVER.get();
    }

    protected SoundEvent removingSound() {
        return SoundEvents.ITEM_BREAK;
    }

    // Working

    /** Whether it has to be called every tick. */
    protected boolean ticks() {
        return false;
    }

    /** Called before the block does its own work. */
    protected void beforeBlock(CoverSide side, long time) {}

    /** Called when a block next to this one changes. */
    protected void onNeighbourChanged(CoverSide side) {}

    /** Called when a cover controller stops or starts the covers of this block. */
    protected void onStopped(CoverSide side, boolean stopped) {}

    /** Called when somebody takes a step on it. */
    protected void onStep(CoverSide side, Entity entity) {}

    // Clicks

    /**
     * Called on both sides, but only the server may change anything.
     *
     * @param onFront whether the side of the cover itself was clicked, and not just the edge of another one next to it
     * @return whether that was all this click does
     */
    protected boolean click(CoverSide side, Player player, boolean onFront) {
        return false;
    }

    /** Whether the block behind does not notice clicks. */
    protected boolean blocksClicks() {
        return true;
    }

    /**
     * Called on the server only.
     *
     * @return the effort it took, 0 if nothing happens, or {@link #LEAVE_TO_BLOCK}
     */
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        return 0;
    }

    // Connections and what flows through them

    /** Whether a pipe or wire may open this side. */
    protected boolean allowsConnecting(CoverSide side) {
        return true;
    }

    /** Whether it may keep back items, fluids or energy. The others are not even asked, which keeps pipes fast. */
    protected boolean guards() {
        return false;
    }

    protected boolean blocksItemIn(CoverSide side, ItemStack stack) {
        return false;
    }

    protected boolean blocksItemOut(CoverSide side, ItemStack stack) {
        return false;
    }

    protected boolean blocksFluidIn(CoverSide side, FluidStack fluid) {
        return false;
    }

    protected boolean blocksFluidOut(CoverSide side, FluidStack fluid) {
        return false;
    }

    protected boolean blocksEnergy(CoverSide side) {
        return false;
    }

    /** The redstone signal that leaves the block here. */
    protected int signal(CoverSide side, int withoutCover, boolean isStrong) {
        return withoutCover;
    }

    // Look

    /** What is painted onto the whole side of a full block. */
    public abstract List<CoverPicture> surface(int design);

    /** What the thin box looks like that hangs on a pipe. */
    public abstract List<CoverPicture> plate(int design, Face face);

    /** What the short rod looks like that holds the box. */
    public abstract List<CoverPicture> holder(int design);

    /** Whether the end of a pipe can be seen on it. */
    public boolean showsConnection() {
        return true;
    }

    /** Lines for the tooltip of its item. The text is below {@code tooltip.gregtech.cover.} */
    public void describe(ItemStack stack, Consumer<Component> lines) {
        lines.accept(line("usable"));
    }

    protected static Component line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.cover." + key, values);
    }
}
