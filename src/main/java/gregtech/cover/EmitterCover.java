package gregtech.cover;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** Gives a redstone signal that its buttons set. A wire cutter makes it strong enough to go through solid blocks. */
public final class EmitterCover extends FittingCover {
    private static final int STRENGTHS = 16;
    private static final double PIXEL = 1 / 16.0;

    private final List<List<CoverPicture>> pictures = IntStream.range(0, STRENGTHS)
            .mapToObj(strength -> List.of(CoverPicture.of("redstoneemitter/underlay"), CoverPicture.glowing("redstoneemitter/" + strength))).toList();

    @Override
    protected int signal(CoverSide side, int withoutCover, boolean isStrong) {
        return isStrong && side.value() == 0 ? 0 : side.design();
    }

    @Override
    protected boolean click(CoverSide side, Player player, UseOnContext context) {
        if (context.getClickedFace() != side.side()) return false;
        int strength = pressed(side.side(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos())), side.design());
        if (strength < 0) return false;
        if (!player.level().isClientSide && strength != side.design()) {
            side.setDesign(strength);
            updateNeighbours(side);
        }
        return true;
    }

    /** What a click sets: one less or more below, and each of the four bits above. Next to the buttons it is -1. */
    private static int pressed(Direction face, Vec3 hit, int strength) {
        double right = (face == Direction.NORTH || face == Direction.EAST ? 1 - hit.get(across(face)) : hit.get(across(face))) / PIXEL;
        double down = (face == Direction.UP ? hit.z : face == Direction.DOWN ? 1 - hit.z : 1 - hit.y) / PIXEL;
        if (down >= 1 && down <= 4) {
            if (right >= 1 && right <= 4) return Math.floorMod(strength - 1, STRENGTHS);
            return right >= 12 && right <= 15 ? (strength + 1) % STRENGTHS : -1;
        }
        if (down < 9 || down > 12 || right < 2 || right > 14) return -1;
        return strength ^ (right <= 5 ? 8 : right <= 8 ? 4 : right <= 11 ? 2 : 1);
    }

    private static Direction.Axis across(Direction face) {
        return face.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    @Override
    protected long useTool(CoverSide side, ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.WIRE_CUTTER && tool != ToolTypes.MAGNIFYING_GLASS) return LEAVE_TO_BLOCK;
        boolean switches = tool == ToolTypes.WIRE_CUTTER;
        if (switches) {
            side.setValue(side.value() == 0 ? 1 : 0);
            updateNeighbours(side);
        }
        ToolTarget.tell(context, side.value() == 0 ? "cover.emitter.weak" : "cover.emitter.strong");
        return switches ? SMALL_EFFORT : ToolTarget.LOOKING;
    }

    /** A strong signal also reaches what is behind the block in front. */
    private static void updateNeighbours(CoverSide side) {
        side.level().updateNeighborsAt(side.pos(), side.host().getBlockState().getBlock());
        side.level().updateNeighborsAt(side.front(), side.host().getBlockState().getBlock());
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
