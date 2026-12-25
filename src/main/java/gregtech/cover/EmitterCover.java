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

/** Gives a redstone signal that its buttons set. A wire cutter makes it strong enough to go through solid blocks. */
public final class EmitterCover extends FittingCover {
    private static final int STRENGTHS = 16;

    private final List<List<CoverPicture>> pictures = IntStream.range(0, STRENGTHS)
            .mapToObj(strength -> List.of(CoverPicture.of("redstoneemitter/underlay"), CoverPicture.glowing("redstoneemitter/" + strength))).toList();

    @Override
    protected int signal(CoverSide side, int withoutCover, boolean isStrong) {
        return isStrong && side.value() == 0 ? 0 : side.design();
    }

    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        if (context.getClickedFace() != side.side()) return false;
        int strength = Buttons.clicked(context).pressed(side.design());
        if (strength < 0) return false;
        if (!player.level().isClientSide && strength != side.design()) {
            side.setDesign(strength);
            side.updateNeighbours();
        }
        return true;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.WIRE_CUTTER && tool != ToolTypes.MAGNIFYING_GLASS) return LEAVE_TO_BLOCK;
        boolean switches = tool == ToolTypes.WIRE_CUTTER;
        if (switches) {
            side.setValue(side.value() == 0 ? 1 : 0);
            side.updateNeighbours();
        }
        ToolTarget.tell(context, side.value() == 0 ? "cover.emitter.weak" : "cover.emitter.strong");
        return switches ? SMALL_EFFORT : ToolTarget.LOOKING;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return pictures.get(design % STRENGTHS);
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("wire_cutter"));
        lines.accept(line("magnifying_glass"));
    }
}
