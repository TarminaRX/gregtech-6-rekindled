package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Sets a block to a number, with a button for each. A screwdriver lets the buttons jump back after a while.
 *
 * <p>The lower four bits of the design are the number, and those above the labels on the buttons.
 */
public final class ButtonPanelCover extends SelectorCover {
    private static final long CHISEL_EFFORT = 100;
    private static final long SETTING_EFFORT = 10_000;
    private static final int STAYS = 0;
    /** The buttons jump back, and none is pressed. Anything above is how many ticks are left. */
    private static final int JUMPS_BACK = 1;
    private static final int PRESSED = 10;
    private static final List<CoverPicture> LABELS = Stream.of("", "_0_to_15", "_0_to_f", "_1_to_16", "_16_1_to_15", "_keypad_1_to_9",
            "_keypad_9_to_1", "_bits").map(name -> CoverPicture.of("buttonselector/underlay" + name)).toList();
    private static final List<CoverPicture> BUTTONS =
            IntStream.range(0, NUMBERS).mapToObj(number -> CoverPicture.of("buttonselector/" + number)).toList();

    @Override
    protected boolean blocksClicks() {
        return false;
    }

    @Override
    protected void onPlaced(CoverSide side) {
        showSetting(side);
    }

    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        if (side.isStopped() || context.getClickedFace() != side.side()) return false;
        if (player.level().isClientSide) return true;
        select(side, Buttons.clicked(context).inGrid());
        if (side.value() != STAYS) side.setValue(PRESSED);
        return true;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.CHISEL) {
            side.setDesign((side.design() + NUMBERS) % (NUMBERS * LABELS.size()));
            return CHISEL_EFFORT;
        }
        if (tool != ToolTypes.SCREWDRIVER) return 0;
        side.setValue(side.value() == STAYS ? JUMPS_BACK : STAYS);
        ToolTarget.tell(context, side.value() == STAYS ? "cover.buttons.stay" : "cover.buttons.reset");
        return SETTING_EFFORT;
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void afterBlock(CoverSide side, long time) {
        if (side.isStopped()) return;
        if (side.value() > JUMPS_BACK) {
            side.setValue(side.value() - 1);
            if (side.value() == JUMPS_BACK) select(side, 0);
        }
        showSetting(side);
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return List.of(LABELS.get(design / NUMBERS % LABELS.size()), BUTTONS.get(number(design)));
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return face == Face.FRONT ? Stream.concat(holder(design).stream(), surface(design).stream()).toList() : holder(design);
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return List.of(LABELS.getFirst());
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("chisel"));
        lines.accept(line("cover_controller"));
        lines.accept(line("screwdriver"));
    }
}
